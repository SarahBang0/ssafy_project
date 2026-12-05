"""
규격서 파일 형식 확인 스크립트
- data/prespec_items.json에서 사업 N건을 골라 규격서 파일을 내려받고 형식(PDF/HWP 등)을 센다.
- 결과: data/spec_files/ (내려받은 파일), 화면에 형식별 개수 출력

사용법
  python check_spec_files.py          # 기본 20건
  python check_spec_files.py 50       # 50건
"""
import json
import re
import sys
from collections import Counter
from pathlib import Path
from urllib.parse import unquote

import requests

from . import config
from . import http_client

ITEMS_PATH = Path("data/prespec_items.json")
OUT_DIR = Path("data/spec_files")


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


def main(limit: int):
    items = json.loads(ITEMS_PATH.read_text(encoding="utf-8"))[:limit]
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    types = Counter()
    file_counts = Counter()

    for it in items:
        rgst_no = it.get("bfSpecRgstNo")
        urls = [it.get(f"specDocFileUrl{i}") for i in range(1, 6)]
        urls = [u for u in urls if u]
        file_counts[len(urls)] += 1

        for idx, url in enumerate(urls, 1):
            try:
                res = http_client.get(url, label="규격서 내려받기", interval=config.DOWNLOAD_SLEEP_SEC)
            except http_client.HttpError as e:
                print(f"  실패 {rgst_no}-{idx}: {e}")
                types["다운로드 실패"] += 1
                continue
            name = get_filename(res, f"{rgst_no}_{idx}")
            ftype = guess_type(res.content, name)
            types[ftype] += 1
            safe = re.sub(r'[\\/:*?"<>|]', "_", name)
            (OUT_DIR / f"{rgst_no}_{idx}_{safe}").write_bytes(res.content)
            print(f"{rgst_no}-{idx} [{ftype}] {name}")

    print("\n=== 사업당 규격서 파일 수 ===")
    for n, c in sorted(file_counts.items()):
        print(f"  파일 {n}개: {c}건")
    print("=== 파일 형식 ===")
    for t, c in types.most_common():
        print(f"  {t}: {c}개")


if __name__ == "__main__":
    main(int(sys.argv[1]) if len(sys.argv) > 1 else 20)
