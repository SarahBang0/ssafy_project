"""FR-AI-01.4 공고 흐름 테스트 (가짜 reader·내려받기·LLM·임베딩과 고정 PDF).

원본 공고 RAG(bid_rag)를 BidAdapter가 RagFn 모양으로 감싼 결과를 본다.
"""
import json
import logging
import re
import socket
import sqlite3
import threading
import time
from pathlib import Path
from types import SimpleNamespace

import pytest
from fastapi.testclient import TestClient
from langchain_core.embeddings import DeterministicFakeEmbedding

import bid_rag
from app.bid_adapter import DOC_NOTICE, BidAdapter
from app.db import Attachment, BidTarget
from app.main import create_app
from app.rag import NO_CITATION_NOTICE, Citation, RagResult, TargetNotFound

from tests.test_ask import FAKE_ENV, HEADERS

BID_NO = "R26BK001"
NOTICE_URL = "https://example.test/files/notice.pdf"
RFP_URL = "https://example.test/files/rfp.pdf"
HWP_URL = "https://example.test/files/notice.hwp"
NOTICE_NAME = "공고서.pdf"
RFP_NAME = "제안요청서.pdf"
HWP_NAME = "공고서.hwp"
QUESTION = "공동수급은 가능한가요?"

NOTICE_PDF_PAGES = ["Notice overview page one.", "Joint contract is not allowed for this bid."]


# ---------------------------------------------------------------- 도구


def _pdf_escape(text: str) -> str:
    return text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")


def make_pdf(pages: list[str]) -> bytes:
    """쪽마다 ASCII 텍스트 한 줄(Helvetica)이 든 최소 PDF. 빈 문자열이면 글자 없는 쪽."""
    objects: list[bytes] = []
    n = len(pages)
    font_no = 3 + 2 * n
    kids = " ".join(f"{3 + 2 * i} 0 R" for i in range(n))
    objects.append(b"<< /Type /Catalog /Pages 2 0 R >>")
    objects.append(f"<< /Type /Pages /Kids [{kids}] /Count {n} >>".encode())
    for i, text in enumerate(pages):
        page_no, content_no = 3 + 2 * i, 4 + 2 * i
        objects.append(
            f"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] "
            f"/Contents {content_no} 0 R /Resources << /Font << /F1 {font_no} 0 R >> >> >>".encode()
        )
        stream = f"BT /F1 12 Tf 50 700 Td ({_pdf_escape(text)}) Tj ET".encode() if text else b""
        objects.append(b"<< /Length %d >>\nstream\n" % len(stream) + stream + b"\nendstream")
    objects.append(b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>")
    out = bytearray(b"%PDF-1.4\n")
    offsets = []
    for i, body in enumerate(objects, start=1):
        offsets.append(len(out))
        out += f"{i} 0 obj\n".encode() + body + b"\nendobj\n"
    xref_at = len(out)
    out += f"xref\n0 {len(objects) + 1}\n0000000000 65535 f \n".encode()
    for off in offsets:
        out += f"{off:010d} 00000 n \n".encode()
    out += f"trailer\n<< /Size {len(objects) + 1} /Root 1 0 R >>\nstartxref\n{xref_at}\n%%EOF\n".encode()
    return bytes(out)


def make_raw(attachments: list[Attachment]) -> dict:
    raw = {
        "bidNtceNo": BID_NO,
        "bidNtceOrd": "000",
        "bidNtceNm": "테스트 공고",
        "ntceKindNm": "등록공고",
        "dminsttNm": "테스트수요기관",
        "ntceInsttNm": "테스트공고기관",
        "bidNtceDt": "2026-12-01 09:00:00",
        "bidClseDt": "2026-12-20 10:00:00",
        "opengDt": "2026-12-20 11:00:00",
        "presmptPrce": "180000000",
        "cntrctCnclsMthdNm": "제한경쟁",
        "bidNtceDtlUrl": "https://example.test/detail/R26BK001",
        "stdNtceDocUrl": "",
    }
    for i, a in enumerate(attachments, start=1):
        raw[f"ntceSpecFileNm{i}"] = a.name
        raw[f"ntceSpecDocUrl{i}"] = a.url
    return raw


class FakeReader:
    def __init__(self, attachments=None, not_found=False):
        self.attachments = [] if attachments is None else attachments
        self.not_found = not_found
        self.calls: list[str] = []

    def read_bid(self, no):
        self.calls.append(no)
        if self.not_found:
            raise TargetNotFound(no)
        return BidTarget(no, "테스트 공고", make_raw(self.attachments), list(self.attachments))


class FakeHttp:
    """url -> bytes 사전. 값이 예외면 던진다. 부른 url을 기록한다 (스레드 안전)."""

    def __init__(self, files=None, delay=0.0):
        self.files = {} if files is None else files
        self.delay = delay
        self.urls: list[str] = []
        self._lock = threading.Lock()

    def __call__(self, url, timeout):
        with self._lock:
            self.urls.append(url)
        if self.delay:
            time.sleep(self.delay)
        value = self.files[url]
        if isinstance(value, Exception):
            raise value
        return value

    def count(self, url):
        return self.urls.count(url)


EVIDENCE_LINE = re.compile(r"(?m)^\[근거 (\d+)\] \((.*)\)$")


def evidence_numbers(prompt: str) -> dict[str, int]:
    """답 프롬프트의 근거 목록: 출처 표시 -> 번호. 예 {"공고서 2쪽 · 공고서.pdf": 3}"""
    return {label: int(n) for n, label in EVIDENCE_LINE.findall(prompt)}


def doc_number(prompt: str, page: int) -> int:
    return evidence_numbers(prompt)[f"공고서 {page}쪽 · {NOTICE_NAME}"]


def cite_page(page: int, text="공동계약은 불허로 적혀 있습니다"):
    return lambda prompt: f"{text} [근거 {doc_number(prompt, page)}]"


def pick_rfp(prompt: str) -> list[str]:
    """프롬프트2 후보 줄(`c1 | 구분 | 종류 | 파일명`) 중 제안요청서를 고른다."""
    return re.findall(r"(?m)^(c\d+) \|.*제안요청서", prompt)


class FakeLLM:
    """invoke(prompt) -> .content. 프롬프트2("selected")와 답 프롬프트를 구분한다."""

    def __init__(self, answer_fn=None, select_fn=None):
        self.answer_fn = answer_fn or (lambda p: f"답입니다 [근거 {next(iter(evidence_numbers(p).values()), 1)}]")
        self.select_fn = select_fn or (lambda p: [])
        self.prompts: list[str] = []

    @staticmethod
    def _reply(text):
        return SimpleNamespace(content=text)

    def invoke(self, prompt):
        self.prompts.append(prompt)
        if '"law_queries"' in prompt:
            return self._reply('{"law_queries": []}')
        if '"selected"' in prompt:
            return self._reply(json.dumps({"selected": self.select_fn(prompt)}))
        return self._reply(self.answer_fn(prompt))

    @property
    def answer_prompts(self):
        return [p for p in self.prompts if '"selected"' not in p]


def make_adapter(tmp_path, reader=None, http=None, llm=None, data_dir=None):
    reader = reader or FakeReader([Attachment(NOTICE_NAME, NOTICE_URL)])
    http = http or FakeHttp({NOTICE_URL: make_pdf(NOTICE_PDF_PAGES)})
    llm = llm or FakeLLM(cite_page(2))
    adapter = BidAdapter(
        reader,
        data_dir=data_dir or (tmp_path / "bid"),
        llm=llm,
        embeddings=DeterministicFakeEmbedding(size=64),
        http_get=http,
        sleep=lambda s: None,
    )
    return adapter, reader, http, llm


def notice_only_reader():
    return FakeReader([Attachment(NOTICE_NAME, NOTICE_URL)])


def chroma_row_count(data_dir: Path) -> int:
    """data_dir 아래 모든 Chroma 저장소의 청크(임베딩) 행 수 합계."""
    files = list(Path(data_dir).rglob("chroma.sqlite3"))
    assert files, "Chroma 저장소가 data_dir 아래에 없다"
    total = 0
    for f in files:
        conn = sqlite3.connect(f"file:{f.as_posix()}?mode=ro", uri=True)
        try:
            total += conn.execute("SELECT COUNT(*) FROM embeddings").fetchone()[0]
        finally:
            conn.close()
    return total


# ---------------------------------------------------------------- 도구 자체 확인


def test_도구_만든_PDF에서_쪽별_글자가_나온다():
    from pypdf import PdfReader
    import io

    reader = PdfReader(io.BytesIO(make_pdf(NOTICE_PDF_PAGES)))

    assert [p.extract_text().strip() for p in reader.pages] == NOTICE_PDF_PAGES


# ---------------------------------------------------------------- 1


def test_질문하면_reader에서_그_공고번호로_한_번_읽는다(tmp_path):
    adapter, reader, _, _ = make_adapter(tmp_path)

    adapter(BID_NO, QUESTION)

    assert reader.calls == [BID_NO]


def test_답_프롬프트에_DB에서_읽은_공고명이_들어간다(tmp_path):
    adapter, _, _, llm = make_adapter(tmp_path)

    adapter(BID_NO, QUESTION)

    assert any("테스트 공고" in p for p in llm.answer_prompts)


def test_bid_rag_소스에_스냅샷_JSON_읽기_흔적이_없다():
    sources = {p.name: p.read_text(encoding="utf-8") for p in Path(bid_rag.__file__).parent.glob("*.py")}

    hits = {name: m.group(0) for name, text in sources.items() if (m := re.search(r"snapshot\w*|bids_\w*", text, re.I))}

    assert hits == {}


# ---------------------------------------------------------------- 2


def test_reader가_공고없음을_던지면_그대로_올리고_내려받기와_LLM은_부르지_않는다(tmp_path):
    adapter, _, http, llm = make_adapter(tmp_path, reader=FakeReader(not_found=True))

    with pytest.raises(TargetNotFound):
        adapter(BID_NO, QUESTION)

    assert http.urls == []
    assert llm.prompts == []


# ---------------------------------------------------------------- 3


def test_선별된_PDF_첨부만_내려받고_hwp는_받지_않는다(tmp_path):
    reader = FakeReader(
        [Attachment(NOTICE_NAME, NOTICE_URL), Attachment(RFP_NAME, RFP_URL), Attachment(HWP_NAME, HWP_URL)]
    )
    http = FakeHttp({NOTICE_URL: make_pdf(NOTICE_PDF_PAGES), RFP_URL: make_pdf(["Requirements page."])})
    llm = FakeLLM(cite_page(2), select_fn=pick_rfp)
    adapter, _, _, _ = make_adapter(tmp_path, reader=reader, http=http, llm=llm)

    adapter(BID_NO, QUESTION)

    assert set(http.urls) == {NOTICE_URL, RFP_URL}


# ---------------------------------------------------------------- 4


def test_공고서에_답이_있으면_근거번호와_쪽수가_붙은_인용이_나온다(tmp_path):
    adapter, _, _, _ = make_adapter(tmp_path)

    result = adapter(BID_NO, QUESTION)

    assert isinstance(result, RagResult)
    assert "[근거 1]" in result.answer
    assert result.citations[0] == Citation(NOTICE_NAME, "2쪽", NOTICE_URL)
    assert result.doc_notice is None


# ---------------------------------------------------------------- 5


def test_근거번호는_등장_순서대로_다시_매기고_인용도_그_순서다(tmp_path):
    def answer(prompt):
        x, y = doc_number(prompt, 2), doc_number(prompt, 1)
        return f"A [근거 {x}] B [근거 {y}, {x}]"

    adapter, _, _, _ = make_adapter(tmp_path, llm=FakeLLM(answer))

    result = adapter(BID_NO, QUESTION)

    assert result.answer == "A [근거 1] B [근거 2, 1]"
    assert result.citations == [
        Citation(NOTICE_NAME, "2쪽", NOTICE_URL),
        Citation(NOTICE_NAME, "1쪽", NOTICE_URL),
    ]


# ---------------------------------------------------------------- 6


def test_공고서를_모든_재시도에서_못_받으면_예외_없이_공고정보만_답한다(tmp_path):
    http = FakeHttp({NOTICE_URL: ConnectionError("끊김")})
    adapter, _, _, _ = make_adapter(tmp_path, http=http, llm=FakeLLM())

    result = adapter(BID_NO, QUESTION)

    assert isinstance(result, RagResult)
    assert result.doc_notice == DOC_NOTICE


# ---------------------------------------------------------------- 7


@pytest.mark.parametrize(
    "content",
    [b"<html>not a pdf</html>", make_pdf(["", ""])],
    ids=["PDF가_아닌_응답", "글자_없는_PDF"],
)
def test_공고서를_읽을_수_없으면_공고정보만_답한다(tmp_path, content):
    http = FakeHttp({NOTICE_URL: content})
    adapter, _, _, _ = make_adapter(tmp_path, http=http, llm=FakeLLM())

    result = adapter(BID_NO, QUESTION)

    assert result.doc_notice == DOC_NOTICE


# ---------------------------------------------------------------- 8


@pytest.mark.parametrize(
    "attachments",
    [[Attachment(HWP_NAME, HWP_URL)], []],
    ids=["hwp뿐", "첨부_없음"],
)
def test_읽을_PDF_공고서가_없으면_내려받지_않고_공고정보만_답한다(tmp_path, attachments):
    http = FakeHttp({HWP_URL: b"hwp"})
    adapter, _, _, _ = make_adapter(tmp_path, reader=FakeReader(attachments), http=http, llm=FakeLLM())

    result = adapter(BID_NO, QUESTION)

    assert http.urls == []
    assert result.doc_notice == DOC_NOTICE


# ---------------------------------------------------------------- 9


def test_같은_데이터폴더로_새_어댑터를_만들어_다시_물어도_내려받기와_색인을_다시_하지_않는다(tmp_path):
    http = FakeHttp({NOTICE_URL: make_pdf(NOTICE_PDF_PAGES)})
    first, _, _, _ = make_adapter(tmp_path, http=http, llm=FakeLLM(cite_page(2)))
    first(BID_NO, QUESTION)
    chunks_after_first = chroma_row_count(tmp_path / "bid")

    second, _, _, _ = make_adapter(tmp_path, http=http, llm=FakeLLM(cite_page(2)))
    result = second(BID_NO, "입찰보증금은 얼마인가요?")

    assert http.count(NOTICE_URL) == 1
    assert chroma_row_count(tmp_path / "bid") == chunks_after_first
    assert any(c.title == NOTICE_NAME for c in result.citations)


# ---------------------------------------------------------------- 10


def test_같은_공고에_두_질문이_동시에_와도_공고서는_한_번만_내려받는다(tmp_path):
    http = FakeHttp({NOTICE_URL: make_pdf(NOTICE_PDF_PAGES)}, delay=0.4)
    adapter, _, _, _ = make_adapter(tmp_path, http=http)
    results, errors = [], []

    def run(question):
        try:
            results.append(adapter(BID_NO, question))
        except Exception as e:  # noqa: BLE001 - 실패를 모아서 단언한다
            errors.append(e)

    threads = [threading.Thread(target=run, args=(q,)) for q in ("공동수급은 가능한가요?", "입찰보증금은요?")]
    for t in threads:
        t.start()
    for t in threads:
        t.join(timeout=60)

    assert errors == []
    assert len(results) == 2
    assert all(isinstance(r, RagResult) for r in results)
    assert http.count(NOTICE_URL) == 1


# ---------------------------------------------------------------- 11


def test_답이_문서에서_확인되지_않으면_ask가_빈_인용과_안내문을_돌려준다(tmp_path):
    llm = FakeLLM(lambda p: "제공된 문서에서 확인되지 않습니다. 공고서 원문을 확인하세요.")
    adapter, _, _, _ = make_adapter(tmp_path, llm=llm)
    client = TestClient(create_app(FAKE_ENV, bid_rag=adapter))

    res = client.post("/ask", json={"targetType": "BID", "targetNo": BID_NO, "question": QUESTION}, headers=HEADERS)

    assert res.status_code == 200
    assert res.json()["citations"] == []
    assert res.json()["notice"] == NO_CITATION_NOTICE


# ---------------------------------------------------------------- 12

SECRET_Q = "비밀질문표시 공동수급으로 참여할 수 있나요?"
SECRET_A = "비밀답변표시"


def _conclusion_answer(prompt):
    return f"{SECRET_A} 공동수급으로 참여할 수 있습니다 [근거 {doc_number(prompt, 2)}]"


def _no_citation_answer(prompt):
    return f"{SECRET_A} 인용 표시가 없는 답입니다"


@pytest.mark.parametrize(
    "answer_fn",
    [_conclusion_answer, _no_citation_answer],
    ids=["단정문장_다시쓰기", "인용없는_답_차단"],
)
def test_로그에_질문과_답_글자가_남지_않는다(tmp_path, caplog, answer_fn):
    adapter, _, _, _ = make_adapter(tmp_path, llm=FakeLLM(answer_fn))
    caplog.set_level(logging.DEBUG)

    adapter(BID_NO, SECRET_Q)

    assert "비밀질문표시" not in caplog.text
    assert SECRET_A not in caplog.text


# ---------------------------------------------------------------- 13


def test_bid_rag를_주입하지_않으면_앱이_BidAdapter를_만들어_쓴다(tmp_path, monkeypatch):
    def no_network(*args, **kwargs):
        raise AssertionError("앱을 만들 때 네트워크를 부르면 안 된다")

    monkeypatch.chdir(tmp_path)
    monkeypatch.setattr(socket.socket, "connect", no_network)

    app = create_app(FAKE_ENV)

    assert isinstance(getattr(app.state, "bid_rag", None), BidAdapter)
