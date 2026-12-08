"""FR-BID-06.6 ① BidAdapter.qualify: 항목·근거 번호·프롬프트 (가짜 LLM·내려받기·임베딩과 고정 PDF)."""
import json

from app.rag import NO_CITATION_NOTICE
from tests.test_bid_adapter import (
    BID_NO,
    NOTICE_NAME,
    NOTICE_URL,
    FakeHttp,
    FakeReader,
    SimpleNamespace,
    evidence_numbers,
    make_adapter,
    make_pdf,
)
from app.db import Attachment

PAGES = ["Notice page one.", "Notice page two.", "Notice page three."]

PROFILE = {
    "scale": "SMALL",
    "directProduction": True,
    "region": "서울특별시",
    "licenses": ["정보통신공사업"],
    "industry": "소프트웨어개발업",
}
SERVER_JUDGEMENT = {
    "region": {"status": "MET", "detail": "서울특별시 소재 충족"},
    "license": {"status": "NOT_MET", "detail": "정보통신공사업 미보유"},
}


def page_no(prompt: str, page: int) -> int:
    return evidence_numbers(prompt)[f"공고서 {page}쪽 · {NOTICE_NAME}"]


class FakeQualLLM:
    """수집용 호출(selected·law_queries)은 비워 두고, 그 밖의 프롬프트는 reply_fn(prompt)의 JSON을 돌려준다."""

    def __init__(self, reply_fn):
        self.reply_fn = reply_fn
        self.prompts: list[str] = []

    def invoke(self, prompt):
        self.prompts.append(prompt)
        if '"law_queries"' in prompt:
            return SimpleNamespace(content='{"law_queries": []}')
        if '"selected"' in prompt:
            return SimpleNamespace(content='{"selected": []}')
        return SimpleNamespace(content=self.reply_fn(prompt))

    @property
    def qualification_prompts(self):
        return [p for p in self.prompts if '"selected"' not in p and '"law_queries"' not in p]


def item(name, status, citations):
    return {"name": name, "requirement": f"{name} 요건", "companyValue": "값", "status": status,
            "citations": citations}


def qualify(tmp_path, reply_fn):
    llm = FakeQualLLM(reply_fn)
    adapter, _, _, _ = make_adapter(
        tmp_path,
        reader=FakeReader([Attachment(NOTICE_NAME, NOTICE_URL)]),
        http=FakeHttp({NOTICE_URL: make_pdf(PAGES)}),
        llm=llm,
    )
    result = adapter.qualify(BID_NO, PROFILE, SERVER_JUDGEMENT)
    return result, llm


# 4
def test_공고서가_색인되어_있으면_항목_둘과_쪽수가_있는_근거_둘이_나온다(tmp_path):
    def reply(prompt):
        return json.dumps({"items": [item("기업 규모", "MET", [page_no(prompt, 3)]),
                                     item("직접생산", "NOT_MET", [page_no(prompt, 1)])]})

    result, _ = qualify(tmp_path, reply)

    assert [(i["name"], i["status"], i["citations"]) for i in result["items"]] == [
        ("기업 규모", "MET", [1]), ("직접생산", "NOT_MET", [2])]
    assert [(c["n"], c["title"], c["location"], c["url"]) for c in result["citations"]] == [
        (1, NOTICE_NAME, "3쪽", NOTICE_URL), (2, NOTICE_NAME, "1쪽", NOTICE_URL)]
    assert result["docNotice"] is None


# 5
def test_근거를_3쪽_1쪽_순서로_쓰면_번호를_1_2로_다시_매기고_안_쓴_근거는_뺀다(tmp_path):
    def reply(prompt):
        p3, p1 = page_no(prompt, 3), page_no(prompt, 1)
        return json.dumps({"items": [item("기업 규모", "MET", [p3]), item("직접생산", "MET", [p1, p3])]})

    result, _ = qualify(tmp_path, reply)

    assert [i["citations"] for i in result["items"]] == [[1], [2, 1]]
    assert [(c["n"], c["location"]) for c in result["citations"]] == [(1, "3쪽"), (2, "1쪽")]


# 6
def test_프롬프트에_프로필_값과_서버_판정_값과_다시_판정하지_않는다는_규칙이_들어_있다(tmp_path):
    def reply(prompt):
        return json.dumps({"items": [item("기업 규모", "MET", [page_no(prompt, 1)])]})

    _, llm = qualify(tmp_path, reply)

    prompt = llm.qualification_prompts[0]
    for expected in ("SMALL", "directProduction", "소프트웨어개발업", "서울특별시 소재 충족",
                     "정보통신공사업 미보유", "지역·면허는 다시 판정하지 않는다"):
        assert expected in prompt


# 7
def test_근거가_없거나_없는_번호인_항목은_남기되_UNKNOWN과_빈_근거로_바꾼다(tmp_path):
    def reply(prompt):
        return json.dumps({"items": [item("기업 규모", "MET", []), item("직접생산", "MET", [99])]})

    result, _ = qualify(tmp_path, reply)

    assert [(i["name"], i["status"], i["citations"]) for i in result["items"]] == [
        ("기업 규모", "UNKNOWN", []), ("직접생산", "UNKNOWN", [])]


# 8
def test_모든_항목에_근거가_없으면_근거는_비고_고정_안내문이_붙는다(tmp_path):
    def reply(prompt):
        return json.dumps({"items": [item("기업 규모", "MET", []), item("직접생산", "NOT_MET", [])]})

    result, _ = qualify(tmp_path, reply)

    assert result["citations"] == []
    assert result["notice"] == NO_CITATION_NOTICE


# ---------------------------------------------------------------- ② 오류·재사용·공고서 없음

import pytest  # noqa: E402

from app.rag import TargetNotFound  # noqa: E402
from tests.test_bid_adapter import HWP_NAME, HWP_URL  # noqa: E402

QUAL_RULE = "지역·면허는 다시 판정하지 않는다"
DOC_NOTICE_TEXT = "읽을 수 있는 공고서가 없어 자격 항목을 확인하지 못했어요. 원문을 확인해 주세요."


def sequence_reply(replies):
    """자격 프롬프트가 불릴 때마다 replies를 차례로 돌려준다. callable이면 prompt로 계산."""
    it = iter(replies)

    def reply(prompt):
        value = next(it)
        return value(prompt) if callable(value) else value

    return reply


def good_reply(prompt):
    return json.dumps({"items": [item("기업 규모", "MET", [page_no(prompt, 1)])]})


# 9
@pytest.mark.parametrize(
    "attachments",
    [[Attachment(HWP_NAME, HWP_URL)], []],
    ids=["hwp뿐", "첨부_없음"],
)
def test_공고서가_색인되지_않으면_빈_항목과_안내문을_주고_자격_프롬프트로_LLM을_부르지_않는다(tmp_path, attachments):
    llm = FakeQualLLM(good_reply)
    adapter, _, _, _ = make_adapter(
        tmp_path, reader=FakeReader(attachments), http=FakeHttp({HWP_URL: b"hwp"}), llm=llm)

    result = adapter.qualify(BID_NO, PROFILE, SERVER_JUDGEMENT)

    assert result["items"] == []
    assert result["citations"] == []
    assert result["notice"] == NO_CITATION_NOTICE
    assert result["docNotice"] == DOC_NOTICE_TEXT
    assert not any(QUAL_RULE in p for p in llm.prompts)


def test_공고서_내려받기가_계속_실패해도_빈_항목과_안내문을_주고_자격_프롬프트는_안_부른다(tmp_path):
    llm = FakeQualLLM(good_reply)
    adapter, _, _, _ = make_adapter(
        tmp_path, reader=FakeReader([Attachment(NOTICE_NAME, NOTICE_URL)]),
        http=FakeHttp({NOTICE_URL: ConnectionError("끊김")}), llm=llm)

    result = adapter.qualify(BID_NO, PROFILE, SERVER_JUDGEMENT)

    assert result["items"] == []
    assert result["docNotice"] == DOC_NOTICE_TEXT
    assert not any(QUAL_RULE in p for p in llm.prompts)


# 10
def test_LLM이_처음에_JSON이_아니면_한_번_다시_불러_정상_결과를_준다(tmp_path):
    result, llm = qualify(tmp_path, sequence_reply(["이건 JSON이 아님", good_reply]))

    assert [i["name"] for i in result["items"]] == ["기업 규모"]
    assert len(llm.qualification_prompts) == 2


# 11
@pytest.mark.parametrize(
    "bad",
    [
        json.dumps({"items": "문자열"}),
        json.dumps({"items": [item("기업 규모", "OK", [1])]}),
    ],
    ids=["items_문자열", "status_OK"],
)
def test_LLM이_처음에_모양이_틀리면_한_번_다시_불러_정상_결과를_준다(tmp_path, bad):
    result, llm = qualify(tmp_path, sequence_reply([bad, good_reply]))

    assert [(i["name"], i["status"]) for i in result["items"]] == [("기업 규모", "MET")]
    assert len(llm.qualification_prompts) == 2


# 12
@pytest.mark.parametrize(
    "bad",
    ["이건 JSON이 아님", json.dumps({"items": "문자열"})],
    ids=["JSON_깨짐", "모양_틀림"],
)
def test_LLM이_두_번_다_틀리면_예외를_올린다(tmp_path, bad):
    with pytest.raises(Exception) as err:
        qualify(tmp_path, sequence_reply([bad, bad]))

    assert not isinstance(err.value, TargetNotFound)


# 13
def test_근거_번호가_같은_번호_두_번과_불리언이면_같은_번호는_한_번만_남기고_불리언은_뺀다(tmp_path):
    def reply(prompt):
        n = page_no(prompt, 1)
        return json.dumps({"items": [item("기업 규모", "MET", [n, n, True])]})

    result, _ = qualify(tmp_path, reply)

    assert result["items"][0]["citations"] == [1]


# 14
def test_같은_공고로_두_번_불러도_공고서는_한_번만_내려받는다(tmp_path):
    http = FakeHttp({NOTICE_URL: make_pdf(PAGES)})
    adapter, _, _, _ = make_adapter(
        tmp_path, reader=FakeReader([Attachment(NOTICE_NAME, NOTICE_URL)]), http=http,
        llm=FakeQualLLM(good_reply))

    adapter.qualify(BID_NO, PROFILE, SERVER_JUDGEMENT)
    adapter.qualify(BID_NO, PROFILE, SERVER_JUDGEMENT)

    assert http.count(NOTICE_URL) == 1


# 15
def test_없는_공고면_TargetNotFound를_올리고_내려받기와_LLM은_부르지_않는다(tmp_path):
    llm = FakeQualLLM(good_reply)
    adapter, _, http, _ = make_adapter(tmp_path, reader=FakeReader(not_found=True), llm=llm)

    with pytest.raises(TargetNotFound):
        adapter.qualify(BID_NO, PROFILE, SERVER_JUDGEMENT)

    assert http.urls == []
    assert llm.prompts == []


# 17
def test_qualify_뒤_데이터_폴더에_수집_기록_말고_자격_결과_JSON_파일이_새로_생기지_않는다(tmp_path):
    data_dir = tmp_path / "bid"
    llm = FakeQualLLM(good_reply)
    adapter, _, _, _ = make_adapter(
        tmp_path, reader=FakeReader([Attachment(NOTICE_NAME, NOTICE_URL)]),
        http=FakeHttp({NOTICE_URL: make_pdf(PAGES)}), llm=llm, data_dir=data_dir)

    adapter.qualify(BID_NO, PROFILE, SERVER_JUDGEMENT)

    json_files = [p.name for p in data_dir.rglob("*.json")]
    assert all(name == "collect_log.json" for name in json_files)
