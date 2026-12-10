"""규격서 파일 형식·파일 이름을 다루는 함수 (스크립트 부분은 뺐다)"""
import re
from urllib.parse import unquote

import requests


def guess_type(content: bytes, filename: str) -> str:
    """파일 앞부분(매직 바이트)과 파일명으로 형식을 판단한다."""
    ext = filename.rsplit(".", 1)[-1].lower() if "." in filename else ""
    if content.startswith(b"%PDF"):
        return "pdf"
    if content.startswith(b"\xd0\xcf\x11\xe0"):  # OLE: HWP(5.0), 옛 doc/xls
        return "hwp" if ext in ("hwp", "") else ext
    if content.startswith(b"PK"):  # zip 계열: hwpx, docx, xlsx, zip
        return ext or "zip"
    return ext or "unknown"


def get_filename(res: requests.Response, fallback: str) -> str:
    cd = res.headers.get("Content-Disposition", "")
    m = re.search(r"filename\*?=(?:UTF-8'')?\"?([^\";]+)\"?", cd, re.I)
    if not m:
        return fallback
    name = unquote(m.group(1))
    try:  # 서버가 한글 파일명을 latin-1로 보내는 경우 복원
        name = name.encode("latin-1").decode("utf-8")
    except (UnicodeEncodeError, UnicodeDecodeError):
        pass
    return name
