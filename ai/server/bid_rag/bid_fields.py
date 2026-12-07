"""나라장터 용역 공고 API 필드 매핑과 정규화.

API 필드명은 이 파일에만 둔다. 다른 모듈은 normalize_bid()가 만든 키만 쓴다.
API 값은 모두 문자열이고 빈 값은 "", 날짜는 초 유무가 섞여 있다 (실측).
"""
from datetime import datetime, timedelta, timezone

from bid_rag.doc_rules import parse_attachments

KST = timezone(timedelta(hours=9))
MAX_ATTACH = 10  # ntceSpecFileNm1 ~ ntceSpecFileNm10

# 처음에 이름을 확인하지 못했던 필드. build_snapshot이 채움률을 계속 출력해 API 변경을 감시한다.
# 2026-10-21 28일치 실행에서 7개 모두 채움률 100% → 확인됨
# 값: 0%일 때 실제 키를 찾기 위해 응답 키에서 찾아볼 글자들
UNCONFIRMED_FIELDS = {
    "dminsttNm": ["instt"],                   # 수요기관
    "ntceInsttNm": ["instt"],                 # 공고기관
    "presmptPrce": ["prce", "amt"],           # 추정가격
    "asignBdgtAmt": ["prce", "amt"],          # 배정예산
    "cntrctCnclsMthdNm": ["mthd", "cntrct"],  # 계약방법 (제한경쟁/일반경쟁/수의계약)
    "ntceKindNm": ["kind", "knd"],            # 공고종류 (등록공고/재공고/변경공고/취소공고)
    "bidNtceDtlUrl": ["url"],                 # 공고 상세 URL
}

DATE_FORMATS = ["%Y-%m-%d %H:%M:%S", "%Y-%m-%d %H:%M", "%Y%m%d%H%M%S", "%Y%m%d%H%M", "%Y-%m-%d"]


def _s(raw, key):
    """문자열 값을 앞뒤 공백 제거해서 꺼낸다. 없으면 ""."""
    v = raw.get(key)
    return str(v).strip() if v is not None else ""


def parse_dt(value):
    """'2026-10-21 10:00' / '2026-10-21 10:00:00' 등을 KST datetime으로. 실패하면 None."""
    value = (value or "").strip()
    for fmt in DATE_FORMATS:
        try:
            return datetime.strptime(value, fmt).replace(tzinfo=KST)
        except ValueError:
            continue
    return None


def parse_price(value):
    """'180000000' / '180000000.0' → 180000000. 비었거나 0 이하면 None."""
    value = (value or "").replace(",", "").strip()
    if not value:
        return None
    try:
        n = int(float(value))
    except ValueError:
        return None
    return n if n > 0 else None


def bid_ord(raw):
    try:
        return int(_s(raw, "bidNtceOrd") or 0)
    except ValueError:
        return 0


def keep_latest_ord(items):
    """같은 공고번호는 차수가 가장 큰 행만 남긴다 (정정·재공고·취소는 차수 증가 + 새 행)."""
    latest = {}
    for it in items:
        no = _s(it, "bidNtceNo")
        if not no:
            continue
        if no not in latest or bid_ord(it) > bid_ord(latest[no]):
            latest[no] = it
    return list(latest.values())


def category_lrg(raw):
    return _s(raw, "pubPrcrmntLrgClsfcNm")


def is_cancelled(raw):
    # 실측 값: "취소공고" (2026-10-21, ICT 28일치 51건)
    return "취소" in _s(raw, "ntceKindNm")


def raw_attachments(raw):
    """[(파일명, URL), ...] 파일명이 빈 칸은 건너뛴다."""
    out = []
    for i in range(1, MAX_ATTACH + 1):
        name = _s(raw, f"ntceSpecFileNm{i}")
        url = _s(raw, f"ntceSpecDocUrl{i}")
        if name:
            out.append((name, url))
    return out


def normalize_bid(raw):
    """API 원본 행 → 스냅샷 레코드 (설계 2.3 bid_meta 필드 기준)."""
    close = parse_dt(_s(raw, "bidClseDt"))
    notice = parse_dt(_s(raw, "bidNtceDt"))  # 공고일시 (2026-10-22 raw 11,189행 모두 채워짐) → 최근 공고순 정렬
    opening = parse_dt(_s(raw, "opengDt"))
    if close is None:  # 마감일시가 빈 공고가 있다 → 개찰일시로 대체 (실측)
        close = opening

    price = parse_price(_s(raw, "presmptPrce"))
    price_source = "추정가격"
    if price is None:
        price = parse_price(_s(raw, "asignBdgtAmt"))
        price_source = "배정예산" if price is not None else "미공개"

    return {
        "bid_no": _s(raw, "bidNtceNo"),
        "bid_ord": _s(raw, "bidNtceOrd"),
        "title": _s(raw, "bidNtceNm"),
        "notice_kind": _s(raw, "ntceKindNm"),
        "demand_agency": _s(raw, "dminsttNm"),
        "notice_agency": _s(raw, "ntceInsttNm"),
        "category_lrg": category_lrg(raw),
        "category_mid": _s(raw, "pubPrcrmntMidClsfcNm"),  # 앞뒤 공백 있음 → _s가 제거
        "category_sub": _s(raw, "pubPrcrmntClsfcNm"),     # 세부분류 (예: 정보시스템개발서비스). 2026-10-22 raw에서 확인, ICT 19종
        "contract_method": _s(raw, "cntrctCnclsMthdNm"),
        "award_method": _s(raw, "sucsfbidMthdNm"),
        "price": price if price is not None else -1,
        "price_source": price_source,
        "close_dt": close.isoformat() if close else "",
        "close_ts": int(close.timestamp()) if close else -1,
        "open_dt": opening.isoformat() if opening else "",
        "notice_dt": notice.isoformat() if notice else "",
        "notice_ts": int(notice.timestamp()) if notice else -1,
        "detail_url": _s(raw, "bidNtceDtlUrl"),
        "std_notice_url": _s(raw, "stdNtceDocUrl"),
        "attachments": parse_attachments(raw_attachments(raw), _s(raw, "stdNtceDocUrl")),
    }
