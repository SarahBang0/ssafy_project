"""공고 1건 → 항목 텍스트 (설계 2.2, F2001).

임베딩은 180000000 같은 숫자를 잘 다루지 못해 금액은 한글 + 구간으로 쓴다.
정확한 금액 비교는 메타데이터 price(정수)로 한다.
"""
# (상한 미만, 이름). 위에서부터 검사한다
PRICE_BANDS = [
    (50_000_000, "5천만 미만"),
    (100_000_000, "5천만~1억"),
    (500_000_000, "1억~5억"),
    (2_000_000_000, "5억~20억"),
    (4_000_000_000, "20억~40억"),
]
TOP_BAND = "40억 이상"
NO_PRICE = "미공개"


def korean_won(price):
    """180000000 → '1억 8,000만 원', 179463309 → '1억 7,946만 3,309원', -1 → '미공개'."""
    if price is None or price <= 0:
        return NO_PRICE
    eok, rest = divmod(price, 100_000_000)
    man, won = divmod(rest, 10_000)
    parts = []
    if eok:
        parts.append(f"{eok:,}억")
    if man:
        parts.append(f"{man:,}만")
    if won:
        parts.append(f"{won:,}원")
    else:
        parts[-1] += " 원"
    return " ".join(parts)


def price_band(price):
    if price is None or price <= 0:
        return NO_PRICE
    for upper, name in PRICE_BANDS:
        if price < upper:
            return name
    return TOP_BAND


def _dt(iso):
    """'2026-11-03T10:00:00+09:00' → '2026-11-03 10:00'."""
    return iso[:16].replace("T", " ") if iso else "미정"


def attachment_names(bid):
    """잡음을 뺀 첨부파일명 (HWP도 파일명에 조건이 있어 포함한다)."""
    return [a["name"] for a in bid["attachments"] if not a["is_noise"]]


def build_item_text(bid):
    price = korean_won(bid["price"])
    if bid.get("price_source") == "배정예산":
        price += " (배정예산 기준)"
    lines = [
        f"[공고] {bid['title']}",
        f"공고번호: {bid['bid_no']}-{bid['bid_ord']} ({bid['notice_kind'] or '공고종류 없음'})",
        f"수요기관: {bid['demand_agency']} / 공고기관: {bid['notice_agency']}",
        f"분류: {' > '.join(c for c in (bid['category_lrg'], bid['category_mid'], bid.get('category_sub', '')) if c)}",
        f"계약방법: {bid['contract_method']} / 낙찰방법: {bid['award_method']}",
        f"추정가격: {price} ({price_band(bid['price'])})",
        f"입찰마감: {_dt(bid['close_dt'])} / 개찰: {_dt(bid['open_dt'])}",
        f"첨부문서: {'; '.join(attachment_names(bid)) or '없음'}",
    ]
    return "\n".join(lines)
