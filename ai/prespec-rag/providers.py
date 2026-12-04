"""
LLM·임베딩 객체를 한 곳에서 만든다. 모델을 바꿀 때는 .env만 고치면 된다.
"""
from functools import lru_cache

from langchain_openai import ChatOpenAI, OpenAIEmbeddings
from openai import BadRequestError

import config


class MissingKeyError(RuntimeError):
    """F2012 키 누락 예외: 화면에서 '키 누락' 안내를 띄우기 위한 예외"""


def _check_keys():
    """NF2003, F2012 키 확인: 키는 .env에서만 읽고(config), 없으면 화면 안내용 예외를 낸다"""
    if not config.GMS_KEY or not config.GMS_BASE_URL:
        raise MissingKeyError(".env에 GMS_KEY와 GMS_BASE_URL을 설정해 주세요.")


@lru_cache
def get_chat(temperature: float | None = None, seed: int | None = None) -> ChatOpenAI:
    """NF2003, NF2006 채팅 모델: temperature·seed를 주지 않으면 모델 기본값을 쓴다 (값마다 객체를 따로 캐시)"""
    _check_keys()
    extra = {}
    if temperature is not None:
        extra["temperature"] = temperature
    if seed is not None:
        extra["seed"] = seed
    return ChatOpenAI(
        model=config.CHAT_MODEL,
        api_key=config.GMS_KEY,
        base_url=config.GMS_BASE_URL,
        use_responses_api=config.USE_RESPONSES_API,
        # 재시도·타임아웃·User-Agent는 config에서 (NF2006). 재시도 간격은 OpenAI SDK가 0.5초부터 늘려 간다
        max_retries=config.GMS_MAX_RETRIES,
        timeout=config.GMS_TIMEOUT_SEC,
        default_headers={"User-Agent": config.HTTP_USER_AGENT},
        **extra,
    )


_TEMPERATURE_UNSUPPORTED = False  # 모델이 temperature 값을 거부한 적이 있는지 (실행 중 기억)


def invoke_stable(prompt, inputs: dict, on_fallback=None):
    """
    결과가 실행마다 달라지지 않게 temperature(config.STABLE_TEMPERATURE)와 seed(config.STABLE_SEED)를 넣어 호출한다.
    모델이 그 temperature를 지원하지 않으면(400) 기본 temperature + seed로 다시 호출하고, 이후에는 바로 그렇게 부른다.
    """
    global _TEMPERATURE_UNSUPPORTED
    if not _TEMPERATURE_UNSUPPORTED and config.STABLE_TEMPERATURE is not None:
        try:
            return (prompt | get_chat(config.STABLE_TEMPERATURE, config.STABLE_SEED)).invoke(inputs)
        except BadRequestError as e:
            if "temperature" not in str(e):
                raise
            _TEMPERATURE_UNSUPPORTED = True
            if on_fallback:
                on_fallback(f"모델 {config.CHAT_MODEL}이(가) temperature {config.STABLE_TEMPERATURE}을(를) 지원하지 않아 "
                            f"기본 temperature + seed {config.STABLE_SEED}로 호출합니다.")
    return (prompt | get_chat(None, config.STABLE_SEED)).invoke(inputs)


@lru_cache
def get_embeddings() -> OpenAIEmbeddings:
    """NF2003, NF2006 임베딩 모델: GMS 임베딩 객체. 키는 .env, 타임아웃·재시도·User-Agent는 config"""
    _check_keys()
    return OpenAIEmbeddings(
        model=config.EMBED_MODEL,
        api_key=config.GMS_KEY,
        base_url=config.GMS_BASE_URL,
        # 프록시(GMS)를 거치므로 토큰 배열 대신 문자열을 그대로 보낸다
        check_embedding_ctx_length=False,
        max_retries=config.GMS_MAX_RETRIES,
        timeout=config.GMS_TIMEOUT_SEC,
        default_headers={"User-Agent": config.HTTP_USER_AGENT},
    )
