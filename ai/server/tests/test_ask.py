import logging

import pytest
from fastapi.testclient import TestClient

from app.main import create_app
from app.rag import Citation, RagResult, TargetNotFound

INTERNAL_KEY = "test-internal-key-123"
HEADERS = {"X-Internal-Key": INTERNAL_KEY}
NO_CITATION_NOTICE = "답의 근거가 된 문서를 찾지 못했어요. 원문을 확인해 주세요."

FAKE_ENV = {
    "AI_INTERNAL_KEY": INTERNAL_KEY,
    "GMS_KEY": "gms-secret-abc",
    "GMS_BASE_URL": "https://gms.example.test/v1",
    "AI_DB_HOST": "db.example.test",
    "AI_DB_PORT": "3306",
    "AI_DB_NAME": "bid_db",
    "AI_DB_USER": "ai_reader",
    "AI_DB_PASSWORD": "pw-secret-xyz",
}

CITATIONS = [
    Citation(title="공고문.pdf", location="3쪽", url="https://example.test/a"),
    Citation(title="과업지시서.hwp", location="5쪽", url=None),
]


class FakeRag:
    def __init__(self, result=None, error=None):
        self.calls = []
        self.result = result or RagResult(answer="답입니다", citations=list(CITATIONS))
        self.error = error

    def __call__(self, target_no, question):
        self.calls.append((target_no, question))
        if self.error:
            raise self.error
        return self.result


def make(bid=None, prespec=None, raise_exc=True):
    bid = bid or FakeRag()
    prespec = prespec or FakeRag()
    app = create_app(env=dict(FAKE_ENV), bid_rag=bid, prespec_rag=prespec)
    return TestClient(app, raise_server_exceptions=raise_exc), bid, prespec


def ask(client, **over):
    body = {"targetType": "BID", "targetNo": "20250101", "question": "질문입니다"}
    body.update(over)
    body = {k: v for k, v in body.items() if v is not ...}
    return client.post("/ask", headers=HEADERS, json=body)


# --- 1·6 정상 ---


def test_공고_질문은_공고_RAG만_공백뺀_질문으로_부르고_근거번호를_매긴다():
    client, bid, prespec = make()

    res = ask(client, question="  질문입니다  ")

    assert res.status_code == 200
    assert bid.calls == [("20250101", "질문입니다")]
    assert prespec.calls == []
    assert res.json() == {
        "answer": "답입니다",
        "citations": [
            {"n": 1, "title": "공고문.pdf", "location": "3쪽", "url": "https://example.test/a"},
            {"n": 2, "title": "과업지시서.hwp", "location": "5쪽", "url": None},
        ],
        "notice": None,
        "docNotice": None,
    }


def test_사전규격_질문은_사전규격_RAG만_부른다():
    client, bid, prespec = make()

    res = ask(client, targetType="PRE_SPEC")

    assert res.status_code == 200
    assert prespec.calls == [("20250101", "질문입니다")]
    assert bid.calls == []


# --- 2 근거 없음 / docNotice ---


def test_근거가_없으면_빈_citations와_고정_notice를_준다():
    client, _, _ = make(bid=FakeRag(RagResult(answer="모르겠어요", citations=[])))

    body = ask(client).json()

    assert body["citations"] == []
    assert body["notice"] == NO_CITATION_NOTICE


def test_RAG가_준_docNotice는_그대로_내려간다():
    msg = "읽을 수 있는 문서가 없어 공고 정보만으로 답했어요."
    client, _, _ = make(bid=FakeRag(RagResult("답", list(CITATIONS), doc_notice=msg)))

    assert ask(client).json()["docNotice"] == msg


# --- 3 입력 경계 ---


@pytest.mark.parametrize(
    "question",
    ["가", "가" * 500, "😀" * 500, " " + "가" * 500 + " "],
    ids=["1자", "500자", "이모지500개", "공백포함502자"],
)
def test_질문_길이가_범위_안이면_200(question):
    client, _, _ = make()

    assert ask(client, question=question).status_code == 200


@pytest.mark.parametrize(
    "question",
    ["가" * 501, "   "],
    ids=["501자", "공백뿐"],
)
def test_질문이_길거나_공백뿐이면_400_INVALID_INPUT(question):
    client, bid, _ = make()

    res = ask(client, question=question)

    assert res.status_code == 400
    assert res.json() == {"code": "INVALID_INPUT"}
    assert bid.calls == []


def test_질문_길이_테스트_입력의_실제_길이가_맞다():
    assert len("😀" * 500) == 500
    assert len(" " + "가" * 500 + " ") == 502


@pytest.mark.parametrize("target_no", ["1" * 40], ids=["40자"])
def test_targetNo가_40자면_200(target_no):
    client, _, _ = make()

    assert ask(client, targetNo=target_no).status_code == 200


@pytest.mark.parametrize("target_no", ["", "1" * 41], ids=["빈값", "41자"])
def test_targetNo가_비었거나_41자면_400(target_no):
    client, _, _ = make()

    res = ask(client, targetNo=target_no)

    assert res.status_code == 400
    assert res.json() == {"code": "INVALID_INPUT"}


# --- 6 잘못된 본문 ---


@pytest.mark.parametrize(
    "over",
    [
        {"targetType": "bid"},
        {"targetType": "ETC"},
        {"targetType": ...},
        {"question": 123},
        {"question": None},
    ],
    ids=["소문자bid", "ETC", "targetType없음", "question숫자", "questionNull"],
)
def test_잘못된_입력은_422가_아니라_400_INVALID_INPUT(over):
    client, _, _ = make()

    res = ask(client, **over)

    assert res.status_code == 400
    assert res.json() == {"code": "INVALID_INPUT"}


def test_본문이_JSON이_아니면_400_INVALID_INPUT():
    client, _, _ = make()

    res = client.post("/ask", headers=HEADERS, content="not json")

    assert res.status_code == 400
    assert res.json() == {"code": "INVALID_INPUT"}


# --- 4·5 오류 ---


def test_RAG가_대상_없음이면_404_TARGET_NOT_FOUND():
    client, _, _ = make(bid=FakeRag(error=TargetNotFound()))

    res = ask(client)

    assert res.status_code == 404
    assert res.json() == {"code": "TARGET_NOT_FOUND"}


def test_RAG가_예외를_내면_500_AI_FAILED만_주고_내용은_숨긴다():
    client, _, _ = make(
        bid=FakeRag(error=RuntimeError("boom sk-secret-xyz")), raise_exc=False
    )

    res = ask(client)

    assert res.status_code == 500
    assert res.json() == {"code": "AI_FAILED"}
    assert "boom" not in res.text
    assert "sk-secret" not in res.text


# --- 로그 ---


def test_성공_로그에는_대상과_결과가_있고_질문과_답은_없다(caplog):
    client, _, _ = make(
        bid=FakeRag(RagResult("비밀답변본문", list(CITATIONS)))
    )

    with caplog.at_level(logging.DEBUG):
        res = ask(client, targetNo="NO-777", question="비밀질문본문")

    assert res.status_code == 200
    assert "targetType" in caplog.text
    assert "BID" in caplog.text
    assert "NO-777" in caplog.text
    assert "비밀질문본문" not in caplog.text
    assert "비밀답변본문" not in caplog.text


# --- 회귀 보호 (01.1, 처음부터 통과해도 됨) ---


def test_키_없이_틀린_본문을_보내도_400이_아니라_401():
    client, _, _ = make()

    res = client.post("/ask", content="not json")

    assert res.status_code == 401
    assert res.json() == {"code": "UNAUTHORIZED"}


# --- 11 RAG가 엉뚱한 값을 돌려줌 (리뷰 반려 뒤 추가, 2026-12-05 지은 승인) ---


class ReturnAs:
    def __init__(self, value):
        self.value = value

    def __call__(self, target_no, question):
        return self.value


@pytest.mark.parametrize(
    "value",
    [
        None,
        RagResult(answer="답", citations=None),
        RagResult(answer=None, citations=list(CITATIONS)),
        RagResult(answer="답", citations=[{"title": "t"}]),
    ],
    ids=["결과None", "근거None", "답None", "근거모양틀림"],
)
def test_RAG가_엉뚱한_값을_주면_500_AI_FAILED이고_결과_로그가_남는다(value, caplog):
    client, _, _ = make(bid=ReturnAs(value), raise_exc=False)
    with caplog.at_level(logging.DEBUG):
        res = ask(client)
    assert res.status_code == 500
    assert res.json() == {"code": "AI_FAILED"}
    assert "AI_FAILED" in caplog.text


def test_앱을_만들면_요청_로그가_INFO로_켜진다():
    # uvicorn 기본 설정은 우리 로거를 켜지 않아 INFO 요청 로그가 운영에서 사라진다 (#804 리뷰 참고 1)
    app_logger = logging.getLogger("app")
    before = app_logger.level
    app_logger.setLevel(logging.NOTSET)
    try:
        create_app(FAKE_ENV, bid_rag=FakeRag(), prespec_rag=FakeRag())
        assert logging.getLogger("app.main").isEnabledFor(logging.INFO)
    finally:
        app_logger.setLevel(before)
