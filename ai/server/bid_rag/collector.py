"""질문 시점 문서 수집·색인 (F2003, F2004, F2005, NF2002).

흐름
 1. 프롬프트1: 공고 + 질문 → 법령·계약예규 검색어 (F2003)
 2. 후보: 선택 공고의 첨부 PDF(잡음 제외) + 새 검색어와 이름이 맞는 공통 규정(계약예규 PDF)
 3. 프롬프트2: 후보 선별. 공고서는 선별 결과와 상관없이 항상 수집 (F2003/F2004, 어떤 규칙보다 우선)
 4. 내려받기(캐시 우선) → 쪽별 추출 → 쪽 단위 청킹 → bid_docs (F2005)
 5. data/cache/collect_log.json에 검색어·문서 기록. 같은 검색어·문서는 다시 처리하지 않는다 (NF2002)

B안: 공통 규정 후보는 스냅샷 전체 공고에 첨부된 계약예규 PDF 중 정식 예규·기준으로 보이는 것이다
(파일명에 예규·기준·일반조건·계약조건). 같은 예규(앞 번호·괄호를 뗀 이름이 같음, domain/doc_rules.rule_key)는
파일명 날짜가 가장 최근인 판 하나만 쓰고, 이미 색인된 다른 판은 지운다 (prune_common, 2026-10-23).
공통 규정 후보는 공고의 국가/지방 구분과 같은 규정만 쓴다 (domain/gov_level.py).
선택 공고 자신의 첨부는 계약예규라도 그 공고 문서(scope=bid)로 저장한다.
"입찰유의서_○○사업.pdf"처럼 공고마다 따로 쓴 문서가 다른 공고의 근거로 섞이지 않게 하기 위해서다.
"""
import json
import logging
from dataclasses import dataclass, field
from datetime import datetime, timedelta, timezone
from pathlib import Path

from bid_rag.doc_fetcher import DocFetchError
from bid_rag.doc_rules import rule_key, rule_version
from bid_rag.gov_level import rule_gov_level
from bid_rag.llm import call_json, load_prompt, render
from bid_rag.chunking import chunk_pages

log = logging.getLogger(__name__)
KST = timezone(timedelta(hours=9))
COMMON = "COMMON"
NOTICE = "공고서"
RULE = "계약예규"
OFFICIAL_RULE_MARKERS = ["예규", "기준", "일반조건", "계약조건"]


def _norm(s):
    return "".join((s or "").split()).lower()


def common_key(name):
    """같은 공통 규정인지 보는 키: (국가/지방, 앞 번호·괄호를 뗀 이름)."""
    return rule_gov_level(name), rule_key(name)


def build_common_pool(attachment_lists):
    """여러 공고의 첨부 목록 → 공통 규정 후보 (계약예규 PDF). 같은 예규는 파일명 날짜가 가장 최근인 판 하나만
    (날짜가 같거나 없으면 먼저 나온 것). 순서는 그 예규가 처음 나온 자리."""
    best = {}
    for attachments in attachment_lists:
        for a in attachments:
            if a.get("doc_type") != RULE or a.get("ext") != "pdf" or not a.get("url"):
                continue
            if not any(m in _norm(a["name"]) for m in OFFICIAL_RULE_MARKERS):
                continue  # 공고마다 따로 쓴 유의서 등은 공통 규정으로 쓰지 않는다
            key = common_key(a["name"])
            if key not in best or rule_version(a["name"]) > rule_version(best[key]["name"]):
                best[key] = a
    return list(best.values())


def prune_common(store, collect_log, pool):
    """이미 색인된 공통 규정 중 같은 예규의 다른 판을 지운다 → 지운 문서 제목 목록.
    남기는 것: 후보 풀이 고른 판이 색인돼 있으면 그것, 아니면 색인된 판 중 날짜가 가장 최근인 것
    (지운 판의 자리를 아직 안 받은 판으로 비우지 않는다). collect_log의 COMMON 기록에서도 뺀다."""
    got = store._collection.get(where={"bid_no": COMMON}, include=["metadatas"])
    titles = {m["doc_id"]: m["doc_title"] for m in got["metadatas"]}
    chosen = {a["doc_id"] for a in pool}
    groups = {}
    for doc_id, title in titles.items():
        groups.setdefault(common_key(title), []).append(doc_id)
    removed = []
    for ids in groups.values():
        if len(ids) < 2:
            continue
        keep = next((i for i in ids if i in chosen), None) or max(ids, key=lambda i: rule_version(titles[i]))
        for doc_id in ids:
            if doc_id == keep:
                continue
            store._collection.delete(where={"$and": [{"doc_id": doc_id}, {"bid_no": COMMON}]})
            entry = collect_log.data.get(COMMON, {})
            entry["doc_ids"] = [d for d in entry.get("doc_ids", []) if d != doc_id]
            removed.append(titles[doc_id])
    if removed:
        collect_log.save()
        log.info("같은 예규의 다른 판 정리: %s", ", ".join(removed))
    return removed


def match_common(pool, queries):
    """검색어가 파일명에 들어 있는 공통 규정 후보. [(첨부, 검색어)]."""
    out = []
    for a in pool:
        name = _norm(a["name"])
        q = next((q for q in queries if _norm(q) and _norm(q) in name), None)
        if q:
            out.append((a, q))
    return out


def chunk_id(scope_key, doc_id, seq):
    return f"{scope_key}:{doc_id}:{seq}"


def index_doc(store, doc, pages, chunk_cfg, query="", collected_at=None):
    """문서 하나를 쪽 단위 청킹해 bid_docs에 넣는다. 그 문서의 옛 청크는 먼저 지운다 (청크 수가 줄어도 남지 않게).

    doc: {"scope", "key"(공고번호 또는 COMMON), "doc_id", "title", "source_type", "url"}
    공통 규정 청크에는 gov_level(국가/지방)을 붙여 검색 때 공고에 맞는 규정만 고르게 한다.
    """
    gov = rule_gov_level(doc["title"]) if doc["scope"] == "common" else ""
    chunks = chunk_pages(pages, chunk_cfg["size"], chunk_cfg["overlap"], chunk_cfg.get("split_by_page", True))
    store._collection.delete(where={"$and": [{"doc_id": doc["doc_id"]}, {"bid_no": doc["key"]}]})
    now = collected_at or datetime.now(KST).isoformat(timespec="seconds")
    store.add_texts(
        texts=[ch["text"] for ch in chunks],
        ids=[chunk_id(doc["key"], doc["doc_id"], ch["seq"]) for ch in chunks],
        metadatas=[{
            "scope": doc["scope"], "bid_no": doc["key"], "doc_id": doc["doc_id"], "doc_title": doc["title"],
            "source_type": doc["source_type"], "source_url": doc["url"], "page": ch["page"],
            "query": query or "", "collected_at": now, "gov_level": gov,
        } for ch in chunks],
    )
    return len(chunks)


@dataclass
class CollectResult:
    queries: list = field(default_factory=list)       # 프롬프트1 검색어
    new_queries: list = field(default_factory=list)   # 이번에 처음 쓴 검색어
    candidates: int = 0
    selected: int = 0
    discarded: list = field(default_factory=list)     # 프롬프트2가 고르지 않아 버린 후보 제목 (검증 4.2)
    collected: list = field(default_factory=list)     # 이번에 색인한 문서 {title, source_type, pages, chunks, from_cache}
    reused: list = field(default_factory=list)        # 이미 수집돼 있던 문서 제목
    failed: list = field(default_factory=list)        # (제목, 이유)
    no_notice_pdf: bool = False                       # 공고서가 PDF로 없음 (HWP만 있는 공고)
    messages: list = field(default_factory=list)      # 화면 안내 문구 (F2012)


class CollectLog:
    """{공고번호: {"queries": [...], "doc_ids": [...]}, "COMMON": {"doc_ids": [...]}}"""

    def __init__(self, path):
        self.path = Path(path)
        self.data = json.loads(self.path.read_text(encoding="utf-8")) if self.path.exists() else {}

    def entry(self, key):
        return self.data.setdefault(key, {"queries": [], "doc_ids": []})

    def has_doc(self, key, doc_id):
        return doc_id in self.data.get(key, {}).get("doc_ids", [])

    def add(self, key, queries=(), doc_ids=()):
        e = self.entry(key)
        e["queries"] += [q for q in queries if q not in e["queries"]]
        e["doc_ids"] += [d for d in doc_ids if d not in e["doc_ids"]]

    def save(self):
        self.path.parent.mkdir(parents=True, exist_ok=True)
        tmp = self.path.with_suffix(".tmp")
        tmp.write_text(json.dumps(self.data, ensure_ascii=False, indent=1), encoding="utf-8")
        tmp.replace(self.path)


class Collector:
    def __init__(self, llm, fetcher, docs_store, log_path, chunk_cfg, common_pool,
                 max_queries=3, on_progress=None):
        self.llm = llm
        self.fetcher = fetcher
        self.store = docs_store
        self.log = CollectLog(log_path)
        self.chunk_cfg = chunk_cfg
        self.common_pool = common_pool
        prune_common(docs_store, self.log, common_pool)  # 같은 예규가 판·파일명만 달리 두 번 색인돼 있으면 하나만 남긴다
        self.max_queries = max_queries
        self.on_progress = on_progress or (lambda msg: None)

    # 1. 검색어 추출
    def extract_queries(self, bid_text, question):
        prompt = render(load_prompt("p1_query.txt"), bid_text=bid_text, question=question,
                        max_queries=self.max_queries)
        out = call_json(self.llm, prompt, "p1_query") or {}
        queries = out.get("law_queries") or []
        return [q.strip() for q in queries if isinstance(q, str) and q.strip()][: self.max_queries]

    # 3. 후보 선별
    def select(self, question, candidates):
        lines = [f"{c['cid']} | {'공고 첨부' if c['scope'] == 'bid' else '공통 규정'} | {c['source_type']} | {c['title']}"
                 for c in candidates]
        prompt = render(load_prompt("p2_select.txt"), question=question, candidates="\n".join(lines))
        out = call_json(self.llm, prompt, "p2_select") or {}
        valid = {c["cid"] for c in candidates}
        return [s for s in (out.get("selected") or []) if s in valid]

    def collect(self, bid_no, bid_text, attachments, question, gov_level=None, always_types=(NOTICE,)):
        """gov_level(국가/지방)을 주면 그 구분의 공통 규정만 후보로 쓴다.

        always_types: 선별과 상관없이 항상 수집할 문서 종류. 기본은 공고서만 (F2003).
        참가자격 체크는 제안요청서도 넣는다 (공고서가 HWP뿐인 공고는 제안요청서에만 조건이 있다).
        """
        res = CollectResult()
        self.on_progress("검색어 추출 중")
        res.queries = self.extract_queries(bid_text, question)
        done_queries = self.log.entry(bid_no)["queries"]
        res.new_queries = [q for q in res.queries if q not in done_queries]

        # 2. 후보 만들기
        pdfs = [a for a in attachments if a.get("ext") == "pdf" and a.get("url") and not a.get("is_noise")]
        res.no_notice_pdf = not any(a["doc_type"] == NOTICE for a in pdfs)
        raw = []
        for a in pdfs:
            raw.append((a, "bid", ""))  # 자기 첨부는 계약예규라도 이 공고 문서로
        pool = [a for a in self.common_pool if not gov_level or rule_gov_level(a["name"]) == gov_level]
        for a, q in match_common(pool, res.new_queries):
            raw.append((a, "common", q))

        candidates, seen = [], set()
        for a, scope, q in raw:
            key = COMMON if scope == "common" else bid_no
            if (key, a["doc_id"]) in seen:
                continue
            seen.add((key, a["doc_id"]))
            if self.log.has_doc(key, a["doc_id"]):
                res.reused.append(a["name"])
                continue
            candidates.append({"cid": "", "scope": scope, "key": key, "query": q,
                               "doc_id": a["doc_id"], "title": a["name"], "url": a["url"],
                               "source_type": a["doc_type"] if a["doc_type"] != "기타" else "기타 첨부"})
        res.candidates = len(candidates)

        # 3. 선별 + 공고서 강제 포함
        to_select = [c for c in candidates if c["source_type"] not in always_types]
        for i, c in enumerate(to_select, 1):  # 프롬프트2에 보여 주는 후보만 c1, c2, … (공고서는 항상 수집이라 안 보여 줌)
            c["cid"] = f"c{i}"
        chosen = set(self.select(question, to_select)) if to_select else set()
        targets = [c for c in candidates if c["source_type"] in always_types or c["cid"] in chosen]
        res.selected = len(targets)
        res.discarded = [c["title"] for c in candidates if c not in targets]
        if candidates:
            self.on_progress(f"후보 {len(candidates)}건 중 {len(targets)}건 선별")

        # 4. 수집·색인
        for c in targets:
            self.on_progress(f"{c['title']} 내려받는 중")
            try:
                path, cached = self.fetcher.fetch(c["url"], c["doc_id"])
                pages = self.fetcher.extract_pages(path)
            except DocFetchError as e:
                res.failed.append((c["title"], str(e)))
                continue
            n = index_doc(self.store, c, pages, self.chunk_cfg, question if c["scope"] == "bid" else c["query"])
            self.log.add(c["key"], doc_ids=[c["doc_id"]])
            res.collected.append({"title": c["title"], "source_type": c["source_type"],
                                  "pages": len(pages), "chunks": n, "from_cache": cached})

        self.log.add(bid_no, queries=res.new_queries)
        self.log.save()
        res.messages = self._messages(res)
        return res

    @staticmethod
    def _messages(res):
        msgs = []
        if res.no_notice_pdf:
            msgs.append("이 공고는 공고서가 PDF로 없습니다 (HWP만 첨부). 원문을 확인하세요")
        if res.collected:
            msgs.append("수집한 문서: " + ", ".join(d["title"] for d in res.collected))
        if res.reused:
            msgs.append(f"이미 수집된 문서 {len(res.reused)}건 사용")
        if res.failed:
            msgs.append("첨부 문서를 읽지 못했습니다. 메타데이터만으로 답합니다: " + ", ".join(t for t, _ in res.failed))
        return msgs
