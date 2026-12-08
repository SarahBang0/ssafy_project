"""FR-BID-06.6 ① POST /qualification 요청·응답 (가짜 처리 함수 주입)."""
import pytest
from fastapi.testclient import TestClient

from app.main import create_app
from tests.test_ask import FAKE_ENV, HEADERS, FakeRag

PROFILE = {
    "scale": "SMALL",
    "directProduction": True,
    "region": "서울특별시",
    "licenses": ["정보통신공사업"],
    "industry": "소프트웨어",
}
SERVER_JUDGEMENT = {
    "region": {"status": "MET", "detail": "서울특별시 소재"},
    "license": {"status": "NOT_MET", "detail": "정보통신공사업 미보유"},
}
BODY = {"bidNo": "R26BK001", "profile": PROFILE, "serverJudgement": SERVER_JUDGEMENT}

QUALIFICATION = {
    "items": [
        {"name": "기업 규모", "requirement": "중소기업", "companyValue": "소기업", "status": "MET", "citations": [1]},
        {"name": "직접생산", "requirement": "직접생산확인증명서", "companyValue": "있음", "status": "NOT_MET",
         "citations": [2]},
    ],
    "citations": [
        {"n": 1, "title": "공고서.pdf", "location": "3쪽", "url": "https://example.test/a"},
        {"n": 2, "title": "공고서.pdf", "location": "4쪽", "url": "https://example.test/a"},
    ],
    "notice": None,
    "docNotice": None,
}


class FakeQualification:
    def __init__(self, result=None):
        self.calls = []
        self.result = QUALIFICATION if result is None else result

    def __call__(self, bid_no, profile, server_judgement):
        self.calls.append((bid_no, profile, server_judgement))
        return self.result


def make(fn):
    app = create_app(env=dict(FAKE_ENV), bid_rag=FakeRag(), prespec_rag=FakeRag(), bid_qualification=fn)
    return TestClient(app)


def post(client, body, headers=HEADERS):
    return client.post("/qualification", headers=headers, json=body)


# 1
def test_정상_요청은_처리_함수_결과를_그대로_200으로_돌려주고_세_값을_그대로_넘긴다():
    fn = FakeQualification()

    res = post(make(fn), BODY)

    assert res.status_code == 200
    assert res.json() == QUALIFICATION
    assert fn.calls == [("R26BK001", PROFILE, SERVER_JUDGEMENT)]


# 2
@pytest.mark.parametrize(
    "body",
    [
        {"profile": PROFILE, "serverJudgement": SERVER_JUDGEMENT},
        {**BODY, "bidNo": ""},
        {**BODY, "bidNo": "A" * 41},
        {**BODY, "profile": "문자열"},
        {"bidNo": "R26BK001", "profile": PROFILE},
    ],
    ids=["bidNo_없음", "bidNo_빈_문자열", "bidNo_41자", "profile_문자열", "serverJudgement_없음"],
)
def test_요청이_잘못되면_400_INVALID_INPUT이고_처리_함수는_안_불린다(body):
    fn = FakeQualification()

    res = post(make(fn), body)

    assert res.status_code == 400
    assert res.json() == {"code": "INVALID_INPUT"}
    assert fn.calls == []


def test_JSON이_아닌_본문은_400_INVALID_INPUT이고_처리_함수는_안_불린다():
    fn = FakeQualification()

    res = make(fn).post("/qualification", headers=HEADERS, content="not json")

    assert res.status_code == 400
    assert res.json() == {"code": "INVALID_INPUT"}
    assert fn.calls == []


# 3 (회귀 보호: 기존 미들웨어)
def test_내부_키가_없으면_401이고_처리_함수는_안_불린다():
    fn = FakeQualification()

    res = post(make(fn), BODY, headers={})

    assert res.status_code == 401
    assert fn.calls == []


# ② 15 (회귀 보호)
def test_처리_함수가_TargetNotFound를_던지면_404_TARGET_NOT_FOUND다():
    from app.rag import TargetNotFound

    def fn(bid_no, profile, judgement):
        raise TargetNotFound(bid_no)

    res = post(make(fn), BODY)

    assert res.status_code == 404
    assert res.json() == {"code": "TARGET_NOT_FOUND"}


# ② 16 (회귀 보호)
def test_처리_함수가_예외를_던지면_500_AI_FAILED다():
    def fn(bid_no, profile, judgement):
        raise RuntimeError("boom")

    res = post(make(fn), BODY)

    assert res.status_code == 500
    assert res.json() == {"code": "AI_FAILED"}
