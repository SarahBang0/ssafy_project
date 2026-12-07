"""질문 시점 문서 수집·색인 (F2003, F2004, F2005, NF2002).

흐름
 1. 후보: 그 공고의 첨부 PDF (잡음 제외)
 2. 프롬프트2: 후보 선별. 공고서는 선별 결과와 상관없이 항상 수집 (F2003/F2004, 어떤 규칙보다 우선)
 3. 내려받기(캐시 우선) → 쪽별 추출 → 쪽 단위 청킹 → bid_docs (F2005)
 4. collect_log.json에 문서 기록. 같은 문서는 다시 처리하지 않는다 (NF2002)

그 공고의 첨부만 근거로 쓴다 (공통 규정은 쓰지 않는다, AI.md 정한 것 37).
"""
import json
import logging
import threading
from dataclasses import dataclass, field
from datetime import datetime, timedelta, timezone
from pathlib import Path

from bid_rag.chunking import chunk_pages
from bid_rag.doc_fetcher import DocFetchError
from bid_rag.llm import call_json, load_prompt, render

log = logging.getLogger(__name__)
KST = timezone(timedelta(hours=9))
NOTICE = "공고서"


def chunk_id(bid_no, doc_id, seq):
    return f"{bid_no}:{doc_id}:{seq}"


def index_doc(store, doc, pages, chunk_cfg, collected_at=None):
    """문서 하나를 쪽 단위 청킹해 bid_docs에 넣는다. 그 문서의 옛 청크는 먼저 지운다 (청크 수가 줄어도 남지 않게).

    doc: {"key"(공고번호), "doc_id", "title", "source_type", "url"}
    """
    chunks = chunk_pages(pages, chunk_cfg["size"], chunk_cfg["overlap"], chunk_cfg.get("split_by_page", True))
    store._collection.delete(where={"$and": [{"doc_id": doc["doc_id"]}, {"bid_no": doc["key"]}]})
    now = collected_at or datetime.now(KST).isoformat(timespec="seconds")
    store.add_texts(
        texts=[ch["text"] for ch in chunks],
        ids=[chunk_id(doc["key"], doc["doc_id"], ch["seq"]) for ch in chunks],
        metadatas=[{
            "scope": "bid", "bid_no": doc["key"], "doc_id": doc["doc_id"], "doc_title": doc["title"],
            "source_type": doc["source_type"], "source_url": doc["url"], "page": ch["page"],
            "collected_at": now,
        } for ch in chunks],
    )
    return len(chunks)


@dataclass
class CollectResult:
    candidates: int = 0
    selected: int = 0
    collected: list = field(default_factory=list)     # 이번에 색인한 문서 {title, source_type, pages, chunks, from_cache}
    reused: list = field(default_factory=list)        # 이미 수집돼 있던 문서 제목
    failed: list = field(default_factory=list)        # (제목, 이유)


class CollectLog:
    """{공고번호: {"doc_ids": [...]}}. 여러 스레드가 함께 쓴다."""

    def __init__(self, path):
        self.path = Path(path)
        self._lock = threading.Lock()
        self.data = json.loads(self.path.read_text(encoding="utf-8")) if self.path.exists() else {}

    def has_doc(self, key, doc_id):
        with self._lock:
            return doc_id in self.data.get(key, {}).get("doc_ids", [])

    def add(self, key, doc_ids=()):
        with self._lock:
            e = self.data.setdefault(key, {"doc_ids": []})
            e["doc_ids"] += [d for d in doc_ids if d not in e["doc_ids"]]

    def save(self):
        with self._lock:
            self.path.parent.mkdir(parents=True, exist_ok=True)
            tmp = self.path.with_suffix(".tmp")
            tmp.write_text(json.dumps(self.data, ensure_ascii=False, indent=1), encoding="utf-8")
            tmp.replace(self.path)


class Collector:
    def __init__(self, llm, fetcher, docs_store, log_path, chunk_cfg):
        self.llm = llm
        self.fetcher = fetcher
        self.store = docs_store
        self.log = CollectLog(log_path)
        self.chunk_cfg = chunk_cfg

    # 프롬프트2: 후보 선별
    def select(self, question, candidates):
        lines = [f"{c['cid']} | 공고 첨부 | {c['source_type']} | {c['title']}" for c in candidates]
        prompt = render(load_prompt("p2_select.txt"), question=question, candidates="\n".join(lines))
        out = call_json(self.llm, prompt, "p2_select") or {}
        valid = {c["cid"] for c in candidates}
        return [s for s in (out.get("selected") or []) if s in valid]

    def collect(self, bid_no, attachments, question):
        """그 공고의 PDF 첨부 중 공고서와 프롬프트2가 고른 문서를 내려받아 색인한다.
        같은 공고를 동시에 수집하지 않도록 부르는 쪽이 공고마다 잠근다."""
        res = CollectResult()
        pdfs = [a for a in attachments if a.get("ext") == "pdf" and a.get("url") and not a.get("is_noise")]
        candidates, seen = [], set()
        for a in pdfs:
            if a["doc_id"] in seen:
                continue
            seen.add(a["doc_id"])
            if self.log.has_doc(bid_no, a["doc_id"]):
                res.reused.append(a["name"])
                continue
            candidates.append({"cid": "", "doc_id": a["doc_id"], "key": bid_no, "title": a["name"], "url": a["url"],
                               "source_type": a["doc_type"] if a["doc_type"] != "기타" else "기타 첨부"})
        res.candidates = len(candidates)

        # 선별 + 공고서 강제 포함
        to_select = [c for c in candidates if c["source_type"] != NOTICE]
        for i, c in enumerate(to_select, 1):  # 프롬프트2에는 공고서가 아닌 후보만 c1, c2, … 로 보여 준다
            c["cid"] = f"c{i}"
        chosen = set(self.select(question, to_select)) if to_select else set()
        targets = [c for c in candidates if c["source_type"] == NOTICE or c["cid"] in chosen]
        res.selected = len(targets)

        # 수집·색인
        for c in targets:
            try:
                path, cached = self.fetcher.fetch(c["url"], c["doc_id"])
                pages = self.fetcher.extract_pages(path)
            except DocFetchError as e:
                log.warning("첨부 수집 실패 %s: %s", c["doc_id"], e)
                res.failed.append((c["title"], str(e)))
                continue
            n = index_doc(self.store, c, pages, self.chunk_cfg)
            self.log.add(bid_no, doc_ids=[c["doc_id"]])
            res.collected.append({"title": c["title"], "source_type": c["source_type"],
                                  "pages": len(pages), "chunks": n, "from_cache": cached})

        self.log.save()
        return res
