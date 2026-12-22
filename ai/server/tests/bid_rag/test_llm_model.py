"""공고 흐름 채팅 모델: 두 흐름 모두 gpt-6-luna, temperature를 받지 않는 모델에는 보내지 않는다."""
import pytest

from bid_rag import config
from bid_rag.llm import make_llm


def _payload(model):
    llm = make_llm(model, "test-key", "https://example.invalid/v1", config.LLM_TEMPERATURE)
    return llm._get_request_payload([("human", "안녕")])


def test_공고_흐름의_채팅_모델은_gpt_6_luna다():
    assert config.CHAT_MODEL == "gpt-6-luna"


@pytest.mark.parametrize("model", ["gpt-6-luna", "gpt-5-mini"])
def test_temperature를_받지_않는_모델에는_temperature를_보내지_않는다(model):
    assert "temperature" not in _payload(model)


def test_다른_모델에는_설정한_temperature를_보낸다():
    assert _payload("gpt-4.1-mini")["temperature"] == 0
