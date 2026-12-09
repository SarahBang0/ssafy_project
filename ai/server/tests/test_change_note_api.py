"""FR-AI-06.1 POST /change-note 요청·응답·로그 (가짜 처리 함수 주입)."""
import logging

import pytest
from fastapi.testclient import TestClient

from app.bid_adapter import DocUnavailable
from app.main import create_app
from app.rag import TargetNotFound
from tests.test_ask import FAKE_ENV, HEADERS, FakeRag

FACTS = ["입찰 마감: 2026-10-20 10:00 → 2026-10-25 09:00 (5일 늦어짐) 비밀사실문장"]
BODY = {"bidNo": "R26BK001", "bidOrd": "001", "facts": FACTS, "addedFiles": ["정정공고문.pdf"]}
RESULT = {"text": "마감이 5일 늦어졌습니다 비밀해설문장"}


class FakeChangeNote:
    def __init__(self, result=None, error=None):
        self.calls = []
        self.result = RESULT if result is None else result
        self.error = error

    def __call__(self, bid_no, bid_ord, facts, added_files):
        self.calls.append((bid_no, bid_ord, facts, added_files))
        if self.error:
            raise self.error
        return self.result


def make(fn):
    app = create_app(env=dict(FAKE_ENV), bid_rag=FakeRag(), prespec_rag=FakeRag(), bid_change_note=fn)
    return TestClient(app)


def post(client, body, headers=HEADERS):
    return client.post("/change-note", headers=headers, json=body)


# 14
@pytest.mark.parametrize(
    "body,expected_files",
    [(BODY, ["정정공고문.pdf"]), ({k: v for k, v in BODY.items() if k != "addedFiles"}, [])],
    ids=["addedFiles_있음", "addedFiles_없음"],
)
def test_정상_요청은_처리_함수_결과를_200으로_돌려주고_값을_그대로_넘긴다(body, expected_files):
    fn = FakeChangeNote()

    res = post(make(fn), body)

    assert res.status_code == 200
    assert res.json() == RESULT
    assert fn.calls == [("R26BK001", "001", FACTS, expected_files)]


# 15
@pytest.mark.parametrize(
    "body",
    [
        {**BODY, "bidNo": ""},
        {**BODY, "bidNo": "A" * 41},
        {**BODY, "bidOrd": "1234"},
        {**BODY, "bidOrd": "a1"},
        {**BODY, "bidOrd": 1},
        {**BODY, "facts": []},
        {**BODY, "facts": "문자열"},
        {**BODY, "facts": [1]},
        {**BODY, "facts": ["  "]},
        {**BODY, "facts": ["사실"] * 31},
        {**BODY, "facts": ["가" * 301]},
        {**BODY, "addedFiles": "정정공고문.pdf"},
        {**BODY, "addedFiles": [1]},
        {**BODY, "addedFiles": ["a.pdf"] * 11},
        {**BODY, "addedFiles": ["가" * 201]},
        ["객체가", "아님"],
    ],
    ids=["bidNo_빈값", "bidNo_41자", "bidOrd_4자리", "bidOrd_문자섞임", "bidOrd_숫자형",
         "facts_빈_목록", "facts_문자열", "facts_숫자_원소", "facts_공백뿐", "facts_31개", "facts_301자",
         "addedFiles_문자열", "addedFiles_숫자_원소", "addedFiles_11개", "addedFiles_201자", "본문_객체_아님"],
)
def test_요청이_잘못되면_400_INVALID_INPUT이고_처리_함수는_안_불린다(body):
    fn = FakeChangeNote()

    res = post(make(fn), body)

    assert res.status_code == 400
    assert res.json() == {"code": "INVALID_INPUT"}
    assert fn.calls == []


# 16
def test_처리_함수가_예외를_던지면_500_AI_FAILED이고_예외_이름과_원문과_키가_없다():
    res = post(make(FakeChangeNote(error=ValueError("LLM원문-SECRET-RAW"))), BODY)

    assert res.status_code == 500
    assert res.json() == {"code": "AI_FAILED"}
    for leaked in ("ValueError", "LLM원문-SECRET-RAW", FAKE_ENV["GMS_KEY"], FAKE_ENV["AI_INTERNAL_KEY"]):
        assert leaked not in res.text


def test_처리_함수가_DocUnavailable을_던지면_500_DOC_UNAVAILABLE이다():
    res = post(make(FakeChangeNote(error=DocUnavailable("공고서"))), BODY)

    assert res.status_code == 500
    assert res.json() == {"code": "DOC_UNAVAILABLE"}


def test_처리_함수가_TargetNotFound를_던지면_404_TARGET_NOT_FOUND다():
    res = post(make(FakeChangeNote(error=TargetNotFound("R26BK001"))), BODY)

    assert res.status_code == 404
    assert res.json() == {"code": "TARGET_NOT_FOUND"}


# 17 (회귀 보호: 기존 미들웨어)
def test_내부_키가_없으면_401이고_처리_함수는_안_불린다():
    fn = FakeChangeNote()

    res = post(make(fn), BODY, headers={})

    assert res.status_code == 401
    assert fn.calls == []


# 18
def test_200_로그에는_bidNo_결과_걸린_시간이_있고_사실과_해설_글자는_없다(caplog):
    caplog.set_level(logging.INFO, logger="app.main")

    post(make(FakeChangeNote()), BODY)

    text = "\n".join(r.getMessage() for r in caplog.records if r.name == "app.main")
    assert "change-note bidNo=R26BK001" in text
    assert "result=OK" in text
    assert "elapsedMs=" in text
    assert "비밀사실문장" not in text
    assert "비밀해설문장" not in text


def test_500_로그에는_bidNo_결과_걸린_시간이_있고_LLM_원문은_없다(caplog):
    caplog.set_level(logging.INFO, logger="app.main")

    post(make(FakeChangeNote(error=ValueError("LLM원문-SECRET-RAW"))), BODY)

    text = "\n".join(r.getMessage() for r in caplog.records if r.name == "app.main")
    assert "change-note bidNo=R26BK001" in text
    assert "result=AI_FAILED" in text
    assert "elapsedMs=" in text
    assert "LLM원문-SECRET-RAW" not in text
