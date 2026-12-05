from collections.abc import Callable

from app.db import TargetReader
from app.rag import RagResult


class PrespecAdapter:
    """원본 사전규격 RAG(prespec_rag)를 RagFn 모양으로 감싼다."""

    def __init__(self, reader: TargetReader, ask_fn: Callable | None = None):
        raise NotImplementedError

    def __call__(self, target_no: str, question: str) -> RagResult:
        raise NotImplementedError
