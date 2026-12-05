from collections.abc import Callable
from dataclasses import dataclass

NO_CITATION_NOTICE = "답의 근거가 된 문서를 찾지 못했어요. 원문을 확인해 주세요."


@dataclass
class Citation:
    title: str
    location: str
    url: str | None


@dataclass
class RagResult:
    answer: str
    citations: list[Citation]
    doc_notice: str | None = None


class TargetNotFound(Exception):
    pass


# (target_no, question) -> RagResult
RagFn = Callable[[str, str], RagResult]
