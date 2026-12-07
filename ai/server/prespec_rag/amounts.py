"""
[금액 비교 영역] 규격서 금액과 사전규격 배정예산을 코드로 비교한다

LLM은 '198,093천원'과 '1억 9,809만 원'처럼 단위가 다른 금액을 다르다고 착각하기 쉽다.
그래서 금액을 원 단위 정수로 바꿔 코드로 비교하고, 그 결과만 프롬프트에 [금액 비교]로 넣는다.
차이가 AMOUNT_TOLERANCE(1%) 미만이면 같은 금액으로 본다.
"""
import re

from . import config

UNITS = {"억": 100_000_000, "천만": 10_000_000, "백만": 1_000_000, "만": 10_000, "천": 1_000, "": 1}

# '금198,093천원', '1억 9,809만 원', '198,093,000원', '2.5억원' (숫자+단위 덩어리 뒤에 '원')
# 반복 한 번을 원자 그룹(?>...)으로 묶어 '원'이 없을 때 숫자 덩어리를 다시 쪼개 보지 않게 함 (BUG-811)
_AMOUNT = re.compile(r"((?>\d[\d,]*(?:\.\d+)?\s*(?:억|천만|백만|만|천)?\s*)+)원")
_PART = re.compile(r"(\d[\d,]*(?:\.\d+)?)\s*(억|천만|백만|만|천)?")
# 금액 바로 앞(30자 안)에 이런 말이 있어야 사업 금액으로 본다 (단가·벌금 등은 제외)
# 규격서는 '사 업 비'처럼 글자 사이를 띄우기도 해서 글자마다 공백을 허용한다
_LABEL_WORDS = ["사업비", "사업예산", "소요예산", "배정예산", "추정가격", "추정금액", "기초금액",
                "사업금액", "용역비", "계약금액", "예산"]
_LABEL = re.compile("|".join(r"\s*".join(word) for word in _LABEL_WORDS))


def to_won(text: str) -> int | None:
    """'198,093천' → 198093000, '1억 9,809만' → 198090000 (단위 앞부분, '원' 제외)"""
    total, found = 0.0, False
    for num, unit in _PART.findall(text):
        try:
            total += float(num.replace(",", "")) * UNITS[unit or ""]
            found = True
        except ValueError:
            continue
    return round(total) if found else None


def find_amounts(text: str) -> list[tuple[str, int]]:
    """본문에서 사업 금액으로 보이는 표현 → [(원문 표현, 원)]"""
    out = []
    for m in _AMOUNT.finditer(text or ""):
        if not _LABEL.search(text[max(0, m.start() - 30):m.start()]):
            continue
        won = to_won(m.group(1))
        if won and won >= 1_000_000:  # 100만 원 미만은 사업 금액이 아닐 가능성이 높다
            out.append((m.group(0).strip(), won))
    return out


def same_amount(a: int, b: int, tolerance: float = config.AMOUNT_TOLERANCE) -> bool:
    return max(a, b) > 0 and abs(a - b) / max(a, b) < tolerance


def compare_budget(evidence: list[dict], budget: int) -> str:
    """금액 비교: 규격서 근거에 나온 사업 금액을 배정예산과 비교한 문장들 (프롬프트용).
    비교할 금액이 없으면 빈 문자열.
    """
    if budget <= 0:
        return ""
    lines, seen = [], set()
    for ev in evidence:
        if ev.get("source_type") != "규격서":
            continue
        for raw, won in find_amounts(ev.get("text", "")):
            if won in seen:
                continue
            seen.add(won)
            diff = abs(won - budget) / budget * 100
            verdict = ("같은 금액 (차이 1% 미만) → 금액 차이를 언급하지 않습니다"
                       if same_amount(won, budget) else f"다른 금액 (차이 {diff:.1f}%) → 차이를 알려줍니다")
            lines.append(f"- [근거 {ev['n']}] '{raw}' = {won:,}원, 사전규격 배정예산 {budget:,}원 → {verdict}")
    return "\n".join(lines)
