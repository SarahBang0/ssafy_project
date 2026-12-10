"""
[데이터 준비 영역] 사전규격 도메인에 묶인 코드는 여기에 모은다
- 사전규격 1건 → 색인 텍스트 1개 + 메타데이터

색인 텍스트에 넣는 속성은 '사용자가 무엇으로 사업을 찾을지'를 기준으로 골랐다.
  사업명 / 발주·수요기관 / 배정예산 / 세부품명 / 의견마감·납품기한 / 업무구분
"""
import re
from contextvars import ContextVar

SOURCE_META = "사전규격 정보"  # 근거의 출처 유형 표시용


_item_source: ContextVar = ContextVar("prespec_item_source", default=None)


def set_item_source(fn):
    """사업 정보를 읽는 함수 (번호 -> 행 dict 또는 None)를 요청별로 지정한다. reset할 토큰을 돌려준다."""
    return _item_source.set(fn)


def reset_item_source(token) -> None:
    _item_source.reset(token)


def get_item(item_id: str) -> dict | None:
    fn = _item_source.get()
    return fn(item_id) if fn else None


# ---------- 값 정리 ----------
def _s(item: dict, key: str) -> str:
    """값이 없거나 None이면 빈 문자열"""
    v = item.get(key)
    return "" if v is None else str(v).strip()


def _to_int(value) -> int:
    try:
        return int(float(str(value).replace(",", "")))
    except (TypeError, ValueError):
        return 0


def format_won(amount: int) -> str:
    """242156810 → '2억 4,216만 원'"""
    if amount <= 0:
        return "정보 없음"
    eok, rest = divmod(amount, 100_000_000)
    man = round(rest / 10_000)
    if eok and man:
        return f"{eok}억 {man:,}만 원"
    if eok:
        return f"{eok}억 원"
    return f"{man:,}만 원"


def _date(value) -> str:
    """'2026-10-19 23:59:00' → '2026-10-19'"""
    return str(value or "")[:10]


def _date_int(value) -> int:
    """'2026-10-19 23:59:00' → 20261019 (조건 필터용)"""
    digits = re.sub(r"\D", "", str(value or ""))[:8]
    return int(digits) if len(digits) == 8 else 0


def detail_names(item: dict) -> list[str]:
    """'[1^8111239901^전산장비유지관리서비스],[2^...^...]' → ['전산장비유지관리서비스', ...]"""
    raw = str(item.get("prdctDtlList") or "")
    return [m.split("^")[-1].strip() for m in re.findall(r"\[([^\]]+)\]", raw) if "^" in m]


def bid_numbers(item: dict) -> list[str]:
    return re.findall(r"R\d{2}BK\d+", str(item.get("bidNtceNoList") or ""))


def spec_doc_urls(item: dict) -> list[str]:
    return [u for u in (item.get(f"specDocFileUrl{i}") for i in range(1, 6)) if u]


# ---------- 색인 텍스트 / 메타데이터 ----------
def build_text(item: dict) -> str:
    """항목 텍스트: 사전규격 1건 → 색인 텍스트 1개 (사업명·기관·예산·세부품명·일정·본공고 여부)"""
    budget = _to_int(item.get("asignBdgtAmt"))
    lines = [
        f"사업명: {_s(item, 'prdctClsfcNoNm')}",
        f"발주기관: {_s(item, 'orderInsttNm')}",
        f"실수요기관: {_s(item, 'rlDminsttNm')}",
        f"배정예산: {format_won(budget)}",
        f"업무구분: {_s(item, 'bsnsDivNm')}",
        f"세부품명: {', '.join(detail_names(item)) or '정보 없음'}",
        f"SW사업 대상: {'예' if item.get('swBizObjYn') == 'Y' else '아니오'}",
        f"사전규격 공개일: {_date(item.get('rgstDt') or item.get('rcptDt'))}",
        f"의견 등록 마감일: {_date(item.get('opninRgstClseDt')) or '정보 없음'}",
        f"납품기한: {_date(item.get('dlvrTmlmtDt')) or '정보 없음'}",
        f"본공고 등록 여부: {'등록됨 (' + ', '.join(bid_numbers(item)) + ')' if bid_numbers(item) else '아직 없음'}",
    ]
    return "\n".join(lines)


def build_metadata(item: dict) -> dict:
    """항목 메타데이터: Chroma 메타데이터는 str/int/float/bool만 가능하므로 None이 없게 만든다."""
    rgst_no = item["bfSpecRgstNo"]
    budget = _to_int(item.get("asignBdgtAmt"))
    return {
        "item_id": rgst_no,
        "source_type": SOURCE_META,
        "title": f"{_s(item, 'prdctClsfcNoNm')} · 사전규격 정보",
        "name": _s(item, "prdctClsfcNoNm"),
        "order_org": _s(item, "orderInsttNm"),
        "demand_org": _s(item, "rlDminsttNm"),
        "budget": budget,
        "opinion_deadline": _date(item.get("opninRgstClseDt")),
        "opinion_deadline_int": _date_int(item.get("opninRgstClseDt")),
        "registered": _date(item.get("rgstDt") or item.get("rcptDt")),
        "registered_int": _date_int(item.get("rgstDt") or item.get("rcptDt")),
        "doc_count": len(spec_doc_urls(item)),
        "bid_numbers": ",".join(bid_numbers(item)),
        # 원문 출처: 나라장터 사전규격 첨부 첫 파일 (없으면 빈 값)
        "url": (spec_doc_urls(item) or [""])[0],
    }


def display_label(item: dict) -> str:
    """항목 선택 이름: 항목 선택 목록에 보여줄 이름"""
    return f"{_s(item, 'prdctClsfcNoNm')} ({_s(item, 'orderInsttNm')})"

