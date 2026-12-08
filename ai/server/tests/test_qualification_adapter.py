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
