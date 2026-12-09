"""FR-AI-02.1 POST /summary 요청·응답·로그 (가짜 처리 함수 주입)."""
import logging

import pytest
from fastapi.testclient import TestClient

from app.bid_adapter import DocUnavailable
from app.main import create_app
from app.rag import TargetNotFound
from tests.test_ask import FAKE_ENV, HEADERS, FakeRag

FIELDS = {
    "qualification": "지역 제한: 서울특별시 / 면허 제한: [정보통신공사업]",
    "amount": "추정가격 120,000,000원",
    "amountText": "120,000,000원",
    "evaluation": "적격심사제",
    "schedule": "공고 2026-12-01 10:00 / 마감 2026-12-10 18:00 / 개찰 2026-12-11 11:00",
    "closeText": "2026-12-10 18:00",
}
BODY = {"bidNo": "R26BK001", "bidOrd": "000", "fields": FIELDS}
RESULT = {"lines": ["자격 줄 비밀문장A", "금액 줄 비밀문장B", "일정 줄 비밀문장C"]}


class FakeSummary:
    def __init__(self, result=None, error=None):
        self.calls = []
        self.result = RESULT if result is None else result
        self.error = error

    def __call__(self, bid_no, bid_ord, fields):
        self.calls.append((bid_no, bid_ord, fields))
        if self.error:
            raise self.error
        return self.result


def make(fn):
    app = create_app(env=dict(FAKE_ENV), bid_rag=FakeRag(), prespec_rag=FakeRag(), bid_summary=fn)
    return TestClient(app)


def post(client, body, headers=HEADERS):
    return client.post("/summary", headers=headers, json=body)


def test_정상_요청은_처리_함수_결과를_그대로_200으로_돌려주고_세_값을_그대로_넘긴다():
    fn = FakeSummary()

    res = post(make(fn), BODY)

    assert res.status_code == 200
    assert res.json() == RESULT
    assert fn.calls == [("R26BK001", "000", FIELDS)]


# 9
@pytest.mark.parametrize(
    "body",
    [
        {"bidOrd": "000", "fields": FIELDS},
        {**BODY, "bidNo": "A" * 41},
        {"bidNo": "R26BK001", "fields": FIELDS},
        {**BODY, "bidOrd": "0001"},
        {**BODY, "bidOrd": 0},
        {**BODY, "fields": "문자열"},
        {**BODY, "fields": {"qualification": None, "amount": "  ", "evaluation": None, "schedule": ""}},
        {**BODY, "fields": {**FIELDS, "amount": 5}},
    ],
    ids=["bidNo_없음", "bidNo_41자", "bidOrd_없음", "bidOrd_4자리", "bidOrd_숫자", "fields_문자열",
         "네_칸_모두_빔", "칸에_숫자"],
)
def test_요청이_잘못되면_400_INVALID_INPUT이고_처리_함수는_안_불린다(body):
    fn = FakeSummary()

    res = post(make(fn), body)

    assert res.status_code == 400
    assert res.json() == {"code": "INVALID_INPUT"}
    assert fn.calls == []


def test_네_칸_중_평가방식만_값이_있어도_200이다():
    fn = FakeSummary()
    fields = {"qualification": None, "amount": None, "evaluation": "적격심사제", "schedule": None}

    res = post(make(fn), {**BODY, "fields": fields})

    assert res.status_code == 200
    assert len(fn.calls) == 1


# 4
def test_처리_함수가_예외를_던지면_500_AI_FAILED이고_예외_이름과_원문과_키가_없다():
    fn = FakeSummary(error=ValueError("LLM원문-SECRET-RAW"))

    res = post(make(fn), BODY)

    assert res.status_code == 500
    assert res.json() == {"code": "AI_FAILED"}
    for leaked in ("ValueError", "LLM원문-SECRET-RAW", FAKE_ENV["GMS_KEY"], FAKE_ENV["AI_INTERNAL_KEY"]):
        assert leaked not in res.text


# 6
def test_처리_함수가_DocUnavailable을_던지면_500_DOC_UNAVAILABLE이다():
    res = post(make(FakeSummary(error=DocUnavailable("공고서"))), BODY)

    assert res.status_code == 500
    assert res.json() == {"code": "DOC_UNAVAILABLE"}


# 7
def test_처리_함수가_TargetNotFound를_던지면_404_TARGET_NOT_FOUND다():
    res = post(make(FakeSummary(error=TargetNotFound("R26BK001"))), BODY)

    assert res.status_code == 404
    assert res.json() == {"code": "TARGET_NOT_FOUND"}


# 10
def test_200_로그에는_bidNo_결과_걸린_시간이_있고_줄_글자는_없다(caplog):
    caplog.set_level(logging.INFO, logger="app.main")

    post(make(FakeSummary()), BODY)

    text = "\n".join(r.getMessage() for r in caplog.records if r.name == "app.main")
    assert "R26BK001" in text
    assert "result=OK" in text
    assert "elapsedMs=" in text
    assert "비밀문장" not in text


def test_500_로그에는_bidNo_결과_걸린_시간이_있고_LLM_원문은_없다(caplog):
    caplog.set_level(logging.INFO, logger="app.main")

    post(make(FakeSummary(error=ValueError("LLM원문-SECRET-RAW"))), BODY)

    text = "\n".join(r.getMessage() for r in caplog.records if r.name == "app.main")
    assert "R26BK001" in text
    assert "result=AI_FAILED" in text
    assert "elapsedMs=" in text
    assert "LLM원문-SECRET-RAW" not in text


# 10 (회귀 보호: 기존 미들웨어)
def test_내부_키가_없으면_401이고_처리_함수는_안_불린다():
    fn = FakeSummary()

    res = post(make(fn), BODY, headers={})

    assert res.status_code == 401
    assert fn.calls == []
