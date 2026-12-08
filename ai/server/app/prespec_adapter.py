import logging
from collections.abc import Callable

from app.db import TargetReader
from app.rag import NO_CITATION_NOTICE, Citation, RagResult

logger = logging.getLogger(__name__)


class PrespecAdapter:
    """원본 사전규격 RAG(prespec_rag)를 RagFn 모양으로 감싼다."""

    def __init__(self, reader: TargetReader, ask_fn: Callable | None = None):
        self._reader = reader
        self._ask_fn = ask_fn

    def __call__(self, target_no: str, question: str) -> RagResult:
        from prespec_rag import prespec_data

        target = self._reader.read_pre_spec(target_no)  # TargetNotFound는 그대로 올린다
        ask_fn = self._ask_fn
        if ask_fn is None:
            from prespec_rag.rag_graph import ask as ask_fn
        token = prespec_data.set_item_source(lambda _no: target.raw)
        try:
            result = ask_fn(target_no, question)
        finally:
            prespec_data.reset_item_source(token)
        return RagResult(
            answer=result["answer"],
            citations=[
                Citation(c["title"], c.get("loc") or "", c.get("url") or None)
                for c in result["citations"]
            ],
            doc_notice=result.get("doc_notice") or None,
        )

    def checklist(self, pre_spec_no: str) -> dict:
        from app.checklist import to_checklist
        from prespec_rag import prespec_data
        from prespec_rag.briefing import TASKS

        target = self._reader.read_pre_spec(pre_spec_no)  # TargetNotFound는 그대로 올린다
        ask_fn = self._ask_fn
        if ask_fn is None:
            from prespec_rag.rag_graph import ask as ask_fn
        task = TASKS["checklist"]
        token = prespec_data.set_item_source(lambda _no: target.raw)
        try:
            result = ask_fn(
                pre_spec_no, task["question"], task="checklist", search_queries=task["search_queries"]
            )
        finally:
            prespec_data.reset_item_source(token)
        checklist = to_checklist(result)
        # 읽힌 규격서가 있는데(안내 없음 또는 「일부만 반영」) 세 칸이 모두 비면 실패로 본다 (PRESPEC-02.10)
        notice = checklist["docNotice"]
        read_ok = notice is None or "일부만 반영" in notice
        if read_ok and not any(s["items"] for s in checklist["sections"]):
            logger.warning("checklist empty preSpecNo=%s: 세 칸이 모두 비어 실패 처리", pre_spec_no)
            raise ValueError("checklist sections all empty")
        # 근거 없음 안내는 /ask와 같은 고정 문구로 맞춘다 (AI-01 정한 것 28번)
        checklist["notice"] = None if checklist["citations"] else NO_CITATION_NOTICE
        return checklist
