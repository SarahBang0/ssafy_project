"""설정 → 저장소·임베딩·LLM·수집기·검색기·그래프를 한 번에 조립한다.

스크립트(try_collect, ask)와 화면(ui/app.py)이 같은 방식으로 쓴다.
공고 정보는 bid_meta 컬렉션에서 읽는다 (색인이 없으면 PipelineError로 안내).
"""
import json
import logging
import threading
from pathlib import Path
from types import SimpleNamespace

from bid_rag.doc_fetcher import DocFetcher
from bid_rag.gov_level import bid_gov_level
from bid_rag.collector import Collector, build_common_pool
from bid_rag.graph import build_graph
from bid_rag.llm import make_llm
from bid_rag.retriever import Retriever
from settings import ROOT, env, path_of
from bid_rag.store import BID_DOCS, BID_META, StoreError, count, make_embeddings, open_collection

log = logging.getLogger(__name__)
FAKE_CHROMA = ROOT / "data" / "chroma_fake"
FAKE_CACHE = ROOT / "data" / "cache_fake"
NO_META_INDEX = "공고 색인이 없습니다. python -m scripts.index_meta를 먼저 실행하세요"  # F2012


class PipelineError(RuntimeError):
    """화면에 그대로 보여 줘도 되는 안내 문구만 담는다."""


class FakeLLM:
    """키 없이 확인할 때 쓰는 가짜 LLM. 프롬프트 내용을 보고 응답을 고른다
    (프롬프트2는 후보가 없으면 건너뛰므로 순서로 정하면 어긋난다)."""

    def invoke(self, prompt):
        if '"law_queries"' in prompt:
            return SimpleNamespace(content='{"law_queries": []}')
        if '"selected"' in prompt:
            return SimpleNamespace(content='{"selected": []}')
        if '"judgment"' in prompt:      # 프롬프트4 참가자격 체크
            return SimpleNamespace(content='{"items": []}')
        if '"price_max"' in prompt:     # 프롬프트5 조건 → 필터 (검색어는 조건 그대로 쓰게 비움)
            return SimpleNamespace(content='{"keywords": ""}')
        if '"decisions"' in prompt:     # 프롬프트6 후보 판정
            return SimpleNamespace(content='{"decisions": []}')
        return SimpleNamespace(content="가짜 답변입니다. 공고 메타데이터를 보세요 [근거 1]")


class Pipeline:
    def __init__(self, cfg, fake=False, on_progress=None, chroma_dir=None, cache_dir=None):
        """fake: 가짜 LLM·임베딩. chroma_dir/cache_dir: 저장 폴더를 바꿀 때 (화면 테스트용)."""
        self.cfg = cfg
        self.fake = fake
        self.chroma_dir = Path(chroma_dir) if chroma_dir else (FAKE_CHROMA if fake else path_of(cfg, "chroma"))
        self.cache_dir = Path(cache_dir) if cache_dir else (FAKE_CACHE if fake else path_of(cfg, "cache"))
        chroma_dir = self.chroma_dir
        try:
            emb, self.embedding_model = make_embeddings(
                cfg["models"]["embedding"], env("OPENAI_API_KEY"), env("OPENAI_BASE_URL"), fake=fake)
            self.meta_store = open_collection(BID_META, emb, self.embedding_model, chroma_dir)
            self.docs_store = open_collection(BID_DOCS, emb, self.embedding_model, chroma_dir)
        except StoreError as e:
            raise PipelineError(str(e)) from None
        if count(self.meta_store) == 0:
            raise PipelineError(NO_META_INDEX)

        if fake:
            self.llm = FakeLLM()
        else:
            m = cfg["models"]
            self.llm = make_llm(m["llm"], env("OPENAI_API_KEY"), env("OPENAI_BASE_URL"), m.get("llm_temperature", 0),
                                m.get("llm_timeout", 12), m.get("llm_retries", 2))

        g = cfg["g2b"]
        self.fetcher = DocFetcher(self.cache_dir, timeout=cfg["collect"]["download_timeout"],
                                  retries=g["retries"], min_interval=g["min_interval"])
        self.on_progress = on_progress
        self._collector = None
        self.retriever = Retriever(self.meta_store, self.docs_store, cfg["retrieve"])
        self.graph = build_graph(self.retriever, self.llm)

    def bid(self, bid_no):
        """(항목 텍스트, 메타데이터, 첨부 목록). 없으면 None."""
        got = self.meta_store._collection.get(ids=[bid_no], include=["documents", "metadatas"])
        if not got["ids"]:
            return None
        meta = got["metadatas"][0]
        return got["documents"][0], meta, json.loads(meta.get("attachments") or "[]")

    @property
    def collector(self):
        if self._collector is None:  # 공통 규정 풀은 처음 쓸 때 한 번 만든다
            metas = self.meta_store._collection.get(include=["metadatas"])["metadatas"]
            pool = build_common_pool(json.loads(m.get("attachments") or "[]") for m in metas)
            self._collector = Collector(self.llm, self.fetcher, self.docs_store,
                                        Path(self.cache_dir) / "collect_log.json", self.cfg["chunk"], pool,
                                        max_queries=self.cfg["collect"]["max_queries"],
                                        on_progress=self.on_progress or (lambda m: None))
        return self._collector

    def warm_up(self):
        """GMS 연결을 미리 열어 둔다 (뒤에서 실행). 첫 호출이 9~20초 걸려서 (2026-10-22 실측) 화면이 뜰 때 한 번 부른다."""
        if self.fake:
            return

        def run():
            try:
                self.docs_store._embedding_function.embed_query("연결 확인")
                self.llm.invoke("1")
            except Exception:  # 미리 연결은 실패해도 된다. 실제 질문 때 다시 연결한다
                log.info("미리 연결 실패", exc_info=True)
        threading.Thread(target=run, daemon=True).start()

    def bids(self):
        """[메타데이터] 전체 공고 (사이드바 목록용)."""
        return self.meta_store._collection.get(include=["metadatas"])["metadatas"]

    def collected_docs(self, bid_no):
        """이 공고에 수집된 문서 [{"title", "source_type", "chunks"}] (공통 규정 제외)."""
        got = self.docs_store._collection.get(where={"bid_no": bid_no}, include=["metadatas"])
        docs = {}
        for m in got["metadatas"]:
            d = docs.setdefault(m["doc_id"], {"title": m["doc_title"], "source_type": m["source_type"],
                                              "url": m["source_url"], "chunks": 0})
            d["chunks"] += 1
        return list(docs.values())

    def collect(self, bid_no, question, on_progress=None, always_types=None):
        """on_progress: 이번 수집 동안만 쓸 진행 안내 콜백 (화면의 상태 표시).
        always_types: 항상 수집할 문서 종류 (기본: 공고서만)."""
        found = self.bid(bid_no)
        if not found:
            raise PipelineError(f"공고 {bid_no}가 색인에 없습니다")
        text, meta, attachments = found
        level = bid_gov_level(meta.get("demand_agency"), meta.get("notice_agency"), [a["name"] for a in attachments])
        collector = self.collector
        saved = collector.on_progress
        if on_progress:
            collector.on_progress = on_progress
        try:
            kw = {"always_types": tuple(always_types)} if always_types else {}
            return collector.collect(bid_no, text, attachments, question, gov_level=level, **kw)
        finally:
            collector.on_progress = saved

    def answer(self, bid_no, question, search_type=None):
        """LangGraph 실행 → {"evidence", "answer", "citations", "notice"}."""
        state = {"bid_no": bid_no, "question": question}
        if search_type:
            state["search_type"] = search_type
        return self.graph.invoke(state)
