"""BUG-989 공고 질문에서 LLM 호출이 실패하면 POST /ask가 500 AI_FAILED여야 한다 (200 DONE 아님)."""
from fastapi.testclient import TestClient

from app.main import create_app

from tests.test_ask import FAKE_ENV, HEADERS
from tests.test_bid_adapter import BID_NO, QUESTION, FakeLLM, make_adapter

SECRET_ERROR = "비밀연결오류문자열-sk-leak"


def _fail(prompt):
    raise RuntimeError(SECRET_ERROR)


def test_공고_답변_LLM이_예외를_던지면_ask가_500_AI_FAILED를_돌려준다(tmp_path):
    adapter, _, _, _ = make_adapter(tmp_path, llm=FakeLLM(_fail))
    client = TestClient(create_app(FAKE_ENV, bid_rag=adapter), raise_server_exceptions=False)

    res = client.post("/ask", json={"targetType": "BID", "targetNo": BID_NO, "question": QUESTION}, headers=HEADERS)

    assert res.status_code == 500
    assert res.json() == {"code": "AI_FAILED"}
    assert SECRET_ERROR not in res.text
