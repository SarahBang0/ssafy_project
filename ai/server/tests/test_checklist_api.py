import pytest
from fastapi.testclient import TestClient

from app.main import create_app
from app.rag import TargetNotFound
from tests.test_ask import FAKE_ENV, HEADERS, FakeRag

CHECKLIST = {
    "sections": [
        {"name": "제출 서류", "items": ["사업자등록증 [근거 1]"]},
        {"name": "투입 인력", "items": []},
        {"name": "수행 실적", "items": []},
    ],
    "citations": [{"n": 1, "title": "규격서.pdf", "location": "3쪽", "url": "https://x/1"}],
    "notice": None,
    "docNotice": None,
}


class FakeChecklist:
    def __init__(self, result=None, error=None):
        self.calls = []
        self.result = CHECKLIST if result is None else result
        self.error = error

    def __call__(self, pre_spec_no):
        self.calls.append(pre_spec_no)
        if self.error:
            raise self.error
        return self.result


def make(fn):
    app = create_app(env=dict(FAKE_ENV), bid_rag=FakeRag(), prespec_rag=FakeRag(), prespec_checklist=fn)
    return TestClient(app)


def post(client, body, headers=HEADERS):
    return client.post("/checklist", headers=headers, json=body)


def test_정상_요청은_함수_결과를_그대로_200으로_돌려주고_번호로_한_번_부른다():
    fn = FakeChecklist()
    res = post(make(fn), {"preSpecNo": "R26BD1"})
    assert res.status_code == 200
    assert res.json() == CHECKLIST
    assert fn.calls == ["R26BD1"]


@pytest.mark.parametrize("body", [{}, {"preSpecNo": ""}, {"preSpecNo": "A" * 41}, {"preSpecNo": 123}])
def test_preSpecNo가_잘못되면_400_INVALID_INPUT이고_함수는_안_불린다(body):
    fn = FakeChecklist()
    res = post(make(fn), body)
    assert res.status_code == 400
    assert res.json() == {"code": "INVALID_INPUT"}
    assert fn.calls == []


def test_JSON이_아닌_본문은_400_INVALID_INPUT이고_함수는_안_불린다():
    fn = FakeChecklist()
    res = make(fn).post("/checklist", headers=HEADERS, content="not json")
    assert res.status_code == 400
    assert res.json() == {"code": "INVALID_INPUT"}
    assert fn.calls == []


def test_preSpecNo가_40자면_통과한다():
    fn = FakeChecklist()
    res = post(make(fn), {"preSpecNo": "A" * 40})
    assert res.status_code == 200
    assert fn.calls == ["A" * 40]


def test_대상이_없으면_404_TARGET_NOT_FOUND():
    res = post(make(FakeChecklist(error=TargetNotFound("R26BD1"))), {"preSpecNo": "R26BD1"})
    assert res.status_code == 404
    assert res.json() == {"code": "TARGET_NOT_FOUND"}


def test_예상치_못한_오류는_500_AI_FAILED만_돌려주고_비밀은_새지_않는다():
    res = post(make(FakeChecklist(error=RuntimeError("비밀 gms-secret"))), {"preSpecNo": "R26BD1"})
    assert res.status_code == 500
    assert res.json() == {"code": "AI_FAILED"}
    assert "gms-secret" not in res.text


def test_내부_키가_없으면_401이고_함수는_안_불린다():
    fn = FakeChecklist()
    res = post(make(fn), {"preSpecNo": "R26BD1"}, headers={})
    assert res.status_code == 401
    assert fn.calls == []
