"""
외부 호출 공통 함수 테스트 (http_client.get)

requests.get과 time.sleep을 가짜로 바꿔 네트워크 없이, 기다리지 않고 재시도 규칙만 본다.
"""
import pytest
import requests

from prespec_rag import config
from prespec_rag import http_client

UA = "PrespecBriefingBot/0.1 (+https://github.com/SarahBang0/ssafy_project)"


class FakeResponse:
    def __init__(self, status_code, body="{}"):
        self.status_code = status_code
        self.body = body

    def json(self):
        import json
        return json.loads(self.body)


@pytest.fixture
def fake_net(monkeypatch):
    """replies: 상태 코드(int) 또는 예외. calls에 (url, params, headers, timeout), waits에 대기 시간이 쌓인다"""
    state = {"calls": [], "waits": []}

    def install(*replies):
        replies = list(replies)

        def fake_get(url, params=None, headers=None, timeout=None):
            state["calls"].append((url, params, headers, timeout))
            reply = replies.pop(0)
            if isinstance(reply, BaseException):
                raise reply
            return reply if isinstance(reply, FakeResponse) else FakeResponse(reply)

        monkeypatch.setattr(http_client.requests, "get", fake_get)
        monkeypatch.setattr(http_client.time, "sleep", lambda s: state["waits"].append(s))
        return state
    return install


def test_User_Agent와_타임아웃은_config_값(fake_net):
    state = fake_net(200)
    http_client.get("https://example.org/a")
    _, _, headers, timeout = state["calls"][0]
    assert config.HTTP_USER_AGENT == UA
    assert headers == {"User-Agent": UA}
    assert timeout == config.HTTP_TIMEOUT_SEC


def test_503이면_간격을_늘려_재시도하다_성공(fake_net):
    state = fake_net(503, 503, 200)
    res = http_client.get("https://example.org/a")
    assert res.status_code == 200
    assert len(state["calls"]) == 3
    assert state["waits"] == [1.0, 2.0]  # HTTP_BACKOFF_SEC=1, FACTOR=2


def test_끝내_실패하면_재시도_3번_뒤_HttpError(fake_net):
    state = fake_net(requests.ConnectionError("x"), 503, 503, 503)
    with pytest.raises(http_client.HttpError) as e:
        http_client.get("https://example.org/a?ServiceKey=SECRET123", label="사전규격 API")
    assert len(state["calls"]) == config.HTTP_RETRIES + 1 == 4
    assert state["waits"] == [1.0, 2.0, 4.0]
    assert "SECRET123" not in str(e.value)  # 오류 문구에 키가 든 쿼리를 남기지 않는다
    assert "https://example.org/a" in str(e.value)


def test_404는_재시도하지_않는다(fake_net):
    state = fake_net(404)
    with pytest.raises(http_client.HttpError, match="다시 시도하지 않음"):
        http_client.get("https://example.org/missing")
    assert len(state["calls"]) == 1
    assert state["waits"] == []


def test_응답_형식_오류도_재시도(fake_net):
    state = fake_net(FakeResponse(200, "<xml>키 미승인</xml>"), FakeResponse(200, '{"ok": 1}'))
    res = http_client.get("https://example.org/api", check=lambda r: r.json())
    assert res.json() == {"ok": 1}
    assert len(state["calls"]) == 2


def test_성공하면_호출_간격만큼_쉰다(fake_net):
    state = fake_net(200)
    http_client.get("https://example.org/a", interval=config.DOWNLOAD_SLEEP_SEC)
    assert state["waits"] == [config.DOWNLOAD_SLEEP_SEC]


def test_GMS도_같은_User_Agent와_재시도_설정(monkeypatch):
    from prespec_rag import providers
    monkeypatch.setattr(config, "GMS_KEY", "fake-key")
    monkeypatch.setattr(config, "GMS_BASE_URL", "http://127.0.0.1:9/v1")
    providers.get_chat.cache_clear()
    providers.get_embeddings.cache_clear()
    try:
        chat, emb = providers.get_chat(), providers.get_embeddings()
        assert chat.default_headers["User-Agent"] == UA and emb.default_headers["User-Agent"] == UA
        assert chat.max_retries == emb.max_retries == config.GMS_MAX_RETRIES
        assert chat.request_timeout == emb.request_timeout == config.GMS_TIMEOUT_SEC
    finally:
        providers.get_chat.cache_clear()
        providers.get_embeddings.cache_clear()
