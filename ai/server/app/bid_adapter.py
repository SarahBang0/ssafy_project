import os
import re
import threading
from pathlib import Path

from app.rag import NO_CITATION_NOTICE, Citation, RagResult

DOC_NOTICE = "읽을 수 있는 공고서가 없어 공고 정보만 보고 답했어요."
QUAL_DOC_NOTICE = "읽을 수 있는 공고서가 없어 자격 항목을 확인하지 못했어요. 원문을 확인해 주세요."

META_TITLE = "공고 정보"
GLOSSARY_TITLE = "용어 설명"
ATTACHMENT_TITLE = "공고 첨부"

_NUMBER = re.compile(r"\d+")
_HANGUL_WORDS = ("하루", "이틀", "사흘", "나흘", "닷새", "엿새", "이레", "여드레", "아흐레", "열흘",
                 "다섯", "여섯", "일곱", "여덟", "아홉")
_HANGUL_AMOUNT = re.compile(r"[일이삼사오육칠팔구]?[십백천]?[일이삼사오육칠팔구]?(억|천만|백만|십만)")
CHANGE_NOTE_MAX_CHARS = 300
CHANGE_NOTE_PIECE_CHARS = 4000


def _digits(text: str) -> set[str]:
    return {n.lstrip("0") or "0" for n in _NUMBER.findall(text.replace(",", ""))}


def _renumber(answer: str, order: list[int]) -> str:
    """답 속 [근거 n]의 n을 처음 나온 순서(order)대로 1부터 다시 매긴다."""
    from bid_rag.citations import PATTERN

    new_no = {old: i for i, old in enumerate(order, start=1)}
    return PATTERN.sub(lambda m: _NUMBER.sub(lambda d: str(new_no.get(int(d.group(0)), d.group(0))), m.group(0)), answer)


def _citation(ev, detail_url: str) -> Citation:
    if ev.scope == "meta":
        return Citation(META_TITLE, "", detail_url or None)
    if ev.scope == "glossary":
        return Citation(GLOSSARY_TITLE, ev.doc_title, None)
    return Citation(ev.doc_title or ATTACHMENT_TITLE, f"{ev.page}쪽", ev.source_url or None)


class DocUnavailable(Exception):
    """공고서 PDF가 있는데 내려받기·읽기에 실패했다 (main이 500 DOC_UNAVAILABLE로 바꾼다)."""


class _BoundRetriever:
    """질문 때 만든 공고 정보 근거를 Retriever에 붙여 그래프가 부르는 모양으로 맞춘다."""

    def __init__(self, retriever, meta):
        self._retriever = retriever
        self._meta = meta

    def retrieve(self, bid_no, question, search_type=None):
        return self._retriever.retrieve(bid_no, question, search_type, meta=self._meta)


class BidAdapter:
    """원본 공고 RAG(bid_rag)를 RagFn 모양으로 감싼다."""

    def __init__(self, reader, *, data_dir, llm=None, embeddings=None, http_get=None, sleep=None, env=None):
        self._reader = reader
        self._data_dir = Path(data_dir)
        self._llm = llm
        self._embeddings = embeddings
        self._http_get = http_get
        self._sleep = sleep
        self._env = os.environ if env is None else env
        self._ready = None
        self._init_lock = threading.Lock()
        self._bid_locks: dict[str, threading.Lock] = {}

    def _setup(self):
        """LLM·임베딩·저장소·수집기는 처음 질문 때 만든다 (앱을 켤 때 네트워크·폴더를 건드리지 않는다)."""
        with self._init_lock:
            if self._ready is None:
                from bid_rag import config
                from bid_rag.collector import Collector
                from bid_rag.doc_fetcher import DocFetcher
                from bid_rag.llm import make_llm
                from bid_rag.retriever import Retriever
                from bid_rag.store import BID_DOCS, make_embeddings, open_collection

                key, base_url = self._env.get("GMS_KEY"), self._env.get("GMS_BASE_URL")
                llm = self._llm or make_llm(config.CHAT_MODEL, key, base_url, config.LLM_TEMPERATURE,
                                            config.LLM_TIMEOUT_SEC, config.LLM_RETRIES)
                embeddings = self._embeddings or make_embeddings(config.EMBED_MODEL, key, base_url)
                store = open_collection(BID_DOCS, embeddings, config.EMBED_MODEL, self._data_dir / "chroma")
                fetcher = DocFetcher(self._data_dir / "cache", timeout=config.DOWNLOAD_TIMEOUT_SEC,
                                     retries=config.DOWNLOAD_RETRIES, min_interval=config.DOWNLOAD_MIN_INTERVAL_SEC,
                                     http_get=self._http_get, sleep=self._sleep)
                collector = Collector(llm, fetcher, store, self._data_dir / "collect_log.json", config.CHUNK_CFG)
                self._ready = (llm, collector, Retriever(store, config.RETRIEVE_CFG))
            return self._ready

    def _lock_for(self, bid_no: str) -> threading.Lock:
        with self._init_lock:
            return self._bid_locks.setdefault(bid_no, threading.Lock())

    def _prepare(self, target_no: str, question: str):
        """공고 읽기 → 수집 → (bid, llm, meta 근거 포함 BoundRetriever, 공고서 색인 여부)."""
        from bid_rag.bid_fields import normalize_bid
        from bid_rag.item_text import build_item_text
        from bid_rag.retriever import Evidence

        target = self._reader.read_bid(target_no)  # TargetNotFound는 그대로 올린다
        bid = normalize_bid(target.raw or {"bidNtceNo": target.bid_no})
        bid["bid_no"] = bid["bid_no"] or target.bid_no
        bid["title"] = bid["title"] or target.title
        llm, collector, retriever = self._setup()
        with self._lock_for(target_no):
            collector.collect(target_no, bid["attachments"], question)
        notice_indexed = any(
            a["doc_type"] == "공고서" and a["ext"] == "pdf" and a["url"] and not a["is_noise"]
            and collector.log.has_doc(target_no, a["doc_id"])
            for a in bid["attachments"]
        )
        meta = Evidence(id=f"META:{target_no}", text=build_item_text(bid), scope="meta",
                        source_type="공고 메타데이터")
        return bid, llm, _BoundRetriever(retriever, meta), notice_indexed

    def qualify(self, bid_no: str, profile: dict, server_judgement: dict) -> dict:
        import json

        from bid_rag import config
        from bid_rag.citations import format_evidence
        from bid_rag.llm import load_prompt, parse_json, render

        bid, llm, retriever, notice_indexed = self._prepare(bid_no, config.QUALIFICATION_QUERY)
        if not notice_indexed:
            return {"items": [], "citations": [], "notice": NO_CITATION_NOTICE, "docNotice": QUAL_DOC_NOTICE}
        evidence = retriever.retrieve(bid_no, config.QUALIFICATION_QUERY)
        prompt = render(load_prompt("p_qualification.txt"),
                        profile=json.dumps(profile, ensure_ascii=False),
                        judgement=json.dumps(server_judgement, ensure_ascii=False),
                        evidence=format_evidence(evidence))
        raw_items = None
        for _ in range(2):  # JSON 깨짐·모양 틀림 합쳐 최대 2번
            try:
                reply = parse_json(llm.invoke(prompt).content)
            except Exception:
                continue
            candidate = reply.get("items") if reply else None
            if isinstance(candidate, list) and all(
                    isinstance(r, dict) and r.get("status") in ("MET", "NOT_MET", "UNKNOWN") for r in candidate):
                raw_items = candidate
                break
        if raw_items is None:
            raise ValueError("invalid qualification reply")

        new_no: dict[int, int] = {}
        used = []
        items = []
        for raw in raw_items:
            nums = []
            for n in raw.get("citations") or []:
                if isinstance(n, int) and not isinstance(n, bool) and 1 <= n <= len(evidence) and n not in nums:
                    nums.append(n)
            status = raw["status"] if nums else "UNKNOWN"
            for n in nums:
                if n not in new_no:
                    new_no[n] = len(new_no) + 1
                    used.append(evidence[n - 1])
            items.append({"name": raw.get("name"), "requirement": raw.get("requirement"),
                          "companyValue": raw.get("companyValue"), "status": status,
                          "citations": [new_no[n] for n in nums]})
        citations = []
        for i, ev in enumerate(used, start=1):
            c = _citation(ev, bid["detail_url"])
            citations.append({"n": i, "title": c.title, "location": c.location, "url": c.url})
        return {"items": items, "citations": citations,
                "notice": None if citations else NO_CITATION_NOTICE, "docNotice": None}

    def summarize(self, bid_no: str, bid_ord: str, fields: dict) -> dict:
        from bid_rag import config
        from bid_rag.citations import format_evidence
        from bid_rag.llm import load_prompt, parse_json, render

        bid, llm, retriever, _ = self._prepare(bid_no, config.QUALIFICATION_QUERY)
        collector = self._setup()[1]
        candidates = [a for a in bid["attachments"]
                      if a["doc_type"] == "공고서" and a["ext"] == "pdf" and a["url"] and not a["is_noise"]]
        if any(not collector.log.has_doc(bid_no, a["doc_id"]) for a in candidates):
            raise DocUnavailable("notice pdf not indexed")
        evidence_text = ""
        if candidates:
            evidence_text = format_evidence(retriever.retrieve(bid_no, config.QUALIFICATION_QUERY))

        def text(key):
            value = fields.get(key)
            return value if isinstance(value, str) and value.strip() else "(없음)"

        prompt = render(load_prompt("p_summary.txt"), evidence=evidence_text,
                        **{k: text(k) for k in ("qualification", "amount", "amountText", "evaluation",
                                                "schedule", "closeText")})
        amount_text = (fields.get("amountText") or "").strip()
        close_text = (fields.get("closeText") or "").strip()
        for _ in range(2):  # JSON 깨짐·검증 실패 합쳐 최대 2번
            try:
                reply = parse_json(llm.invoke(prompt).content)
            except Exception:
                continue
            lines = reply.get("lines") if isinstance(reply, dict) else None
            if not isinstance(lines, list) or len(lines) != 3 or not all(isinstance(x, str) for x in lines):
                continue
            lines = [x.strip() for x in lines]
            if not all(1 <= len(x) <= 150 for x in lines):
                continue
            if amount_text and amount_text not in lines[1]:
                continue
            if close_text and close_text not in lines[2]:
                continue
            return {"lines": lines}
        raise ValueError("invalid summary reply")

    def _change_note_pieces(self, bid_no: str, bid_ord: str, added_files: list[str]) -> str:
        """더해진 공고서 PDF에서 정정·변경이 든 쪽을 앞에 두고 4,000자까지 모은다 (색인·수집 기록에는 넣지 않는다)."""
        from bid_rag.bid_fields import normalize_bid
        from bid_rag.doc_fetcher import DocFetchError

        target = self._reader.read_bid_ord(bid_no, bid_ord)
        bid = normalize_bid(target.raw or {"bidNtceNo": target.bid_no})
        names = {n.strip() for n in added_files}
        chosen = [a for a in bid["attachments"]
                  if (a.get("name") or "").strip() in names
                  and a["doc_type"] == "공고서" and a["ext"] == "pdf" and a["url"] and not a["is_noise"]]
        if not chosen:
            return ""
        fetcher = self._setup_fetcher()
        budget = CHANGE_NOTE_PIECE_CHARS
        pieces: list[str] = []
        for a in chosen:
            try:
                path, _ = fetcher.fetch(a["url"], a["doc_id"])
                pages = fetcher.extract_pages(path)
            except DocFetchError as e:
                raise DocUnavailable("notice pdf unreadable") from e
            marked = [t for _, t in pages if "정정" in t or "변경" in t]
            rest = [t for _, t in pages if not ("정정" in t or "변경" in t)]
            for t in marked + rest:
                if budget <= 0:
                    break
                pieces.append(t[:budget])
                budget -= len(pieces[-1])
        return "\n\n".join(pieces)

    def _setup_fetcher(self):
        from bid_rag import config
        from bid_rag.doc_fetcher import DocFetcher

        return DocFetcher(self._data_dir / "cache", timeout=config.DOWNLOAD_TIMEOUT_SEC,
                          retries=config.DOWNLOAD_RETRIES, min_interval=config.DOWNLOAD_MIN_INTERVAL_SEC,
                          http_get=self._http_get, sleep=self._sleep)

    def change_note(self, bid_no: str, bid_ord: str, facts: list[str], added_files: list[str]) -> dict:
        from bid_rag.llm import load_prompt, parse_json, render

        pieces = self._change_note_pieces(bid_no, bid_ord, added_files)
        llm = self._llm
        if llm is None:
            llm = self._setup()[0]
        allowed = _digits("\n".join(facts) + "\n" + pieces)
        base = render(load_prompt("p_change_note.txt"), facts="\n".join(f"- {f}" for f in facts),
                      pieces=pieces or "(없음)")
        prompts = [base, base + "\n숫자는 아라비아 숫자로 쓴다. 한글로 풀어 쓰지 않는다."]
        for prompt in prompts:  # 호출 예외·검증 실패 합쳐 최대 2번
            try:
                reply = parse_json(llm.invoke(prompt).content)
            except Exception:
                continue
            text = reply.get("text") if isinstance(reply, dict) else None
            if not isinstance(text, str):
                continue
            text = text.strip()
            if not text or "\n" in text or "\r" in text or len(text) > CHANGE_NOTE_MAX_CHARS:
                continue
            if not _digits(text) <= allowed:
                continue
            if any(w in text for w in _HANGUL_WORDS) or _HANGUL_AMOUNT.search(text):
                continue
            return {"text": text}
        raise ValueError("invalid change note reply")

    def __call__(self, target_no: str, question: str) -> RagResult:
        from bid_rag.citations import cited_numbers
        from bid_rag.graph import build_graph

        bid, llm, retriever, notice_indexed = self._prepare(target_no, question)
        state = build_graph(retriever, llm).invoke({"bid_no": target_no, "question": question})

        evidence = state.get("evidence", [])
        answer = state["answer"]
        order = cited_numbers(answer, len(evidence)) if state.get("citations") else []
        citations = [_citation(evidence[n - 1], bid["detail_url"]) for n in order]
        return RagResult(
            answer=_renumber(answer, order) if order else answer,
            citations=citations,
            doc_notice=None if notice_indexed else DOC_NOTICE,
        )
