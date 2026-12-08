"""FR-PRESPEC-02.9: 규격서를 일부만 읽으면 docNotice 안내, 실패 문서는 다시 받기

내려받기·글자 뽑기/색인·LLM·검색만 가짜로 두고, /checklist·/ask → PrespecAdapter → rag_graph.ask → collect 는 실제 코드로 돌린다.
"""
from types import SimpleNamespace

import pytest
from fastapi.testclient import TestClient
from langchain_core.runnables import RunnableLambda

from app.main import create_app
from app.prespec_adapter import PrespecAdapter
from prespec_rag import doc_index, prespec_data, rag_graph
from prespec_rag import vector_store as vs
from prespec_rag.doc_sources import Candidate

from tests.test_ask import FAKE_ENV, HEADERS
from tests.test_prespec_adapter import RAW, FakeReader

NO = "R26BD1"
PARTIAL = "규격서 {m}개를 읽지 못해 일부만 반영했어요. 잠시 후 다시 시도해 주세요."
UNREADABLE_ONE_FAIL = (
    "이 사업의 규격서에서 읽을 수 있는 글자를 찾지 못했어요(내려받기 실패 1개). 사전규격 정보만으로 답합니다."
)

# 문서 번호 → 파일명. '규격서'가 들어가면 핵심 문서(항상 색인), 아니면 프롬프트2가 고른다
CORE1, CORE2, CORE3 = "규격서.pdf", "과업지시서.hwp", "제안요청서.pdf"
OTHER = "참고자료.pdf"


class World:
    """가짜 세상: 문서별 상태(내려받기 실패 / 색인 결과)와 호출 횟수"""

    def __init__(self):
        self.titles = {}          # doc_id → 파일명
        self.download_fail = set()  # 내려받기에 실패하는 doc_id
        self.index_result = {}    # doc_id → "ok" | "empty" | "fail" (없으면 ok)
        self.downloads = {}       # doc_id → 내려받기 시도 횟수
        self.indexed = []         # 색인에 성공한 doc_id (검색 가능한 규격서 청크)

    def docs(self, **spec):
        for doc_id, title in spec.items():
            self.titles[doc_id] = title


class FakeSource:
    source_type = "규격서"

    def __init__(self, w):
        self.w = w

    def candidates(self, item, queries, skip_ids=frozenset()):
        out = []
        for doc_id, title in self.w.titles.items():
            if doc_id in skip_ids:
                continue
            self.w.downloads[doc_id] = self.w.downloads.get(doc_id, 0) + 1
            if doc_id in self.w.download_fail:
                out.append(Candidate(NO, doc_id, f"첨부파일 {doc_id}", "규격서", error="내려받기 실패: ReadTimeout"))
            else:
                out.append(Candidate(NO, doc_id, title, "규격서"))
        return out


@pytest.fixture
def w(monkeypatch, tmp_path):
    world = World()
    orig_log = doc_index.CollectLog
    monkeypatch.setattr(doc_index, "CollectLog", lambda: orig_log(tmp_path / "collect_log.json"))
    monkeypatch.setattr(doc_index, "SOURCES", [FakeSource(world)])
    monkeypatch.setattr(vs, "get_store", lambda name: object())
    monkeypatch.setattr(vs, "count", lambda name: 0)  # unreadable_notice가 진짜 Chroma를 열지 않게

    def fake_index(store, cand):
        kind = world.index_result.get(cand.doc_id, "ok")
        if kind == "fail":
            cand.error = "색인 실패: RuntimeError"
            return doc_index.FAILED, 0
        if kind == "empty":
            return doc_index.EMPTY, 0
        world.indexed.append(cand.doc_id)
        return doc_index.INDEXED, 3

    monkeypatch.setattr(doc_index, "_index_one", fake_index)

    def fake_chat():
        def run(inputs):
            text = inputs.to_string() if hasattr(inputs, "to_string") else str(inputs)
            if OTHER in text:  # 프롬프트2: 핵심 문서가 아닌 첨부는 모두 포함
                ids = [d for d, t in world.titles.items() if t == OTHER]
                return SimpleNamespace(
                    text="[" + ",".join(f'{{"id":"{d}","include":true,"reason":"관련"}}' for d in ids) + "]"
                )
            return SimpleNamespace(text='["검색어"]')  # 프롬프트1(/ask) 또는 프롬프트3 답변

        return RunnableLambda(run)

    monkeypatch.setattr(doc_index, "get_chat", fake_chat)
    monkeypatch.setattr(
        rag_graph, "get_chat",
        lambda: RunnableLambda(lambda _: SimpleNamespace(text="## 제출 서류\n- [ ] 사업자등록증 [근거 1]")),
    )
    monkeypatch.setattr(prespec_data, "spec_doc_urls", lambda item: [f"https://x/{i}" for i in range(1, 6)])

    def fake_evidence():
        meta = {"chunk_id": NO, "text": "사업 정보", "source_type": prespec_data.SOURCE_META,
                "title": "테스트 사업 · 사전규격 정보", "loc": "", "url": "", "score": None}
        docs = [{"chunk_id": f"{NO}:{d}:0001", "text": "본문", "source_type": "규격서", "title": world.titles[d],
                 "loc": "p.1", "url": "", "score": 0.1} for d in world.indexed]
        evidence = [meta] + docs
        for n, ev in enumerate(evidence, 1):
            ev["n"] = n
        return evidence

    monkeypatch.setattr(rag_graph, "retrieve_many", lambda no, qs: fake_evidence())
    monkeypatch.setattr(rag_graph, "retrieve", lambda no, q, queries=None: fake_evidence())
    rag_graph._GRAPH = None
    return world


def client():
    app = create_app(env=dict(FAKE_ENV), prespec_rag=PrespecAdapter(FakeReader(RAW)))
    return TestClient(app)


def checklist_notice(c):
    res = c.post("/checklist", headers=HEADERS, json={"preSpecNo": NO})
    assert res.status_code == 200
    return res.json()["docNotice"]


# 1
def test_규격서_2개_중_1개_내려받기에_실패하면_1개를_읽지_못했다는_안내가_나온다(w):
    w.docs(spec1=CORE1, spec2=CORE2)
    w.download_fail = {"spec2"}
    assert checklist_notice(client()) == PARTIAL.format(m=1)


# 2
def test_규격서_1개가_색인_오류로_실패해도_1개를_읽지_못했다는_안내가_나온다(w):
    w.docs(spec1=CORE1, spec2=CORE2)
    w.index_result = {"spec2": "fail"}
    assert checklist_notice(client()) == PARTIAL.format(m=1)


# 3
def test_실패한_규격서가_2개면_안내의_개수가_2로_바뀐다(w):
    w.docs(spec1=CORE1, spec2=CORE2, spec3=CORE3)
    w.download_fail = {"spec2"}
    w.index_result = {"spec3": "fail"}
    assert checklist_notice(client()) == PARTIAL.format(m=2)


# 4
def test_스캔본_1개와_정상_1개면_안내가_없다(w):
    w.docs(spec1=CORE1, spec2=CORE2)
    w.index_result = {"spec2": "empty"}
    assert checklist_notice(client()) is None


# 5
def test_규격서가_모두_정상이면_안내가_없다(w):
    w.docs(spec1=CORE1, spec2=CORE2)
    assert checklist_notice(client()) is None


# 6
def test_실패한_규격서뿐이고_읽힌_규격서가_없으면_기존_읽을_수_없음_안내_그대로다(w):
    w.docs(spec1=CORE1)
    w.download_fail = {"spec1"}
    assert checklist_notice(client()) == UNREADABLE_ONE_FAIL


# 7
def test_주요_문서가_아닌_첨부의_내려받기_실패는_다시_부르면_그_문서만_다시_받고_안내가_사라진다(w):
    w.docs(spec1=CORE1, spec2=OTHER)
    w.download_fail = {"spec2"}
    c = client()
    assert checklist_notice(c) == PARTIAL.format(m=1)
    assert w.downloads == {"spec1": 1, "spec2": 1}

    w.download_fail = set()  # 이번엔 내려받기 성공
    assert checklist_notice(c) is None
    assert w.downloads == {"spec1": 1, "spec2": 2}  # 이미 읽은 spec1은 다시 받지 않는다


# 8
def test_ask_사전규격_질문도_같은_안내_문구를_돌려준다(w):
    w.docs(spec1=CORE1, spec2=CORE2)
    w.download_fail = {"spec2"}
    res = client().post(
        "/ask", headers=HEADERS,
        json={"targetType": "PRE_SPEC", "targetNo": NO, "question": "질문입니다"},
    )
    assert res.status_code == 200
    assert res.json()["docNotice"] == PARTIAL.format(m=1)
