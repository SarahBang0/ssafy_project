"""첨부 문서 종류 판정과 잡음 규칙.

파일명 규칙은 ICT 공고 PDF 파일명을 보고 만든 초안이다 (2026-10-21 14일치 CSV, 28일치 스냅샷).
비교는 공백을 지우고 소문자로 바꿔서 한다.
"""
import hashlib
import re

# 1순위: API의 stdNtceDocUrl(표준 공고서)과 URL이 같은 첨부는 파일명과 상관없이 공고서다
#        (2026-10-21 실측: 985건 중 968건에 있고 항상 첨부 중 하나와 같다. 파일명이 "R26BK…_강원대학교.pdf"처럼 단서가 없어도 공고서)
# 2순위: 파일명 규칙. 위에서부터 검사해 먼저 맞는 종류로 정한다.
# - "입찰공고 및 입찰유의서.pdf"는 공고서다 → 강한 공고서 단어를 계약예규보다 먼저 본다
# - "협상에의한계약체결기준 및 계약조건 등.pdf"는 계약예규다 → 약한 단어 "공고"는 계약예규 다음에 본다
DOC_TYPE_RULES = [
    ("제안요청서", ["제안요청서", "rfp"]),  # "제안요청"만 쓰면 "제안요청설명회"가 걸린다
    ("과업지시서", ["과업지시서", "과업내용서", "과업설명서"]),
    ("공고서", ["공고서", "공고문", "입찰공고", "입찰안내서", "입찰설명서", "계약안내서"]),
    ("계약예규", ["계약체결기준", "계약조건", "계약일반조건", "입찰유의서", "특별유의서", "낙찰자결정기준", "운용요령", "계약예규"]),
    ("공고서", ["공고"]),
]
# 공고서 파일명에 조건을 줄여 쓴 경우: "선관위(국가+1468+조평+공동).pdf", "국가_중기간_유지관리_SW_1468_공동.pdf"
# 국가/지방 + 4자리 업종코드. 연도(20xx)는 업종코드로 보지 않는다.
NOTICE_CODE = re.compile(r"(국가|지방).*(?<!\d)(?!20)\d{4}(?!\d)|(?<!\d)(?!20)\d{4}(?!\d).*(국가|지방)")
OTHER = "기타"

# 공고 내용과 무관한 첨부 (docs/domain.md 제외 대상). 공고서로 판정되면 잡음으로 보지 않는다.
NOISE_KEYWORDS = ["사칭", "행동규범", "summarynotice", "summarynote", "협약서", "카탈로그", "가격표"]


def _norm(name):
    return "".join((name or "").split()).lower()


def ext_of(name):
    name = (name or "").strip().lower()
    return name.rsplit(".", 1)[-1] if "." in name else ""


def doc_type_of(name):
    n = _norm(name)
    for doc_type, keys in DOC_TYPE_RULES:
        if any(k in n for k in keys):
            return doc_type
    if NOTICE_CODE.search(n):
        return "공고서"
    return OTHER


def is_noise(name):
    if doc_type_of(name) == "공고서":  # 공고서는 어떤 제외 규칙보다 우선 (F2003/F2004)
        return False
    n = _norm(name)
    return any(k in n for k in NOISE_KEYWORDS)


# 같은 계약예규 판정 (공통 규정 중복 제거, 2026-10-23)
# 공고마다 같은 예규를 파일명만 다르게 붙인다: "붙임3. (계약예규) 용역계약일반조건(기획재정부계약예규).pdf",
# "용역계약일반조건(재정경제부계약예규)(제149호)(20260430).pdf". 앞 번호와 괄호(부처·호수·날짜·분류 표시)를 떼면 같은 이름이 된다
RULE_BRACKETS = re.compile(r"[(\[［【〔][^)\]］】〕]*[)\]］】〕]")
RULE_PREFIX = re.compile(r"^(붙임|별첨|첨부)?[\d.\-_)]*")
RULE_DATE = re.compile(r"(?<!\d)(20\d{6})(?!\d)")


def rule_key(name):
    """같은 예규인지 보는 이름: 앞 번호·괄호를 뗀 본문 ("용역계약일반조건")."""
    n = RULE_BRACKETS.sub("", _norm(name).removesuffix(".pdf"))
    return RULE_PREFIX.sub("", n)


def rule_version(name):
    """판 비교용 파일명 날짜(YYYYMMDD 정수). 날짜가 없으면 0 → 날짜 있는 판이 남는다."""
    dates = RULE_DATE.findall(_norm(name))
    return max(int(d) for d in dates) if dates else 0


def make_doc_id(url):
    """원문 URL의 SHA1 앞 12자리 (설계 2.3)."""
    return hashlib.sha1(url.encode("utf-8")).hexdigest()[:12]


def parse_attachments(pairs, std_notice_url=""):
    """[(파일명, URL)] → 스냅샷용 첨부 목록. std_notice_url과 같은 첨부는 표준 공고서."""
    out = []
    for name, url in pairs:
        is_std = bool(std_notice_url) and url == std_notice_url
        out.append({
            "name": name,
            "url": url,
            "doc_id": make_doc_id(url) if url else "",
            "ext": ext_of(name),
            "doc_type": "공고서" if is_std else doc_type_of(name),
            "is_noise": False if is_std else is_noise(name),
            "is_std_notice": is_std,
        })
    return out


def usable_pdfs(attachments):
    """잡음이 아니고 URL이 있는 PDF 첨부만."""
    return [a for a in attachments if a["ext"] == "pdf" and a["url"] and not a["is_noise"]]
