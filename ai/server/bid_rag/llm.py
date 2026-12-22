"""LLM 호출 공통: 프롬프트 파일 읽기, JSON 응답 파싱 (설계 2.4).

프롬프트 원문은 prompts/*.txt에만 둔다. 자리표시자는 {{이름}} 형식이라
프롬프트 안의 JSON 예시 중괄호는 그대로 둘 수 있다.
JSON 출력은 파싱 실패 시 1회 재시도, 그래도 실패하면 None.
"""
import json
import logging
import re
from pathlib import Path

log = logging.getLogger(__name__)
PROMPT_DIR = Path(__file__).resolve().parent / "prompts"


def load_prompt(name):
    return (PROMPT_DIR / name).read_text(encoding="utf-8")


def render(template, **values):
    out = template
    for key, value in values.items():
        out = out.replace("{{" + key + "}}", str(value))
    left = re.findall(r"\{\{(\w+)\}\}", out)
    if left:
        raise KeyError(f"프롬프트 자리표시자 값이 없습니다: {left}")
    return out


def make_llm(model, api_key, base_url=None, temperature=0, timeout=12, retries=2):
    """timeout·retries: GMS가 가끔 한 요청을 약 25초 붙잡는다 (2026-10-22 실측: 10문항 중 3번, 나머지는 1~3초).
    오래 기다리지 않고 끊은 뒤 다시 보내면 1~2초에 끝난다 (NF2001)."""
    from langchain_openai import ChatOpenAI
    # gpt-5 · gpt-6 계열(gpt-5-mini, gpt-6-luna 등)은 temperature를 기본값 외에 받지 않는다 (gpt-5는 GMS 400, 2026-10-22 확인)
    extra = {} if model.startswith(("gpt-5", "gpt-6")) else {"temperature": temperature}
    return ChatOpenAI(model=model, api_key=api_key, base_url=base_url, max_retries=retries, timeout=timeout, **extra)


def parse_json(text):
    """응답에서 JSON 객체를 꺼낸다. ```json 울타리나 앞뒤 설명이 붙어도 된다. 실패하면 None."""
    if not text:
        return None
    text = re.sub(r"^```(?:json)?\s*|\s*```$", "", text.strip())
    start, end = text.find("{"), text.rfind("}")
    if start == -1 or end <= start:
        return None
    try:
        value = json.loads(text[start:end + 1])
    except json.JSONDecodeError:
        return None
    return value if isinstance(value, dict) else None


def call_json(llm, prompt, name="llm"):
    """프롬프트 → dict. 파싱 실패 시 1회 재시도, 그래도 실패하면 None (호출 오류도 None)."""
    for attempt in (1, 2):
        try:
            content = llm.invoke(prompt).content
        except Exception:
            log.exception("%s 호출 실패 (%d/2)", name, attempt)
            continue
        value = parse_json(content)
        if value is not None:
            return value
        log.warning("%s JSON 파싱 실패 (%d/2)", name, attempt)
    return None
