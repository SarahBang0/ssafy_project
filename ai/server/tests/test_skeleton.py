import hmac
import logging

import pytest
from fastapi.testclient import TestClient

from app.main import REQUIRED_ENV, MissingEnvError, create_app

INTERNAL_KEY = "test-internal-key-123"
DB_PASSWORD = "pw-secret-xyz"
GMS_KEY = "gms-secret-abc"

FAKE_ENV = {
    "AI_INTERNAL_KEY": INTERNAL_KEY,
    "GMS_KEY": GMS_KEY,
    "GMS_BASE_URL": "https://gms.example.test/v1",
    "AI_DB_HOST": "db.example.test",
    "AI_DB_PORT": "3306",
    "AI_DB_NAME": "bid_db",
    "AI_DB_USER": "ai_reader",
    "AI_DB_PASSWORD": DB_PASSWORD,
}


@pytest.fixture
def client():
    return TestClient(create_app(env=dict(FAKE_ENV)))


# --- 기준 1: /health ---


@pytest.mark.parametrize(
    "headers",
    [{}, {"X-Internal-Key": "wrong-key"}],
    ids=["키없음", "틀린키"],
)
def test_health는_키_없이도_200_ok를_준다(client, headers):
    res = client.get("/health", headers=headers)

    assert res.status_code == 200
    assert res.json() == {"status": "ok"}


# --- 기준 2: 내부 키 ---


@pytest.mark.parametrize(
    "headers",
    [
        {},
        {"X-Internal-Key": ""},
        {"X-Internal-Key": "test-internal-key-124"},
        {"X-Internal-Key": INTERNAL_KEY + " "},
    ],
    ids=["키없음", "빈키", "한글자다른키", "끝에공백붙은키"],
)
def test_ask는_키가_없거나_틀리면_401_UNAUTHORIZED(client, headers):
    res = client.post("/ask", headers=headers)

    assert res.status_code == 401
    assert res.json() == {"code": "UNAUTHORIZED"}


def test_맞는_키로_없는_주소를_부르면_401이_아니라_404(client):
    res = client.get("/nope", headers={"X-Internal-Key": INTERNAL_KEY})

    assert res.status_code == 404


def test_키_비교는_hmac_compare_digest를_거친다(client, monkeypatch):
    calls = []
    original = hmac.compare_digest

    def spy(a, b):
        calls.append((a, b))
        return original(a, b)

    monkeypatch.setattr(hmac, "compare_digest", spy)

    client.post("/ask", headers={"X-Internal-Key": "any-key"})

    assert len(calls) >= 1


# --- 기준 3: 필수 환경변수 ---


def _missing_cases():
    without_password = {k: v for k, v in FAKE_ENV.items() if k != "AI_DB_PASSWORD"}
    blank_gms = {**FAKE_ENV, "GMS_KEY": "   "}
    return [
        (without_password, {"AI_DB_PASSWORD"}),
        (blank_gms, {"GMS_KEY"}),
        ({}, set(REQUIRED_ENV)),
    ]


@pytest.mark.parametrize(
    "env, missing",
    _missing_cases(),
    ids=["비밀번호빠짐", "GMS_KEY공백뿐", "모두빠짐"],
)
def test_필수_변수가_비면_MissingEnvError이고_로그에_빠진_이름만_나온다(
    caplog, env, missing
):
    with caplog.at_level(logging.DEBUG):
        with pytest.raises(MissingEnvError):
            create_app(env=env)

    for name in missing:
        assert name in caplog.text
    for name in set(REQUIRED_ENV) - missing:
        assert name not in caplog.text


# --- 기준 4: 값 비노출 ---


def test_환경변수가_비어_서버가_안_켜질_때_로그에_값이_없다(caplog):
    env = {k: v for k, v in FAKE_ENV.items() if k != "GMS_KEY"}

    with caplog.at_level(logging.DEBUG):
        with pytest.raises(MissingEnvError):
            create_app(env=env)

    assert INTERNAL_KEY not in caplog.text
    assert DB_PASSWORD not in caplog.text


def test_401_응답과_로그에_키_값이_없다(client, caplog):
    sent = "sent-wrong-key-999"

    with caplog.at_level(logging.DEBUG):
        res = client.post("/ask", headers={"X-Internal-Key": sent})

    assert res.status_code == 401
    for secret in (INTERNAL_KEY, DB_PASSWORD, GMS_KEY, sent):
        assert secret not in res.text
        assert secret not in caplog.text
