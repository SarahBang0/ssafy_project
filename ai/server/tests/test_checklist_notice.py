from app.prespec_adapter import PrespecAdapter
from app.rag import NO_CITATION_NOTICE

from tests.test_checklist_adapter import KwAsk
from tests.test_prespec_adapter import FakeReader

NO_CITATION = {
    "answer": "## 제출 서류\n- [ ] 사업자등록증",
    "citations": [],
    "notice": "답변에 인용된 근거가 없습니다. 사전규격 원문을 직접 확인해 주세요.",
    "doc_notice": "",
}

WITH_CITATION = {
    "answer": "## 제출 서류\n- [ ] 사업자등록증 [근거 1]",
    "citations": [{"n": 1, "title": "규격서.pdf", "loc": "3쪽", "url": "https://x/1"}],
    "notice": "",
    "doc_notice": "",
}


def test_근거가_없으면_notice는_채팅과_같은_고정_문구다():
    result = PrespecAdapter(FakeReader(), KwAsk(NO_CITATION)).checklist("R26BD1")
    assert result["notice"] == NO_CITATION_NOTICE


def test_근거가_있으면_notice는_None이다():
    result = PrespecAdapter(FakeReader(), KwAsk(WITH_CITATION)).checklist("R26BD1")
    assert result["notice"] is None
