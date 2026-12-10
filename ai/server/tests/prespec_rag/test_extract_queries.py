"""
검색어 추출 실패 처리 테스트 (doc_index.extract_queries)

LLM(get_chat)은 가짜 객체로 바꿔 GMS를 부르지 않는다. 가짜 LLM은 미리 정한 응답을 차례로 돌려주고,
예외 객체가 들어 있으면 그 예외를 낸다.
"""
import logging

import pytest

from prespec_rag import doc_index
from prespec_rag.providers import MissingKeyError

ITEM = {"bfSpecRgstNo": "R26BD00000000", "prdctClsfcNoNm": "테스트 정보시스템 유지관리"}
FIXED = "테스트 정보시스템 유지관리 규격서"


class FakeMsg:
    def __init__(self, text):
        self.text = text


class FakeLLM:
    """invoke할 때마다 replies에서 하나씩 꺼낸다. 호출 횟수는 calls"""

    def __init__(self, replies):
        self.replies = list(replies)
        self.calls = 0

    def __call__(self, prompt_value):  # QUERY_PROMPT | 함수 → RunnableLambda로 실행된다
        self.calls += 1
        reply = self.replies.pop(0)
        if isinstance(reply, BaseException):
            raise reply
        return FakeMsg(reply)


@pytest.fixture
def fake_llm(monkeypatch):
    def install(*replies):
        llm = FakeLLM(replies)
        monkeypatch.setattr(doc_index, "get_chat", lambda *a, **k: llm)
        return llm
    return install


def test_정상_JSON_배열(fake_llm):
    llm = fake_llm('["입찰 참가자격", "공동수급 허용 여부"]')
    assert doc_index.extract_queries(ITEM, "참가자격은?") == [FIXED, "입찰 참가자격", "공동수급 허용 여부"]
    assert llm.calls == 1


def test_코드블록으로_감싼_배열(fake_llm):
    llm = fake_llm('```json\n["기술능력 평가 배점", "가격평가 배점"]\n```')
    assert doc_index.extract_queries(ITEM, "배점은?") == [FIXED, "기술능력 평가 배점", "가격평가 배점"]
    assert llm.calls == 1  # 코드블록은 실패가 아니므로 재시도하지 않는다


@pytest.mark.parametrize("bad, reason", [
    ("검색어는 입찰 참가자격입니다.", "JSON 배열이 아님"),
    ("[]", "빈 배열"),
    ('[1, 2, {"q": "배점"}]', "문자열 배열이 아님"),
], ids=["JSON아님", "빈배열", "문자열배열아님"])
def test_잘못된_응답은_한번_재시도해_성공(fake_llm, caplog, bad, reason):
    llm = fake_llm(bad, '["제안서 평가기준"]')
    with caplog.at_level(logging.WARNING, logger="prespec_index"):
        queries = doc_index.extract_queries(ITEM, "배점은?")
    assert queries == [FIXED, "제안서 평가기준"]
    assert llm.calls == 2
    assert f"1/2회: {reason} → 다시 시도" in caplog.text


@pytest.mark.parametrize("bad, reason", [
    ("검색어를 찾지 못했습니다", "JSON 배열이 아님"),
    ("[]", "빈 배열"),
    ("[1, 2]", "문자열 배열이 아님"),
], ids=["JSON아님", "빈배열", "문자열배열아님"])
def test_두번_다_잘못되면_고정_검색어만(fake_llm, caplog, bad, reason):
    llm = fake_llm(bad, bad)
    with caplog.at_level(logging.WARNING, logger="prespec_index"):
        queries = doc_index.extract_queries(ITEM, "배점은?")
    assert queries == [FIXED]
    assert llm.calls == 2
    assert f"2/2회: {reason} → 고정 검색어만으로 진행" in caplog.text


def test_호출_실패는_재시도(fake_llm, caplog):
    llm = fake_llm(TimeoutError("GMS 응답 없음"), '["투입인력 요구사항"]')
    with caplog.at_level(logging.WARNING, logger="prespec_index"):
        queries = doc_index.extract_queries(ITEM, "인력은?")
    assert queries == [FIXED, "투입인력 요구사항"]
    assert llm.calls == 2
    assert "1/2회: 호출 실패(TimeoutError) → 다시 시도" in caplog.text


def test_호출이_두번_실패하면_고정_검색어만(fake_llm, caplog):
    llm = fake_llm(ConnectionError("끊김"), ConnectionError("끊김"))
    with caplog.at_level(logging.WARNING, logger="prespec_index"):
        queries = doc_index.extract_queries(ITEM, "인력은?")
    assert queries == [FIXED]
    assert llm.calls == 2
    assert "2/2회: 호출 실패(ConnectionError) → 고정 검색어만으로 진행" in caplog.text


def test_키_누락은_재시도하지_않고_올린다(monkeypatch):
    def no_key(*a, **k):
        raise MissingKeyError("키 없음")
    monkeypatch.setattr(doc_index, "get_chat", no_key)
    with pytest.raises(MissingKeyError):
        doc_index.extract_queries(ITEM, "배점은?")


def test_고정_검색어와_겹치는_검색어는_한번만(fake_llm):
    fake_llm('["테스트 정보시스템 유지관리  규격서", "평가 배점"]')
    assert doc_index.extract_queries(ITEM, "배점은?") == [FIXED, "평가 배점"]
