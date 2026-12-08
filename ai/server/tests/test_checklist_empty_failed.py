"""FR-PRESPEC-02.10: 읽힌 규격서가 있는데 세 칸이 모두 비면 /checklist는 500 AI_FAILED

원본 RAG(ask_fn)만 가짜로 두고, /checklist → PrespecAdapter.checklist → to_checklist 는 실제 코드로 돌린다.
"""
from fastapi.testclient import TestClient

from app.main import create_app
from app.prespec_adapter import PrespecAdapter
from tests.test_ask import FAKE_ENV, HEADERS
from tests.test_prespec_adapter import RAW, FakeReader

NO = "R26BD1"
NO_TITLE_ANSWER = "규격서를 살펴봤지만 정리할 내용이 없습니다."  # '## 칸 제목'이 없는 답
ONE_SECTION_ANSWER = "## 제출 서류\n- [ ] 사업자등록증 [근거 1]"
PARTIAL = "규격서 1개를 읽지 못해 일부만 반영했어요. 잠시 후 다시 시도해 주세요."
UNREADABLE = "이 사업의 규격서에서 읽을 수 있는 글자를 찾지 못했어요(내려받기 실패 1개). 사전규격 정보만으로 답합니다."
CITATION = {"n": 1, "title": "규격서.pdf", "loc": "p.1", "url": "https://x/1"}


def fake_ask(answer, citations=(), doc_notice=None):
    def run(no, question, task=None, search_queries=None):
        return {"answer": answer, "citations": list(citations), "doc_notice": doc_notice, "notice": None}

    return run


def client(ask_fn):
    app = create_app(env=dict(FAKE_ENV), prespec_rag=PrespecAdapter(FakeReader(RAW), ask_fn=ask_fn))
    return TestClient(app)


def checklist(c):
    return c.post("/checklist", headers=HEADERS, json={"preSpecNo": NO})


# 1
def test_읽힌_규격서가_있는데_세_칸이_모두_비면_500_AI_FAILED만_돌려준다():
    res = checklist(client(fake_ask(NO_TITLE_ANSWER)))
    assert res.status_code == 500
    assert res.json() == {"code": "AI_FAILED"}


# 2
def test_한_칸만_항목이_있으면_200이다():
    res = checklist(client(fake_ask(ONE_SECTION_ANSWER, [CITATION])))
    assert res.status_code == 200


# 3
def test_일부만_반영_안내가_있어도_세_칸이_모두_비면_500이다():
    res = checklist(client(fake_ask(NO_TITLE_ANSWER, doc_notice=PARTIAL)))
    assert res.status_code == 500


# 4
def test_읽힌_규격서가_없고_세_칸이_모두_비면_기존_안내와_함께_200이다():
    res = checklist(client(fake_ask(NO_TITLE_ANSWER, doc_notice=UNREADABLE)))
    assert res.status_code == 200
    assert res.json()["docNotice"] == UNREADABLE


# 5
def test_세_칸이_모두_비면_근거가_있어도_500이다():
    res = checklist(client(fake_ask(NO_TITLE_ANSWER, [CITATION])))
    assert res.status_code == 500


# 6
def test_같은_답이어도_ask_사전규격_질문은_200_그대로다():
    res = client(fake_ask(NO_TITLE_ANSWER)).post(
        "/ask", headers=HEADERS,
        json={"targetType": "PRE_SPEC", "targetNo": NO, "question": "질문입니다"},
    )
    assert res.status_code == 200
