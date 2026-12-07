from types import SimpleNamespace

import pytest
from langchain_core.runnables import RunnableLambda

from prespec_rag import briefing, config, doc_index, rag_graph
from prespec_rag import vector_store as vs
from prespec_rag.doc_sources import Candidate

ITEM = {"bfSpecRgstNo": "R26BD1", "prdctClsfcNoNm": "테스트 사업"}
QUERIES = list(briefing.TASKS["checklist"]["search_queries"])


class Counters:
    def __init__(self):
        self.llm = 0
        self.candidates = 0
        self.download = 0
        self.embed = 0

    def reset(self):
        self.__init__()


class FakeSource:
    def __init__(self, c):
        self.c = c

    def candidates(self, item, queries, skip_ids=frozenset()):
        self.c.candidates += 1
        if "spec1" in skip_ids:
            return []
        self.c.download += 1
        return [Candidate("R26BD1", "spec1", "규격서.pdf", "규격서")]


@pytest.fixture
def env(monkeypatch, tmp_path):
    c = Counters()

    def fake_chat():
        def run(_):
            c.llm += 1
            # 호출마다 다른 검색어를 돌려줘서, 프롬프트1이 불리면 새 검색어가 생기게 한다
            return SimpleNamespace(text=f'["LLM 검색어 {c.llm}"]')

        return RunnableLambda(run)

    orig_log = doc_index.CollectLog
    monkeypatch.setattr(doc_index, "CollectLog", lambda: orig_log(tmp_path / "collect_log.json"))
    monkeypatch.setattr(doc_index, "get_chat", fake_chat)
    monkeypatch.setattr(doc_index, "SOURCES", [FakeSource(c)])
    monkeypatch.setattr(vs, "get_store", lambda name: object())

    def fake_index(store, cand):
        c.embed += 1
        return doc_index.INDEXED, 3

    monkeypatch.setattr(doc_index, "_index_one", fake_index)
    return c


def test_queries를_주면_프롬프트1을_부르지_않고_그_검색어로_수집한다(env):
    report = doc_index.collect(ITEM, "질문", on_status=lambda s: None, queries=QUERIES)
    assert env.llm == 0
    assert report["queries"] == QUERIES


def test_같은_queries로_다시_수집하면_내려받기와_임베딩을_하지_않는다(env):
    doc_index.collect(ITEM, "질문", on_status=lambda s: None, queries=QUERIES)
    env.reset()
    report = doc_index.collect(ITEM, "질문", on_status=lambda s: None, queries=QUERIES)
    assert env.llm == 0
    assert (env.candidates, env.download, env.embed) == (0, 0, 0)
    assert report["skipped"] is True


@pytest.fixture
def graph(monkeypatch):
    seen = []

    def fake_collect(item, question, on_status=print, queries=None):
        seen.append(queries)
        return {"queries": queries or []}

    monkeypatch.setattr(rag_graph, "collect", fake_collect)
    monkeypatch.setattr(rag_graph.pd, "get_item", lambda no: ITEM)
    monkeypatch.setattr(rag_graph, "retrieve_many", lambda no, qs: [{"source_type": "규격서"}])
    monkeypatch.setattr(rag_graph, "retrieve", lambda no, q, queries=None: [{"source_type": "규격서"}])
    monkeypatch.setattr(rag_graph, "unreadable_notice", lambda item, collected: "")
    return seen


def test_search_queries가_있으면_collect에_그_검색어를_넘긴다(graph):
    rag_graph.retrieve_node(
        {"item_id": "R26BD1", "question": "q", "search_queries": QUERIES}, {"configurable": {}}
    )
    assert graph == [QUERIES]


def test_search_queries가_없으면_collect에_queries_None을_넘긴다(graph):
    rag_graph.retrieve_node({"item_id": "R26BD1", "question": "q"}, {"configurable": {}})
    assert graph == [None]
