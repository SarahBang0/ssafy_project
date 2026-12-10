import json
from collections.abc import Callable, Mapping
from dataclasses import dataclass
from typing import Any

import pymysql
import pymysql.cursors

from app.rag import TargetNotFound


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


_BID_SQL = (
    "SELECT title, raw_json FROM bid_notice "
    "WHERE bid_no = BINARY %s ORDER BY bid_ord DESC LIMIT 1"
)
_BID_ORD_SQL = "SELECT title, raw_json FROM bid_notice WHERE bid_no = BINARY %s AND bid_ord = %s"
_PRE_SPEC_SQL = "SELECT title, raw_json FROM pre_spec WHERE pre_spec_no = BINARY %s"


def _clean(value: Any) -> str | None:
    if not isinstance(value, str):
        return None
    value = value.strip()
    return value or None


def _parse(raw_json: Any) -> dict | None:
    try:
        raw = json.loads(raw_json)
    except (TypeError, ValueError):
        return None
    return raw if isinstance(raw, dict) else None


class TargetReader:
    """공고·사전규격을 DB에서 읽는다 (SELECT만)."""

    def __init__(self, connect: Callable[[], Any]):
        self._connect = connect

    def _fetch(self, sql: str, no: str) -> dict:
        conn = self._connect()
        try:
            with conn.cursor() as cur:
                cur.execute(sql, (no,))
                row = cur.fetchone()
        finally:
            conn.close()
        if row is None:
            raise TargetNotFound(no)
        return row

    @staticmethod
    def _to_target(bid_no: str, row: dict) -> BidTarget:
        raw = _parse(row["raw_json"])
        attachments: list[Attachment] = []
        if raw is not None:
            for n in range(1, 11):
                url = _clean(raw.get(f"ntceSpecDocUrl{n}"))
                if url:
                    attachments.append(Attachment(_clean(raw.get(f"ntceSpecFileNm{n}")), url))
        return BidTarget(bid_no, row["title"], raw, attachments)

    def read_bid(self, bid_no: str) -> BidTarget:
        row = self._fetch(_BID_SQL, bid_no)
        raw = _parse(row["raw_json"])
        attachments: list[Attachment] = []
        if raw is not None:
            for n in range(1, 11):
                url = _clean(raw.get(f"ntceSpecDocUrl{n}"))
                if url:
                    attachments.append(Attachment(_clean(raw.get(f"ntceSpecFileNm{n}")), url))
        return BidTarget(bid_no, row["title"], raw, attachments)

    def read_bid_ord(self, bid_no: str, bid_ord: str) -> BidTarget:
        conn = self._connect()
        try:
            with conn.cursor() as cur:
                cur.execute(_BID_ORD_SQL, (bid_no, bid_ord.zfill(3)))
                row = cur.fetchone()
        finally:
            conn.close()
        if row is None:
            raise TargetNotFound(bid_no)
        return self._to_target(bid_no, row)

    def read_pre_spec(self, pre_spec_no: str) -> PreSpecTarget:
        row = self._fetch(_PRE_SPEC_SQL, pre_spec_no)
        raw = _parse(row["raw_json"])
        urls: list[str] = []
        if raw is not None:
            for n in range(1, 6):
                url = _clean(raw.get(f"specDocFileUrl{n}"))
                if url:
                    urls.append(url)
        return PreSpecTarget(pre_spec_no, row["title"], raw, urls)


def connect_from_env(env: Mapping[str, str]) -> Callable[[], Any]:
    """PyMySQL 연결을 만드는 인자 없는 함수를 돌려준다. 행은 dict(DictCursor)."""

    def connect() -> Any:
        return pymysql.connect(
            host=env["AI_DB_HOST"],
            port=int(env["AI_DB_PORT"]),
            user=env["AI_DB_USER"],
            password=env["AI_DB_PASSWORD"],
            database=env["AI_DB_NAME"],
            charset="utf8mb4",
            cursorclass=pymysql.cursors.DictCursor,
            connect_timeout=5,
            read_timeout=10,
        )

    return connect
