"""FR-AI-06.1 BidAdapter.change_note: 해설 검증·다시 묻기·공고서 조각 (가짜 LLM·내려받기와 고정 PDF).

가정한 계약: 해설 LLM은 {"text": "..."} JSON을 돌려준다.
"""
import json
from pathlib import Path
from types import SimpleNamespace

import pytest

from app.bid_adapter import DocUnavailable
from app.db import Attachment, BidTarget
from app.rag import TargetNotFound
from bid_rag.doc_rules import make_doc_id
from tests.test_bid_adapter import (
    BID_NO,
    HWP_NAME,
    HWP_URL,
    NOTICE_URL,
    RFP_URL,
    FakeHttp,
    make_adapter,
    make_pdf,
    make_raw,
)

FACT = "입찰 마감: 2026-10-20 10:00 → 2026-10-25 09:00 (5일 늦어짐)"
GOOD = "마감이 5일 늦어졌습니다."
CHANGE_NAME = "정정공고문.pdf"
RFP_NAME = "과업지시서.pdf"
PROMPT_PATH = Path(__file__).resolve().parents[1] / "bid_rag" / "prompts" / "p_change_note.txt"


def reply_of(text):
    return json.dumps({"text": text}, ensure_ascii=False)


class OrdReader:
    """차수까지 읽는 가짜 reader. 부른 (공고번호, 차수)를 기록한다."""

    def __init__(self, attachments=None, not_found=False):
        self.attachments = [] if attachments is None else attachments
        self.not_found = not_found
        self.calls: list[tuple[str, str]] = []

    def read_bid_ord(self, no, ord_):
        self.calls.append((no, ord_))
        if self.not_found:
            raise TargetNotFound(no)
        return BidTarget(no, "테스트 공고", make_raw(self.attachments), list(self.attachments))


class FakeChangeLLM:
    """프롬프트를 기록하고 replies를 차례로 돌려준다 (값이 예외면 던진다)."""

    def __init__(self, replies):
        self.replies = list(replies)
        self.prompts: list[str] = []

    def invoke(self, prompt):
        self.prompts.append(prompt)
        value = self.replies.pop(0)
        if isinstance(value, Exception):
            raise value
        return SimpleNamespace(content=value)


def make(tmp_path, replies, attachments=None, files=None):
    llm = FakeChangeLLM(replies)
    reader = OrdReader(attachments)
    http = FakeHttp({} if files is None else files)
    adapter, _, _, _ = make_adapter(tmp_path, reader=reader, http=http, llm=llm)
    return adapter, llm, reader, http


NOTICE_ATTACH = [Attachment(CHANGE_NAME, NOTICE_URL)]
NOTICE_FILES = {NOTICE_URL: make_pdf(["Notice page one.", "Deadline moved by 30 days."])}


# 1
def test_맞는_답이면_앞뒤_공백을_자른_text를_돌려주고_프롬프트에_사실이_들어간다(tmp_path):
    adapter, llm, _, _ = make(tmp_path, [reply_of(f"  {GOOD}  ")])

    result = adapter.change_note(BID_NO, "001", [FACT], [])

    assert result == {"text": GOOD}
    assert len(llm.prompts) == 1
    assert FACT in llm.prompts[0]


# 2
@pytest.mark.parametrize(
    "bad",
    [
        "이건 JSON이 아님",
        json.dumps({"text": 123}),
        reply_of("   "),
        reply_of("마감이\n5일 늦어졌습니다."),
        reply_of("가" * 301),
    ],
    ids=["JSON_아님", "text_숫자", "공백만", "줄바꿈", "301자"],
)
def test_첫_답이_틀리면_한_번_다시_물어_둘째_답으로_성공하고_둘째_프롬프트에_아라비아_숫자_지시가_더_든다(tmp_path, bad):
    adapter, llm, _, _ = make(tmp_path, [bad, reply_of(GOOD)])

    result = adapter.change_note(BID_NO, "001", [FACT], [])

    assert result == {"text": GOOD}
    assert len(llm.prompts) == 2
    assert "숫자는 아라비아 숫자로" in llm.prompts[1]
    # 기본 프롬프트 규칙에도 같은 말이 있어, 다시 물을 때 한 줄이 더 붙었는지를 센다 (#1169 리뷰 참고 1)
    assert llm.prompts[1].count("숫자는 아라비아 숫자로") == llm.prompts[0].count("숫자는 아라비아 숫자로") + 1


# 3
def test_해설이_정확히_300자면_통과한다(tmp_path):
    text = "5일" + "가" * 298
    adapter, llm, _, _ = make(tmp_path, [reply_of(text)])

    result = adapter.change_note(BID_NO, "001", [FACT], [])

    assert len(result["text"]) == 300
    assert len(llm.prompts) == 1


# 4
@pytest.mark.parametrize(
    "facts,text",
    [
        ([FACT], "10월 25일 9시로 5일 늦어졌습니다"),
        ([FACT], "일정이 한 번 더 바뀌었습니다"),
        (["추정가격: 100,000,000원"], "100,000,000원입니다"),
    ],
    ids=["날짜_표기_바꿈", "일정_한번_글자", "쉼표_금액"],
)
def test_사실의_숫자만_쓴_답과_한글_수가_아닌_낱말은_첫_답에_통과한다(tmp_path, facts, text):
    adapter, llm, _, _ = make(tmp_path, [reply_of(text)])

    result = adapter.change_note(BID_NO, "001", facts, [])

    assert result == {"text": text}
    assert len(llm.prompts) == 1


# 5
@pytest.mark.parametrize(
    "bad",
    ["금액이 1억 원 늘었습니다", "마감이 6일 늦어졌습니다", "금액이 이천만 원 늘었습니다", "마감이 닷새 늦어졌습니다"],
    ids=["사실에_없는_1억", "사실에_없는_6일", "한글_이천만", "한글_닷새"],
)
def test_사실에_없는_숫자나_한글_수가_든_첫_답은_한_번_다시_물어_성공한다(tmp_path, bad):
    adapter, llm, _, _ = make(tmp_path, [reply_of(bad), reply_of(GOOD)])

    result = adapter.change_note(BID_NO, "001", [FACT], [])

    assert result == {"text": GOOD}
    assert len(llm.prompts) == 2


# 6
def test_두_번_다_틀리면_ValueError를_올린다(tmp_path):
    adapter, llm, _, _ = make(tmp_path, [reply_of("마감이 6일 늦어졌습니다"), reply_of("마감이 닷새 늦어졌습니다")])

    with pytest.raises(ValueError):
        adapter.change_note(BID_NO, "001", [FACT], [])

    assert len(llm.prompts) == 2


# 7
def test_사실에_없는_숫자도_읽은_공고서_조각에_있으면_통과한다(tmp_path):
    adapter, llm, _, _ = make(tmp_path, [reply_of("마감이 30일 늦어졌습니다")], NOTICE_ATTACH, NOTICE_FILES)

    result = adapter.change_note(BID_NO, "001", [FACT], [CHANGE_NAME])

    assert result == {"text": "마감이 30일 늦어졌습니다"}
    assert len(llm.prompts) == 1


# 8
def test_더해진_공고서를_그_차수에서_찾아_내려받아_조각을_프롬프트에_넣는다(tmp_path):
    adapter, llm, reader, http = make(tmp_path, [reply_of(GOOD)], NOTICE_ATTACH, NOTICE_FILES)

    adapter.change_note(BID_NO, "001", [FACT], [f" {CHANGE_NAME} "])

    assert reader.calls == [(BID_NO, "001")]
    assert http.urls == [NOTICE_URL]
    assert "Deadline moved by 30 days" in llm.prompts[0]


def test_더해진_공고서를_읽어도_AI_01_색인과_수집_기록에는_넣지_않는다(tmp_path):
    adapter, _, _, _ = make(tmp_path, [reply_of(GOOD)], NOTICE_ATTACH, NOTICE_FILES)

    adapter.change_note(BID_NO, "001", [FACT], [CHANGE_NAME])

    data_dir = tmp_path / "bid"
    import sqlite3

    for f in data_dir.rglob("chroma.sqlite3"):
        conn = sqlite3.connect(f"file:{f.as_posix()}?mode=ro", uri=True)
        try:
            assert conn.execute("SELECT COUNT(*) FROM embeddings").fetchone()[0] == 0
        finally:
            conn.close()
    log_file = data_dir / "collect_log.json"
    assert not log_file.exists() or make_doc_id(NOTICE_URL) not in log_file.read_text(encoding="utf-8")


# 9
def test_정정_변경_단어가_든_쪽을_앞에_두고_조각_합계는_4000자를_넘지_않는다(tmp_path, monkeypatch):
    page1, page2 = "안내첫쪽마커 일반 안내", "정정사유마커 변경 내용"
    pages = [(1, page1), (2, page2), (3, "뷁" * 5000)]
    monkeypatch.setattr("bid_rag.doc_fetcher.DocFetcher.extract_pages", lambda self, path: pages)
    adapter, llm, _, _ = make(tmp_path, [reply_of(GOOD)], NOTICE_ATTACH,
                              {NOTICE_URL: make_pdf(["placeholder"])})

    adapter.change_note(BID_NO, "001", [FACT], [CHANGE_NAME])

    prompt = llm.prompts[0]
    assert 0 <= prompt.index("정정사유마커") < prompt.index("안내첫쪽마커")
    assert 3900 <= prompt.count("뷁") <= 4000 - len(page1) - len(page2)


# 10
@pytest.mark.parametrize(
    "attachments,added",
    [
        (NOTICE_ATTACH, []),
        (NOTICE_ATTACH, ["없는파일.pdf"]),
        ([Attachment(HWP_NAME, HWP_URL)], [HWP_NAME]),
        ([Attachment(RFP_NAME, RFP_URL)], [RFP_NAME]),
    ],
    ids=["빈_목록", "없는_이름", "HWP만", "공고서_아닌_PDF"],
)
def test_더해진_공고서_PDF가_없으면_내려받지_않고_사실만으로_성공한다(tmp_path, attachments, added):
    files = {**NOTICE_FILES, HWP_URL: b"hwp", RFP_URL: make_pdf(["Rfp page."])}
    adapter, llm, _, http = make(tmp_path, [reply_of(GOOD)], attachments, files)

    result = adapter.change_note(BID_NO, "001", [FACT], added)

    assert result == {"text": GOOD}
    assert http.urls == []
    assert "Notice page" not in llm.prompts[0]
    assert "Rfp page" not in llm.prompts[0]


# 11
@pytest.mark.parametrize(
    "files",
    [{NOTICE_URL: ConnectionError("끊김")}, {NOTICE_URL: make_pdf([""])}],
    ids=["내려받기_실패", "글자_없는_PDF"],
)
def test_찾은_공고서를_내려받거나_읽지_못하면_DocUnavailable이고_LLM은_안_부른다(tmp_path, files):
    adapter, llm, _, _ = make(tmp_path, [reply_of(GOOD)], NOTICE_ATTACH, files)

    with pytest.raises(DocUnavailable):
        adapter.change_note(BID_NO, "001", [FACT], [CHANGE_NAME])

    assert llm.prompts == []


# 12
def test_그_차수가_DB에_없으면_TargetNotFound를_올리고_LLM은_안_부른다(tmp_path):
    llm = FakeChangeLLM([reply_of(GOOD)])
    adapter, _, http, _ = make_adapter(tmp_path, reader=OrdReader(not_found=True), http=FakeHttp({}), llm=llm)

    with pytest.raises(TargetNotFound):
        adapter.change_note(BID_NO, "001", [FACT], [])

    assert http.urls == []
    assert llm.prompts == []


# 19
def test_프롬프트_파일에_문체와_사실_고정_규칙이_적혀_있다():
    text = PROMPT_PATH.read_text(encoding="utf-8")

    for word in ("하십시오체", "지어내지", "아라비아 숫자", "짧게"):
        assert word in text
