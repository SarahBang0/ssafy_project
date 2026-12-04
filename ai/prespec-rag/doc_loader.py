"""
규격서 텍스트 추출기 (PDF / HWPX / HWP)

load_document(path) -> [{"text": 본문, "loc": 위치}, ...]
  - PDF : 쪽 단위, loc = "p.3"
  - HWPX: 구역(섹션) 단위, loc = "섹션 1"
  - HWP : 구역(섹션) 단위, loc = "섹션 1"
  HWP/HWPX는 쪽 번호가 파일 안에 저장되지 않아서(화면에 그릴 때 정해짐) 섹션으로 위치를 표시한다.

find_headings(text) / heading_at(headings, pos)
  - HWP/HWPX 청크의 위치를 '가장 가까운 목차 제목'으로 표시하기 위한 도우미

설치: pip install pypdf olefile

테스트: python doc_loader.py            # data/spec_files 안의 파일을 모두 읽어 결과 요약
"""
import re
import struct
import sys
import zipfile
import zlib
from pathlib import Path
from xml.etree import ElementTree as ET


def _clean(text: str) -> str:
    # HWP는 글자를 2바이트씩 읽으므로 특수 기호가 서로게이트 두 조각으로 들어온다.
    # 짝이 맞는 조각은 한 글자로 합치고, 짝 없는 조각은 '�'로 바꿔 아래에서 지운다 (그대로 두면 임베딩 요청이 실패)
    text = text.encode("utf-16", "surrogatepass").decode("utf-16", "replace")
    text = re.sub(r"[-\U000f0000-\U0010ffff]", "", text)  # HWP 전용 기호(사용자 정의 영역)는 뜻이 없어 지운다
    text = re.sub(r"[\x00-\x08\x0b\x0c\x0e-\x1f�]", "", text)  # 제어문자 제거
    text = re.sub(r"[ \t]+", " ", text)
    text = re.sub(r"\n{3,}", "\n\n", text)
    return text.strip()


def _detect(path: Path) -> str:
    head = path.read_bytes()[:8]
    if head.startswith(b"%PDF"):
        return "pdf"
    if head.startswith(b"\xd0\xcf\x11\xe0"):
        return "hwp"
    if head.startswith(b"PK"):
        with zipfile.ZipFile(path) as z:
            if any(n.startswith("Contents/section") for n in z.namelist()):
                return "hwpx"
    return "unsupported"


# ---------- PDF ----------
def _load_pdf(path: Path) -> list[dict]:
    from pypdf import PdfReader

    reader = PdfReader(path)
    pages = []
    for i, page in enumerate(reader.pages, 1):
        text = _clean(page.extract_text() or "")
        if text:
            pages.append({"text": text, "loc": f"p.{i}"})
    return pages


# ---------- HWPX (zip + xml) ----------
def _load_hwpx(path: Path) -> list[dict]:
    sections = []
    with zipfile.ZipFile(path) as z:
        names = sorted(
            (n for n in z.namelist() if re.match(r"Contents/section\d+\.xml$", n)),
            key=lambda n: int(re.search(r"\d+", n).group()),
        )
        for idx, name in enumerate(names, 1):
            root = ET.fromstring(z.read(name))
            paras = []
            for p in root.iter():
                if p.tag.endswith("}p"):  # 문단
                    t = "".join(e.text or "" for e in p.iter() if e.tag.endswith("}t"))
                    if t.strip():
                        paras.append(t)
            text = _clean("\n".join(paras))
            if text:
                sections.append({"text": text, "loc": f"섹션 {idx}"})
    return sections


# ---------- HWP 5.0 (OLE + zlib + 레코드) ----------
HWPTAG_PARA_TEXT = 67


def _load_hwp(path: Path) -> list[dict]:
    import olefile

    ole = olefile.OleFileIO(str(path))
    try:
        header = ole.openstream("FileHeader").read()
        props = header[36]
        if props & 0b100:  # 배포용(암호화) 문서
            raise ValueError("배포용 HWP 문서라 본문을 읽을 수 없습니다.")
        compressed = bool(props & 0b1)

        streams = [d for d in ole.listdir() if d[0] == "BodyText"]
        streams.sort(key=lambda d: int(d[1].replace("Section", "")))

        sections = []
        for idx, s in enumerate(streams, 1):
            data = ole.openstream(s).read()
            if compressed:
                data = zlib.decompress(data, -15)
            texts, i = [], 0
            while i + 4 <= len(data):
                h = struct.unpack_from("<I", data, i)[0]
                tag, size = h & 0x3FF, (h >> 20) & 0xFFF
                i += 4
                if size == 0xFFF:
                    size = struct.unpack_from("<I", data, i)[0]
                    i += 4
                if tag == HWPTAG_PARA_TEXT:
                    texts.append(_para_text(data[i:i + size]))
                i += size
            text = _clean("\n".join(texts))
            if text:
                sections.append({"text": text, "loc": f"섹션 {idx}"})
        return sections
    finally:
        ole.close()


def _para_text(raw: bytes) -> str:
    """문단 텍스트에서 표·그림 같은 인라인 컨트롤(16바이트)을 건너뛰고 글자만 남긴다."""
    out, i = [], 0
    n = len(raw) - 1
    while i < n:
        code = struct.unpack_from("<H", raw, i)[0]
        if code in (10, 13):          # 줄바꿈
            out.append("\n"); i += 2
        elif code == 9:               # 탭 (컨트롤, 16바이트)
            out.append("\t"); i += 16
        elif code < 32:
            # 1개 문자 크기 컨트롤: 0, 10, 13, 24~31 / 나머지는 16바이트 확장 컨트롤
            i += 2 if code in (0, 24, 25, 26, 27, 28, 29, 30, 31) else 16
        else:
            out.append(chr(code)); i += 2
    return "".join(out)


# ---------- 공통 진입점 ----------
LOADERS = {"pdf": _load_pdf, "hwpx": _load_hwpx, "hwp": _load_hwp}


def file_kind(path) -> str:
    """'pdf' | 'hwpx' | 'hwp' | 'unsupported'"""
    return _detect(Path(path))


def load_document(path) -> list[dict]:
    """F2005 본문 추출: PDF(쪽)·HWPX/HWP(섹션) 파일 → [{'text', 'loc'}]"""
    path = Path(path)
    kind = _detect(path)
    if kind not in LOADERS:
        return []
    return LOADERS[kind](path)


# ---------- 목차 제목 (HWP/HWPX 위치 표시용) ----------
# 수준 1: Ⅰ. / Ⅰ제목 / I.   수준 2: 1. / 제1조   수준 3: 가.
_ROMAN = "ⅠⅡⅢⅣⅤⅥⅦⅧⅨⅩ"
_HEADING_PATTERNS = [
    (1, re.compile(rf"^([{_ROMAN}]\s*[.．]?|[IVX]{{1,4}}\s*[.．])\s*[^\s\d.]")),
    (2, re.compile(r"^(\d{1,2}\s*[.．]\s*[^\s\d.%]|제\s?\d+\s?조)")),  # '6.0', '99.9%'는 제외
    (3, re.compile(r"^[가-하]\s*[.．]\s*\S")),
]
_HEADING_MAX_LEN = 40


def _heading_level(line: str) -> int:
    if not line or len(line) > _HEADING_MAX_LEN:
        return 0
    # '가. 사업명 : ...' 같은 항목 값이나 문장은 제목이 아니다
    if ":" in line or "：" in line or re.search(r"(다|함|음|것)\s*[.。]?$", line):
        return 0
    for level, pattern in _HEADING_PATTERNS:
        if pattern.match(line):
            return level
    return 0


# ---------- 목차 영역 (제목 후보에서 뺀다) ----------
_TOC_MARK = re.compile(r"^(목\s*차|차\s*례|contents)$", re.I)
_PAGE_TAIL = re.compile(r"(?:\s*[·.…\-_]{2,}\s*|\s+)\d{1,3}$")  # '사업 개요 ···· 3', '사업 개요 3'
_INLINE_NUMBERS = re.compile(rf"(?:^|\s)(?:\d{{1,2}}\s*[.．]|[{_ROMAN}]\s*[.．]?)\s*[^\s\d]")
_TOC_SCAN_LIMIT = 300  # 목차 영역으로 볼 최대 줄 수


def _norm_title(line: str) -> str:
    """목차 줄과 본문 제목을 비교하기 위한 형태: 쪽번호·공백·마침표 제거 ('Ⅰ. 사업안내 1' = 'Ⅰ사업 안내')"""
    return re.sub(r"[\s.．·]", "", _PAGE_TAIL.sub("", line.strip())).lower()


def _paged_heading(line: str) -> bool:
    """쪽번호로 끝나는 제목 줄인지 ('1. 사업 개요 3')"""
    s = line.strip()
    return bool(_PAGE_TAIL.search(s)) and bool(_heading_level(_PAGE_TAIL.sub("", s)))


def _toc_like(line: str) -> bool:
    s = line.strip()
    if not s or s.isdigit() or (len(s) == 1 and s in _ROMAN):
        return True
    if _paged_heading(s) or _heading_level(s) or re.match(r"^\[?\s*붙임", s):
        return True
    return len(_INLINE_NUMBERS.findall(s)) >= 3  # 목차가 한 줄로 이어 붙어 추출된 경우


def _toc_ranges(lines: list[str]) -> list[tuple[int, int]]:
    """
    목차 영역 [(시작 줄, 끝 줄(포함 안 함)), ...]. (_toc_chapters가 같은 영역에서 장 제목을 고른다)
    시작: '목 차'·'차 례' 줄, 또는 쪽번호로 끝나는 제목 줄이 3개 이상 이어지는 곳
    끝: 목차에 이미 나온 제목이 다시 나오면(= 본문 시작) 또는 목차답지 않은 줄을 만나면
    """
    ranges, i, n = [], 0, len(lines)
    while i < n:
        s = re.sub(r"\s+", " ", lines[i].strip())
        nonblank = [l for l in lines[i:i + 8] if l.strip()][:3]
        marker = bool(_TOC_MARK.match(s))
        paged_run = len(nonblank) == 3 and all(_paged_heading(l) for l in nonblank)
        if not (marker or paged_run):
            i += 1
            continue
        start, j, seen = i, i + 1 if marker else i, set()
        while j < n and j - start < _TOC_SCAN_LIMIT and _toc_like(lines[j]):
            line = lines[j].strip()
            if _heading_level(_PAGE_TAIL.sub("", line)):
                key = _norm_title(line)
                if key in seen:  # 목차에 있던 제목이 다시 나옴 → 여기부터 본문
                    break
                seen.add(key)
            j += 1
        if seen:  # 제목이 하나도 없으면 목차가 아니다 ('목차'라는 낱말만 있는 줄 등)
            ranges.append((start, j))
        i = max(j, i + 1)
    return ranges


def _toc_top_entries(lines: list[str], ranges: list[tuple[int, int]]) -> list[str]:
    """
    목차의 장 제목 줄 (쪽번호 뺀 원래 줄). 들여쓰지 않은 제목 줄 중 가장 높은 수준만 고른다
    ('1. 사업 개요 3' O, ' 가. 사업개요 3' X).
    하위 항목이 들여쓰기 없이 추출된 목차('Ⅰ. 사업안내', '1. 사업개요'가 같은 칸)에서 '1. 사업개요'까지
    장으로 잡지 않게 하려고, 들여쓰기만 보지 않고 수준도 본다.
    """
    entries = []
    for a, b in ranges:
        for raw in lines[a:b]:
            if not raw.strip() or raw[0].isspace():
                continue
            line = _PAGE_TAIL.sub("", raw.strip())
            if _heading_level(line):
                entries.append(line)
    top = min((_heading_level(e) for e in entries), default=0)
    return [e for e in entries if _heading_level(e) == top]


def _toc_chapters(lines: list[str], ranges: list[tuple[int, int]]) -> set[str]:
    """
    목차의 장 제목 (_toc_top_entries).
    본문에서 Ⅰ.~Ⅵ.이 요구사항 분류처럼 장이 아닌 곳에 쓰여도, 목차에 장으로 나온 제목만 상위 제목으로 쓰기 위함
    """
    return {_norm_title(e) for e in _toc_top_entries(lines, ranges)}


_TOC_ENTRY = re.compile(rf"^(\d{{1,2}}\s*[.．]|[{_ROMAN}]\s*[.．]?|[IVX]{{1,4}}\s*[.．]|[가-하]\s*[.．])\s*(.+)$")
_UNNUMBERED_MIN = 4  # 번호 없는 본문 줄을 목차 제목과 맞출 때 최소 글자 수 ('기타' 같은 낱말이 아무 데서나 걸리지 않게)


def _toc_unnumbered(lines: list[str], ranges: list[tuple[int, int]]) -> dict[str, str]:
    """
    {번호를 뺀 장 제목: 목차의 원래 제목}. 본문 장 제목이 번호 없이 '사업개요'로만 적힌 문서에서
    목차의 '1. 사업개요 3'과 맞춰 제목으로 인식하기 위함.
    장 제목(_toc_top_entries)만 쓴다. 하위 제목('나. 추진전략')은 평가표 등 본문 곳곳에 같은 낱말이 나와 잘못 걸린다
    """
    out = {}
    for line in _toc_top_entries(lines, ranges):
        m = _TOC_ENTRY.match(line)
        if m and len(_norm_title(m.group(2))) >= _UNNUMBERED_MIN:
            out.setdefault(_norm_title(m.group(2)), line)
    return out


def document_toc(texts: list[str]) -> dict:
    """F2005, F2008 목차 정보: 문서 전체(HWP 섹션 여러 개)에서 {"chapters": 장 제목, "unnumbered": 번호 뺀 제목 → 원래 제목}.
    목차는 보통 첫 섹션에만 있으므로 한 번 구해 섹션마다 넘겨 쓴다
    """
    info = {"chapters": set(), "unnumbered": {}, "seen": set()}  # seen: 본문에서 이미 나온 장 (섹션을 넘어 이어짐)
    for text in texts:
        lines = text.split("\n")
        ranges = _toc_ranges(lines)
        info["chapters"] |= _toc_chapters(lines, ranges)
        for k, v in _toc_unnumbered(lines, ranges).items():
            info["unnumbered"].setdefault(k, v)
    return info


def find_headings(text: str, toc_info: dict | None = None) -> list[tuple[int, str]]:
    """F2005, F2008 목차 제목 위치: 본문에서 목차 제목 줄을 찾아 [(시작 위치, '상위 제목 > 제목'), ...]로 돌려준다.
    문서 앞쪽의 목차 영역(목차 표시 줄, 쪽번호로 끝나는 제목 줄들)은 제목 후보에서 빼고 영역 전체를 '목차'로 표시한다.
    그래서 본문 청크는 목차 줄이 아니라 본문에 나오는 실제 제목으로 위치가 표시된다.
    목차가 있으면 목차에 장으로 나온 제목만 상위 제목(수준 1)으로 쓴다.
    번호 없이 적힌 본문 장 제목('사업개요')은 목차의 번호 붙은 제목('1. 사업개요')과 맞춰 제목으로 쓴다.
    toc_info: 문서 전체의 목차 정보 (document_toc). 없으면 이 text의 목차에서 구한다.
    """
    found = []  # (pos, level, title)
    lines = text.split("\n")
    starts, pos = [], 0
    for raw in lines:
        starts.append(pos)
        pos += len(raw) + 1

    toc = _toc_ranges(lines)
    in_toc = {k for a, b in toc for k in range(a, b)}
    if toc_info is None:
        toc_info = {"chapters": _toc_chapters(lines, toc), "unnumbered": _toc_unnumbered(lines, toc), "seen": set()}
    chapters, unnumbered, seen = toc_info["chapters"], toc_info["unnumbered"], toc_info["seen"]
    for a, _ in toc:
        found.append((starts[a], 0, "목차"))

    for i, raw in enumerate(lines):
        if i in in_toc:
            continue
        line = raw.strip()
        if len(line) == 1 and line in _ROMAN:
            # 표 안의 장 제목: 'Ⅱ' 한 줄 + 다음 줄에 제목
            nxt = next((l.strip() for l in lines[i + 1:i + 4] if l.strip()), "")
            line = f"{line}. {nxt}" if nxt else ""
        level = _heading_level(line)
        if (not level and line and len(line) <= _HEADING_MAX_LEN and _norm_title(line) in unnumbered
                and _norm_title(unnumbered[_norm_title(line)]) not in seen):
            line = unnumbered[_norm_title(line)]  # 번호 없는 본문 장 제목 → 목차의 번호 붙은 제목 (장마다 한 번만)
            level = _heading_level(line)
        if level == 1:
            line = re.sub(rf"^([{_ROMAN}])\s*[.．]?\s*", r"\1. ", line)  # 'Ⅱ제목' → 'Ⅱ. 제목'
        if level and chapters:  # 목차가 알려 준 장 제목만 수준 1, 나머지 Ⅰ. 등은 그 장 아래 제목
            level = 1 if _norm_title(line) in chapters else max(level, 2)
            if level == 1:
                seen.add(_norm_title(line))
        if level:
            found.append((starts[i], level, line))
    found.sort()

    headings, top = [], ""
    for p, level, title in found:
        if level == 0:  # 목차 영역
            top = ""
            headings.append((p, title))
            continue
        if level == 1:
            top = title
            headings.append((p, title))
        else:
            headings.append((p, f"{top} > {title}" if top else title))
    return headings


# 제안요청서 요구사항 표: '요구사항 고유번호 SER-01 요구사항 명칭 정보보안 계획 수립'
_REQUIREMENT = re.compile(
    r"요구사항\s*고유\s*번호\s*([A-Z]{2,4}\s*-\s*\d{1,3})\s*요구사항\s*명\s*칭\s*(.+?)(?=\n|요구사항|$)"
)


def find_requirements(text: str) -> list[tuple[int, str]]:
    """F2005, F2008 요구사항 ID 위치: [(시작 위치, 'SER-01 정보보안 계획 수립 및 실행'), ...]"""
    return [
        (m.start(), f"{re.sub(r'\s+', '', m.group(1))} {m.group(2).strip()[:_HEADING_MAX_LEN]}")
        for m in _REQUIREMENT.finditer(text)
    ]


def _last_before(marks: list[tuple[int, str]], pos: int) -> tuple[int, str] | None:
    found = None
    for p, title in marks:
        if p > pos:
            break
        found = (p, title)
    return found


def heading_at(headings: list[tuple[int, str]], pos: int, default: str = "") -> str:
    """pos 위치에서 가장 가까운(직전) 목차 제목"""
    found = _last_before(headings, pos)
    return found[1] if found else default


def location_at(headings, requirements, pos: int, default: str = "") -> str:
    """F2008 근거 위치: '목차 제목 › 요구사항 ID 이름'. 요구사항 표 안이 아니면 목차 제목만.
    요구사항보다 뒤에 새 목차 제목이 나왔으면 그 요구사항은 끝난 것으로 본다.
    """
    head = _last_before(headings, pos)
    req = _last_before(requirements, pos)
    title = head[1] if head else default
    if req and (not head or req[0] > head[0]):
        return f"{title} › {req[1]}"
    return title


if __name__ == "__main__":
    folder = Path(sys.argv[1] if len(sys.argv) > 1 else "data/spec_files")
    ok = fail = skip = 0
    for f in sorted(folder.iterdir()):
        kind = _detect(f)
        if kind not in LOADERS:
            skip += 1
            continue
        try:
            parts = load_document(f)
            chars = sum(len(p["text"]) for p in parts)
            preview = parts[0]["text"][:40].replace("\n", " ") if parts else ""
            print(f"[{kind}] {len(parts)}개 위치, {chars:,}자 | {f.name[:40]} | {preview}")
            ok += 1
        except Exception as e:
            print(f"[{kind}] 실패 | {f.name[:40]} | {e}")
            fail += 1
    print(f"\n성공 {ok} / 실패 {fail} / 지원 안 함(xlsx 등) {skip}")
