import json
from pathlib import Path

import pytest

from app.db import Attachment, TargetReader
from app.rag import TargetNotFound

ROOT = next(p for p in Path(__file__).resolve().parents if (p / "docs" / "samples").is_dir())


def _first_item(path):
    data = json.loads(path.read_text(encoding="utf-8"))

    def find(o):
        if isinstance(o, list):
            return o
        if isinstance(o, dict):
            for v in o.values():
                r = find(v)
                if r and isinstance(r[0], dict):
                    return r
        return None

    return find(data)


BID_ITEM = _first_item(ROOT / "docs/samples/bid/getBidPblancListInfoServc__R26BK01736987.json")[0]
PRESPEC_ITEM = next(
    i
    for i in _first_item(
        ROOT / "docs/samples/prespec/getPublicPrcureThngInfoServc__20260907-day.json"
    )
    if i.get("specDocFileUrl1")
)

G2B = "https://www.g2b.go.kr/pn/pnp/pnpe/UntyAtchFile/downloadFile.do?bidPbancNo=R26BK01736987&bidPbancOrd=000&fileType=&fileSeq={}&prcmBsneSeCd=03"


class FakeCursor:
    """PyMySQL DictCursor 전제: fetchone은 {"title":..., "raw_json": "<json 문자열>"} dict 또는 None."""

    def __init__(self, conn):
        self.conn = conn

    def __enter__(self):
        return self

    def __exit__(self, *exc):
        return False

    def execute(self, sql, params=None):
        self.conn.executed.append((sql, params))

    def fetchone(self):
        if self.conn.error:
            raise self.conn.error
        return self.conn.row

    def close(self):
        pass


class FakeConn:
    def __init__(self, row=None, error=None):
        self.row = row
        self.error = error
        self.executed = []
        self.closed = 0

    def cursor(self):
        return FakeCursor(self)

    def close(self):
        self.closed += 1


def reader_for(conn):
    return TargetReader(lambda: conn)


def bid_row(raw, title="국세청 AI 시스템 구축 ISMP 수립"):
    return {"title": title, "raw_json": raw if isinstance(raw, str) else json.dumps(raw, ensure_ascii=False)}


def test_공고를_읽으면_제목_원문_첨부가_순번순으로_나온다():
    conn = FakeConn(bid_row(BID_ITEM))
    t = reader_for(conn).read_bid("R26BK01736987")
    assert t.bid_no == "R26BK01736987"
    assert t.title == "국세청 AI 시스템 구축 ISMP 수립"
    assert t.raw["bidNtceNo"] == "R26BK01736987"
    assert len(t.attachments) == 6
    assert t.attachments[0] == Attachment(
        "공고서_국가_일반_국내_정보화전략계획_1468_SW대기업참여제한예외_공동이행_하도급계획적정성_차등(3점)_발표.hwpx",
        G2B.format(1),
    )
    assert t.attachments[2] == Attachment("긴급입찰 사유서.pdf", G2B.format(3))
    assert t.attachments[5].url == G2B.format(6)


def test_공고_조회_SQL은_BINARY_차수내림차순_LIMIT1이고_번호는_값으로만_보낸다():
    conn = FakeConn(bid_row(BID_ITEM))
    reader_for(conn).read_bid("R26BK01736987")
    sql, params = conn.executed[0]
    assert "BINARY" in sql
    assert "ORDER BY bid_ord DESC" in sql
    assert "LIMIT 1" in sql
    assert params == ("R26BK01736987",)
    assert "R26BK01736987" not in sql


def test_사전규격을_읽으면_제목_원문_규격서주소가_나온다():
    conn = FakeConn({"title": "스케일업그라운드 건립 설계 용역", "raw_json": json.dumps(PRESPEC_ITEM, ensure_ascii=False)})
    t = reader_for(conn).read_pre_spec("R26BD00271675")
    assert t.pre_spec_no == "R26BD00271675"
    assert t.title == "스케일업그라운드 건립 설계 용역"
    assert t.raw["bfSpecRgstNo"] == "R26BD00271675"
    assert t.spec_doc_urls == [
        "https://www.g2b.go.kr/pn/pnz/pnza/UntyAtchFile/downloadFile.do?bfSpecRegNo=R26BD00271675&fileType=BFDTL&fileSeq=1"
    ]


def test_사전규격_조회_SQL은_BINARY와_값_바인딩을_쓴다():
    conn = FakeConn({"title": "t", "raw_json": json.dumps(PRESPEC_ITEM)})
    reader_for(conn).read_pre_spec("R26BD00271675")
    sql, params = conn.executed[0]
    assert "BINARY" in sql
    assert params == ("R26BD00271675",)
    assert "R26BD00271675" not in sql


def test_사전규격_규격서주소는_1에서_5번을_순서대로_읽고_빈칸은_건너뛰며_공백을_뗀다():
    raw = {
        "specDocFileUrl1": " https://a/1 ",
        "specDocFileUrl2": "",
        "specDocFileUrl3": "   ",
        "specDocFileUrl4": "https://a/4",
        "specDocFileUrl5": "https://a/5",
        "specDocFileUrl6": "https://a/6",
    }
    t = reader_for(FakeConn({"title": "t", "raw_json": json.dumps(raw)})).read_pre_spec("X")
    assert t.spec_doc_urls == ["https://a/1", "https://a/4", "https://a/5"]


def test_공고가_없으면_대상없음_예외가_난다():
    with pytest.raises(TargetNotFound):
        reader_for(FakeConn(None)).read_bid("NONE")


def test_사전규격이_없으면_대상없음_예외가_난다():
    with pytest.raises(TargetNotFound):
        reader_for(FakeConn(None)).read_pre_spec("NONE")


def test_빈주소_공백주소_앞뒤공백_빈이름_11번째칸을_처리한다():
    raw = {
        "ntceSpecDocUrl1": "",
        "ntceSpecDocUrl2": "   ",
        "ntceSpecDocUrl3": " https://a/3 ",
        "ntceSpecFileNm3": "  ",
        "ntceSpecDocUrl4": "https://a/4",
        "ntceSpecFileNm4": " 문서4.hwp ",
        "ntceSpecDocUrl5": 123,
        "ntceSpecDocUrl11": "https://a/11",
    }
    t = reader_for(FakeConn(bid_row(raw))).read_bid("B1")
    assert t.attachments == [Attachment(None, "https://a/3"), Attachment("문서4.hwp", "https://a/4")]


def test_원문이_깨져있으면_첨부는_빈목록이고_제목은_그대로이며_원문은_None이다():
    t = reader_for(FakeConn(bid_row("{깨짐", title="제목"))).read_bid("B1")
    assert t.attachments == []
    assert t.title == "제목"
    assert t.raw is None


def test_보낸_SQL은_모두_SELECT이다():
    conn = FakeConn(bid_row(BID_ITEM))
    reader_for(conn).read_bid("B1")
    conn2 = FakeConn({"title": "t", "raw_json": "{}"})
    reader_for(conn2).read_pre_spec("P1")
    sqls = [s for s, _ in conn.executed + conn2.executed]
    assert sqls
    assert all(s.strip().upper().startswith("SELECT") for s in sqls)


def test_성공하면_연결을_한번_닫는다():
    conn = FakeConn(bid_row(BID_ITEM))
    reader_for(conn).read_bid("B1")
    assert conn.closed == 1


def test_읽다가_예외가_나도_연결을_한번_닫고_예외를_그대로_올린다():
    conn = FakeConn(error=RuntimeError("db down"))
    with pytest.raises(RuntimeError, match="db down"):
        reader_for(conn).read_bid("B1")
    assert conn.closed == 1


# ---- FR-AI-06.1 차수를 지정해 읽기 (13)


class OrdConn(FakeConn):
    """차수별 행 사전을 가진 가짜 연결: 보낸 파라미터의 차수(둘째 값)로 행을 고른다."""

    def __init__(self, rows):
        super().__init__()
        self.rows = rows

    def cursor(self):
        conn = self

        class Cursor(FakeCursor):
            def fetchone(self):
                params = conn.executed[-1][1]
                return conn.rows.get(params[1])

        return Cursor(self)


def ord_rows():
    return {
        "000": bid_row({"ntceSpecFileNm1": "공고서0.pdf", "ntceSpecDocUrl1": "https://e.test/0.pdf"}, title="0차"),
        "001": bid_row({"ntceSpecFileNm1": "공고서1.pdf", "ntceSpecDocUrl1": "https://e.test/1.pdf"}, title="1차"),
        "002": bid_row({"ntceSpecFileNm1": "공고서2.pdf", "ntceSpecDocUrl1": "https://e.test/2.pdf"}, title="2차"),
    }


@pytest.mark.parametrize("ord_", ["001", "1"], ids=["세_자리", "앞_0_없음"])
def test_차수를_지정해_읽으면_세_자리로_채운_001_조건으로_조회하고_그_차수의_제목과_첨부가_나온다(ord_):
    conn = OrdConn(ord_rows())

    t = reader_for(conn).read_bid_ord("R26BK001", ord_)

    sql, params = conn.executed[0]
    assert "BINARY" in sql
    assert "bid_ord" in sql
    assert params == ("R26BK001", "001")
    assert t.title == "1차"
    assert t.attachments == [Attachment("공고서1.pdf", "https://e.test/1.pdf")]


def test_지정한_차수가_없으면_대상없음_예외가_난다():
    with pytest.raises(TargetNotFound):
        reader_for(OrdConn(ord_rows())).read_bid_ord("R26BK001", "003")
