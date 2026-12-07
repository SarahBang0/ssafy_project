import pytest

from app.checklist import to_checklist
from app.prespec_adapter import PrespecAdapter
from app.rag import TargetNotFound
from prespec_rag import briefing

from tests.test_prespec_adapter import RAW, FakeReader

ASK_RESULT = {
    "answer": "## 제출 서류\n- [ ] 사업자등록증 [근거 1]",
    "citations": [
        {"n": 1, "title": "규격서.pdf", "loc": "3쪽", "url": "https://x/1", "source_type": "규격서"}
    ],
    "notice": "",
    "doc_notice": "읽을 수 있는 규격서가 없어요",
}


class KwAsk:
    def __init__(self, result=None):
        self.calls = []
        self.result = ASK_RESULT if result is None else result

    def __call__(self, no, question, **kwargs):
        self.calls.append((no, question, kwargs))
        return self.result


def test_checklist는_고정_질문과_검색어로_원본_ask를_부르고_02_1_모양으로_바꾼다(monkeypatch, tmp_path):
    def forbidden(*a, **k):
        raise AssertionError("briefing.make를 부르면 안 된다")

    monkeypatch.setattr(briefing, "make", forbidden)
    cache = tmp_path / "briefing_cache.json"
    monkeypatch.setattr(briefing, "CACHE_PATH", cache)
    ask = KwAsk()
    result = PrespecAdapter(FakeReader(), ask).checklist("R26BD1")
    task = briefing.TASKS["checklist"]
    assert ask.calls == [
        ("R26BD1", task["question"], {"task": "checklist", "search_queries": task["search_queries"]})
    ]
    assert len(task["search_queries"]) == 4
    assert result == to_checklist(ASK_RESULT)
    assert result["docNotice"] == "읽을 수 있는 규격서가 없어요"
    assert not cache.exists()


def test_checklist는_없는_번호면_TargetNotFound이고_ask는_안_부른다():
    ask = KwAsk()
    with pytest.raises(TargetNotFound):
        PrespecAdapter(FakeReader(not_found=True), ask).checklist("R26BD1")
    assert ask.calls == []
