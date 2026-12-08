"""FR-AI-02.1 BidAdapter.summarize: 3줄 검증·다시 묻기·공고서 유무 (가짜 LLM·내려받기·임베딩과 고정 PDF).

가정한 계약: 요약 LLM은 {"lines": [자격, 금액·평가방식, 일정]} JSON을 돌려준다.
"""
import json

import pytest

from app.bid_adapter import DocUnavailable
from app.db import Attachment
from app.rag import TargetNotFound
from tests.test_bid_adapter import (
    BID_NO,
    HWP_NAME,
    HWP_URL,
    NOTICE_NAME,
    NOTICE_URL,
    RFP_NAME,
    RFP_URL,
    FakeHttp,
    FakeReader,
    SimpleNamespace,
    make_adapter,
    make_pdf,
)

PAGES = ["Notice page one.", "Notice page two.", "Notice page three."]
SECOND_NAME = "입찰공고문.pdf"
SECOND_URL = "https://example.test/files/second.pdf"

FIELDS = {
    "qualification": "지역 제한: 서울특별시 / 면허 제한: [정보통신공사업]",
    "amount": "추정가격 120,000,000원",
    "amountText": "120,000,000원",
    "evaluation": "적격심사제",
    "schedule": "공고 2026-12-01 10:00 / 마감 2026-12-10 18:00 / 개찰 2026-12-11 11:00",
    "closeText": "2026-12-10 18:00",
}
GOOD_LINES = [
    "서울특별시 업체만 참여하고 정보통신공사업 면허가 필요해요.",
    "추정가격은 120,000,000원이고 적격심사제로 뽑아요.",
    "2026-12-10 18:00까지 접수해요.",
]


def reply_of(lines):
    return json.dumps({"lines": lines}, ensure_ascii=False)


class FakeSummaryLLM:
    """수집용 호출(selected·law_queries)은 비워 두고, 그 밖의 프롬프트(요약)만 replies를 차례로 돌려준다."""

    def __init__(self, replies):
        self.replies = list(replies)
        self.prompts: list[str] = []

    def invoke(self, prompt):
        self.prompts.append(prompt)
        if '"law_queries"' in prompt:
            return SimpleNamespace(content='{"law_queries": []}')
        if '"selected"' in prompt:
            return SimpleNamespace(content='{"selected": []}')
        return SimpleNamespace(content=self.replies.pop(0))

    @property
    def summary_prompts(self):
        return [p for p in self.prompts if '"selected"' not in p and '"law_queries"' not in p]


def notice_adapter(tmp_path, replies, fields_http=None):
    llm = FakeSummaryLLM(replies)
    http = fields_http or FakeHttp({NOTICE_URL: make_pdf(PAGES)})
    adapter, _, http, _ = make_adapter(
        tmp_path, reader=FakeReader([Attachment(NOTICE_NAME, NOTICE_URL)]), http=http, llm=llm)
    return adapter, llm, http


# 1
def test_공고서가_있고_답이_맞으면_앞뒤_공백을_자른_세_줄과_공고서_조각이_든_프롬프트를_쓴다(tmp_path):
    padded = [f"  {line}\n" for line in GOOD_LINES]
    adapter, llm, _ = notice_adapter(tmp_path, [reply_of(padded)])

    result = adapter.summarize(BID_NO, "000", FIELDS)

    assert result == {"lines": GOOD_LINES}
    assert len(llm.summary_prompts) == 1
    prompt = llm.summary_prompts[0]
    assert "Notice page" in prompt
    assert FIELDS["qualification"] in prompt
    assert FIELDS["amountText"] in prompt
    assert FIELDS["closeText"] in prompt


# 2
@pytest.mark.parametrize(
    "bad",
    [
        "이건 JSON이 아님",
        reply_of(GOOD_LINES[:2]),
        reply_of([GOOD_LINES[0], 5, GOOD_LINES[2]]),
        reply_of([GOOD_LINES[0], "   ", GOOD_LINES[2]]),
        reply_of([GOOD_LINES[0], "가" * 151, GOOD_LINES[2]]),
        reply_of([GOOD_LINES[0], "추정가격은 1억 2천만 원이고 적격심사제예요.", GOOD_LINES[2]]),
        reply_of([GOOD_LINES[0], GOOD_LINES[1], "12월 10일 오후 6시까지 접수해요."]),
    ],
    ids=["JSON_아님", "두_줄", "숫자_섞임", "공백만_줄", "151자_줄", "금액_단위_바꿈", "마감일_글자_없음"],
)
def test_첫_답이_틀리면_한_번_다시_물어_둘째_답으로_성공한다(tmp_path, bad):
    adapter, llm, _ = notice_adapter(tmp_path, [bad, reply_of(GOOD_LINES)])

    result = adapter.summarize(BID_NO, "000", FIELDS)

    assert result == {"lines": GOOD_LINES}
    assert len(llm.summary_prompts) == 2


# 3
def test_줄이_앞뒤_공백을_자른_뒤_정확히_150자면_통과한다(tmp_path):
    long_line = "가" * 150
    adapter, llm, _ = notice_adapter(tmp_path, [reply_of([GOOD_LINES[0], f" {long_line} ", GOOD_LINES[2]])],
                                     )
    fields = {**FIELDS, "amountText": None}

    result = adapter.summarize(BID_NO, "000", fields)

    assert len(result["lines"][1]) == 150
    assert result["lines"][1] == long_line
    assert len(llm.summary_prompts) == 1


# 3 (#1028 리뷰 참고 1: 금액 글자 대조가 없어도 151자 줄은 길이 상한에서 걸러진다)
def test_amountText가_없어도_151자_줄은_거절하고_한_번_다시_묻는다(tmp_path):
    adapter, llm, _ = notice_adapter(
        tmp_path, [reply_of([GOOD_LINES[0], "가" * 151, GOOD_LINES[2]]), reply_of(GOOD_LINES)])
    fields = {**FIELDS, "amountText": None}

    result = adapter.summarize(BID_NO, "000", fields)

    assert result == {"lines": GOOD_LINES}
    assert len(llm.summary_prompts) == 2


def test_amountText와_closeText가_없으면_글자_대조_없이_첫_답을_그대로_쓴다(tmp_path):
    lines = ["자격 줄", "금액 줄", "일정 줄"]
    adapter, llm, _ = notice_adapter(tmp_path, [reply_of(lines)])
    fields = {**FIELDS, "amountText": None, "closeText": None}

    result = adapter.summarize(BID_NO, "000", fields)

    assert result == {"lines": lines}
    assert len(llm.summary_prompts) == 1


# 4
def test_두_번_다_틀리면_예외를_올린다(tmp_path):
    adapter, llm, _ = notice_adapter(tmp_path, ["이건 JSON이 아님", reply_of(GOOD_LINES[:2])])

    with pytest.raises(Exception) as err:
        adapter.summarize(BID_NO, "000", FIELDS)

    assert not isinstance(err.value, (TargetNotFound, DocUnavailable))
    assert len(llm.summary_prompts) == 2


# 5
@pytest.mark.parametrize(
    "attachments,files",
    [
        ([], {}),
        ([Attachment(HWP_NAME, HWP_URL)], {HWP_URL: b"hwp"}),
        ([Attachment(RFP_NAME, RFP_URL)], {RFP_URL: make_pdf(PAGES)}),
    ],
    ids=["첨부_없음", "HWP만", "공고서_아닌_PDF만"],
)
def test_공고서_PDF가_없으면_내려받지_않고_fields_자격_글자로_성공한다(tmp_path, attachments, files):
    llm = FakeSummaryLLM([reply_of(GOOD_LINES)])
    http = FakeHttp(files)
    adapter, _, _, _ = make_adapter(tmp_path, reader=FakeReader(attachments), http=http, llm=llm)

    result = adapter.summarize(BID_NO, "000", FIELDS)

    assert result == {"lines": GOOD_LINES}
    assert http.urls == []
    assert len(llm.summary_prompts) == 1
    assert FIELDS["qualification"] in llm.summary_prompts[0]


# 6
def test_공고서_PDF_둘_중_하나가_내려받기_실패하면_DocUnavailable이고_요약_LLM은_안_부른다(tmp_path):
    llm = FakeSummaryLLM([reply_of(GOOD_LINES)])
    http = FakeHttp({NOTICE_URL: make_pdf(PAGES), SECOND_URL: ConnectionError("끊김")})
    reader = FakeReader([Attachment(NOTICE_NAME, NOTICE_URL), Attachment(SECOND_NAME, SECOND_URL)])
    adapter, _, _, _ = make_adapter(tmp_path, reader=reader, http=http, llm=llm)

    with pytest.raises(DocUnavailable):
        adapter.summarize(BID_NO, "000", FIELDS)

    assert llm.summary_prompts == []


# 7
def test_없는_공고면_TargetNotFound를_올리고_내려받기와_LLM은_부르지_않는다(tmp_path):
    llm = FakeSummaryLLM([reply_of(GOOD_LINES)])
    adapter, _, http, _ = make_adapter(tmp_path, reader=FakeReader(not_found=True), llm=llm)

    with pytest.raises(TargetNotFound):
        adapter.summarize(BID_NO, "000", FIELDS)

    assert http.urls == []
    assert llm.prompts == []


# 8
def test_같은_공고를_두_번_요약해도_공고서는_한_번만_내려받는다(tmp_path):
    adapter, _, http = notice_adapter(tmp_path, [reply_of(GOOD_LINES), reply_of(GOOD_LINES)])

    adapter.summarize(BID_NO, "000", FIELDS)
    adapter.summarize(BID_NO, "000", FIELDS)

    assert http.count(NOTICE_URL) == 1
