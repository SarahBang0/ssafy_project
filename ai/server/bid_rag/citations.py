"""답변의 [근거 n] 파싱 → 인용된 근거만 (F2008).

인정하는 형식: [근거 2], [근거 2, 3], [근거 2, 근거 3], [근거2][근거 5]. 목록에 없는 번호는 버린다.
"""
import re

from bid_rag.keywords import synonym_groups

# [근거 2], [근거 2, 3], [근거 2, 근거 3] (gpt-4.1은 마지막 형식을 쓴다, 2026-10-22)
PATTERN = re.compile(r"\[근거\s*([\d\s,]+(?:,\s*근거\s*[\d\s,]+)*)\]")
NO_CITATION = "이 답변에는 인용된 근거가 없습니다. 원문으로 확인하세요"
NOT_FOUND_PHRASE = "제공된문서에서확인되지않습니다"  # 프롬프트3 규칙 3 (띄어쓰기 무시)
_LEAD = re.compile(r"^[^가-힣A-Za-z0-9]+")  # 첫 줄 앞의 목록 기호·따옴표 (- • > " 등)


def cited_numbers(answer, n_evidence):
    """답변에 나온 근거 번호 (1부터, 등장 순서, 중복 없음, 범위 밖 제외)."""
    out = []
    for m in PATTERN.finditer(answer or ""):
        for part in m.group(1).split(","):
            part = part.replace("근거", "").strip()
            if part.isdigit() and 1 <= int(part) <= n_evidence and int(part) not in out:
                out.append(int(part))
    return out


def cited_evidence(answer, evidence):
    """[(번호, Evidence)] — 인용된 근거만, 번호 순."""
    return [(n, evidence[n - 1]) for n in sorted(cited_numbers(answer, len(evidence)))]


# 근거 확인 때 빼는 일반 단어 (문서에 없어도 되는 말)
_GENERIC = {"적혀", "있음", "없음", "있다", "없다", "필요", "필요함", "해야", "함", "됨", "이라고", "라고", "명시", "명시됨",
            "기재", "기재됨", "문서", "공고", "조건", "요건", "경우", "및", "또는", "모두", "제출해야",
            "충족", "만족", "목록", "해당", "관련", "규정", "준수", "보유", "소지"}
# "제한 없음"처럼 없다는 주장: 앞 단어 + '없'이 본문에 붙어 있어야 인정한다
_ABSENCE = re.compile(r"([가-힣A-Za-z0-9]{2,})\s*(이|가|은|는|사항)?\s*없")


def _in_body(word, body):
    """단어(또는 동의어 묶음의 다른 말)가 본문에 있나. 끝 글자 하나는 조사·어미일 수 있어 떼고도 본다."""
    w = word.lower()
    if w in body or (len(w) > 3 and w[:-1] in body):
        return True
    for group in synonym_groups():  # "공동계약 불허" ↔ 문서 "공동수급 … 불허함"
        if w in group or (len(w) > 3 and w[:-1] in group):
            return any(t in body for t in group)
    return False


def grounded(value, texts, threshold=0.6):
    """값의 핵심 단어(2자 이상, 일반 단어 제외) 중 threshold 이상이 인용한 근거 본문에 있으면 True.

    LLM이 근거에 없는 내용을 지어 쓰는 것을 막는다 (2026-10-21 체크카드가 프롬프트 예시 문장
    "지역 제한 없음"을 근거 없이 그대로 씀). 띄어쓰기는 무시하고 비교한다.
    """
    words = [w for w in re.findall(r"[가-힣A-Za-z0-9]+", value or "") if len(w) >= 2 and w not in _GENERIC]
    if not words:
        return True
    body = "".join("".join(texts).split()).lower()
    bare = re.sub(r"[^가-힣a-z0-9]", "", body)  # "지역제한: 없음"의 문장부호 무시
    for m in _ABSENCE.finditer(value or ""):  # 없다는 주장은 근거에 같은 말이 있어야 한다
        w = m.group(1).lower()
        if not any(f"{w}{j}없" in bare for j in ("", "이", "가", "은", "는", "사항")):
            return False
    return sum(1 for w in words if _in_body(w, body)) / len(words) >= threshold


def format_evidence(evidence):
    """프롬프트3에 넣을 번호 붙은 근거 목록."""
    return "\n\n".join(f"[근거 {i}] ({ev.label()})\n{ev.text}" for i, ev in enumerate(evidence, 1))


def _numbers(text):
    """글 속 숫자 (천 단위 쉼표 무시, 앞 0 무시)."""
    text = re.sub(r"(?<=\d),(?=\d{3})", "", text or "")
    return [n.lstrip("0") or "0" for n in re.findall(r"\d+", text)]


def ungrounded_numbers(answer, evidence):
    """답변 속 두 자리 이상 숫자 중 어느 근거(본문·위치 표시)에도 없는 것 (등장 순서, 중복 없음).

    금액·날짜·비율·코드를 지어내거나 바꿔 쓰는 것을 막는다. [근거 n] 번호는 뺀다.
    """
    known = set()
    for ev in evidence:
        known.update(_numbers(ev.label() + " " + ev.text))
    nums = [n for n in _numbers(PATTERN.sub("", answer or "")) if len(n) >= 2]
    return [n for n in dict.fromkeys(nums) if n not in known]


def is_unknown(answer):
    """첫 줄이 "제공된 문서에서 확인되지 않습니다"로 시작하는 답변 (근거에 답이 없음).
    "제공된 문서에서 ○○은 확인되지 않습니다"처럼 사이에 말을 넣는 모델도 있어(gpt-5.6-luna, 2026-10-22 모델 비교) 함께 인정한다.
    첫 줄 중간에만 있으면 일부만 모르는 답이다 ("○○은 … 납부하며, △△은 제공된 문서에서 확인되지 않습니다 [근거 2]").
    이것까지 답 없음으로 보면 맞게 답한 부분의 근거가 지워진다 (2026-10-23 상호 점검에서 발견)."""
    first = next((line for line in (answer or "").splitlines() if line.strip()), "")
    first = _LEAD.sub("", first.replace(" ", "").replace("*", ""))
    return first.startswith(NOT_FOUND_PHRASE) or (first.startswith("제공된문서에서") and "확인되지않습니다" in first)
