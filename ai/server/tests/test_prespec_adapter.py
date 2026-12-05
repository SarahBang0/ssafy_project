import importlib
from pathlib import Path

import pytest

import prespec_rag
from app.db import PreSpecTarget
from app.main import create_app
from app.prespec_adapter import PrespecAdapter
from app.rag import Citation, RagResult, TargetNotFound
from prespec_rag import prespec_data, retriever, vector_store

from tests.test_ask import FAKE_ENV

RAW = {"bfSpecRgstNo": "R26BD1", "prdctClsfcNoNm": "테스트 사업", "orderInsttNm": "조달청"}

RESULT = {
    "answer": "답 [근거 1]",
    "citations": [
        {
            "n": 1,
            "title": "규격서.pdf",
            "loc": "3쪽",
            "url": "https://x/1",
            "source_type": "규격서",
            "chunk_id": "c",
            "text": "…",
            "score": 0.1,
            "source_n": 4,
        }
    ],
    "notice": "",
    "doc_notice": "",
}


class FakeReader:
    def __init__(self, raw=RAW, not_found=False):
        self.raw = raw
        self.not_found = not_found

    def read_pre_spec(self, no):
        if self.not_found:
            raise TargetNotFound(no)
        return PreSpecTarget(no, "제목", self.raw, [])


class FakeAsk:
    def __init__(self, result=None, on_call=None):
        self.calls = []
        self.result = RESULT if result is None else result
        self.on_call = on_call

    def __call__(self, no, question):
        self.calls.append((no, question))
        if self.on_call:
            self.on_call(no)
        return self.result


def test_원본_결과가_RagResult로_바뀌고_ask는_번호와_질문으로_한_번_불린다():
    ask = FakeAsk()
    result = PrespecAdapter(FakeReader(), ask)("R26BD1", "질문")
    assert result == RagResult(
        answer="답 [근거 1]",
        citations=[Citation("규격서.pdf", "3쪽", "https://x/1")],
        doc_notice=None,
    )
    assert ask.calls == [("R26BD1", "질문")]


def test_규격서_안내는_그대로_loc가_없으면_빈_위치_빈_url은_None():
    notice = "읽을 수 있는 규격서가 없어 사업 정보만 보고 답했어요."
    result_dict = {
        "answer": "답",
        "citations": [{"n": 1, "title": "사전규격 정보", "url": ""}],
        "notice": "",
        "doc_notice": notice,
    }
    result = PrespecAdapter(FakeReader(), FakeAsk(result_dict))("R26BD1", "질문")
    assert result.doc_notice == notice
    assert result.citations == [Citation("사전규격 정보", "", None)]


def test_사전규격이_없으면_TargetNotFound이고_ask는_부르지_않는다():
    ask = FakeAsk()
    with pytest.raises(TargetNotFound):
        PrespecAdapter(FakeReader(not_found=True), ask)("R26BD1", "질문")
    assert ask.calls == []


def test_어댑터_호출_중_get_item은_reader가_준_행을_돌려준다():
    seen = []
    ask = FakeAsk(on_call=lambda no: seen.append(prespec_data.get_item(no)))
    PrespecAdapter(FakeReader(), ask)("R26BD1", "질문")
    assert seen == [RAW]


def test_원본_패키지_소스에_json_파일_읽기가_없다():
    src = "".join(p.read_text(encoding="utf-8") for p in Path(prespec_rag.__file__).parent.glob("*.py"))
    assert "prespec_items.json" not in src
    assert "def load_items" not in src


def test_메타_근거는_메타_컬렉션_없이_get_item_행으로_만든다(monkeypatch):
    def forbidden(*a, **k):
        raise AssertionError("메타 컬렉션을 부르면 안 된다")

    monkeypatch.setattr(vector_store, "get_store", forbidden)
    monkeypatch.setattr(prespec_data, "get_item", lambda no: RAW)
    evidence = retriever._meta_chunk("R26BD1")
    assert len(evidence) == 1
    assert evidence[0]["text"] == prespec_data.build_text(RAW)
    assert evidence[0]["source_type"] == prespec_data.SOURCE_META


@pytest.fixture
def reloaded_config(monkeypatch, tmp_path):
    from prespec_rag import config

    monkeypatch.setenv("CHROMA_DIR", "x")
    monkeypatch.setenv("CHAT_MODEL", "y")
    monkeypatch.setenv("AI_DATA_DIR", str(tmp_path))
    importlib.reload(config)
    try:
        yield config, tmp_path
    finally:
        monkeypatch.undo()
        importlib.reload(config)


def test_저장_경로는_AI_DATA_DIR_prespec_아래이고_모델은_고정이다(reloaded_config):
    config, tmp_path = reloaded_config
    base = tmp_path / "prespec"
    assert base in Path(config.CHROMA_DIR).parents or Path(config.CHROMA_DIR) == base
    assert base in Path(config.SPEC_FILES_DIR).parents or Path(config.SPEC_FILES_DIR) == base
    assert config.CHAT_MODEL == "gpt-6-luna"


def test_config_소스에_load_dotenv가_없다():
    from prespec_rag import config

    assert "load_dotenv" not in Path(config.__file__).read_text(encoding="utf-8")


def test_create_app_기본_사전규격_흐름은_PrespecAdapter이다():
    app = create_app(env=FAKE_ENV)
    assert isinstance(app.state.prespec_rag, PrespecAdapter)
