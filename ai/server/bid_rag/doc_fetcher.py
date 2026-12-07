"""공고 첨부 PDF 내려받기·쪽별 텍스트 추출 (F2004).

캐시 우선: data/cache/files/{doc_id}.pdf가 있으면 다시 받지 않는다 (NF2002).
외부 호출은 재시도 3회, 호출 간격 0.3초 이상 (NF2006).
나라장터 첨부 URL은 로그인 없이 받아지고 Content-Type이 application/pdf다 (2026-10-21 실측).
"""
import logging
import re
import time
from pathlib import Path

import requests
from pypdf import PdfReader

log = logging.getLogger(__name__)

# 공백으로 바꿀 문자: 제어 문자(줄바꿈·탭 제외), DEL, NBSP, 폭 없는 공백, BOM
JUNK_CHARS = re.compile("[\\x00-\\x08\\x0b-\\x1f\\x7f\\u00a0\\u200b\\ufeff]")


class DocFetchError(RuntimeError):
    """화면에 보여 줄 수 있는 짧은 이유만 담는다."""


def _http_get(url, timeout):
    res = requests.get(url, timeout=timeout)
    res.raise_for_status()
    return res.content


def clean_text(text):
    """쪽 텍스트 정리: 제어 문자, 쪽 번호 줄('- 3 -'), 구분선(----), 겹친 공백·빈 줄.

    일부 공고서 PDF는 띄어쓰기 자리에 제어 문자(0x01)가 들어 있다 (2026-10-21 강원대 공고서 실측:
    "공동계약 및 구성방식"의 띄어쓰기가 0x01). 그대로 두면 키워드 검색과 임베딩이 망가지므로 공백으로 바꾼다.
    """
    text = JUNK_CHARS.sub(" ", text.replace("\r", ""))
    lines = []
    for line in text.split("\n"):
        line = re.sub(r"[ \t]+", " ", line).strip()
        if re.fullmatch(r"-\s*\d+\s*-", line) or re.fullmatch(r"[-=_─━]{5,}", line):
            continue
        lines.append(line)
    return re.sub(r"\n{3,}", "\n\n", "\n".join(lines)).strip()


class DocFetcher:
    def __init__(self, cache_dir, timeout=60, retries=3, min_interval=0.3, http_get=None, sleep=None):
        self.files_dir = Path(cache_dir) / "files"
        self.timeout = timeout
        self.retries = retries
        self.min_interval = max(min_interval, 0.3)
        self._http_get = http_get or _http_get
        self._sleep = sleep or time.sleep
        self._last_call = 0.0

    def path_for(self, doc_id):
        return self.files_dir / f"{doc_id}.pdf"

    def fetch(self, url, doc_id):
        """(파일 경로, 캐시 사용 여부)."""
        path = self.path_for(doc_id)
        if path.exists() and path.stat().st_size > 0:
            return path, True
        for attempt in range(1, self.retries + 1):
            wait = self.min_interval - (time.monotonic() - self._last_call)
            if wait > 0:
                self._sleep(wait)
            self._last_call = time.monotonic()
            try:
                content = self._http_get(url, self.timeout)
                break
            except Exception as e:
                log.warning("다운로드 실패 %s (%d/%d): %s", doc_id, attempt, self.retries, e)
                if attempt == self.retries:
                    raise DocFetchError("첨부 문서를 내려받지 못했습니다") from None
                self._sleep(attempt)
        if not content.startswith(b"%PDF"):
            log.warning("PDF가 아닌 응답 %s: %r", doc_id, content[:80])
            raise DocFetchError("첨부 문서가 PDF가 아닙니다")
        self.files_dir.mkdir(parents=True, exist_ok=True)
        tmp = path.with_suffix(".part")
        tmp.write_bytes(content)
        tmp.replace(path)
        return path, False

    def extract_pages(self, path):
        """[(쪽 번호 1부터, 정리한 텍스트)]. 글자가 없는 쪽은 뺀다."""
        try:
            reader = PdfReader(path)
            pages = [(i + 1, clean_text(page.extract_text() or "")) for i, page in enumerate(reader.pages)]
        except Exception as e:
            log.exception("PDF 열기 실패 %s", path)
            raise DocFetchError("첨부 문서를 읽지 못했습니다") from e
        pages = [(n, t) for n, t in pages if t]
        if not pages:
            raise DocFetchError("첨부 문서에서 글자를 찾지 못했습니다 (스캔본일 수 있음)")
        return pages
