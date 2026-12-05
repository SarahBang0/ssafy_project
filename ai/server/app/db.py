from collections.abc import Callable, Mapping
from dataclasses import dataclass
from typing import Any


@dataclass
class Attachment:
    name: str | None
    url: str


@dataclass
class BidTarget:
    bid_no: str
    title: str
    raw: dict | None
    attachments: list[Attachment]


@dataclass
class PreSpecTarget:
    pre_spec_no: str
    title: str
    raw: dict | None
    spec_doc_urls: list[str]


class TargetReader:
    """공고·사전규격을 DB에서 읽는다 (SELECT만)."""

    def __init__(self, connect: Callable[[], Any]):
        raise NotImplementedError

    def read_bid(self, bid_no: str) -> BidTarget:
        raise NotImplementedError

    def read_pre_spec(self, pre_spec_no: str) -> PreSpecTarget:
        raise NotImplementedError


def connect_from_env(env: Mapping[str, str]) -> Any:
    """PyMySQL 연결을 만든다. cursorclass=DictCursor로 지정해 행이 dict로 나온다."""
    raise NotImplementedError
