"""질문 → 키워드 검색용 용어 (하이브리드 검색, 설계 2.5).

형태소 분석기 없이: 질문 단어에서 조사·어미를 떼고, domain/synonyms.txt 동의어 묶음으로 넓힌다.
모든 비교는 공백을 지우고 소문자로 한다.
"""
from functools import lru_cache
from pathlib import Path

SYNONYM_FILE = Path(__file__).resolve().parent / "synonyms.txt"

# 길이가 긴 것부터 뗀다
ENDINGS = sorted([
    "으로는", "에서는", "이야?", "으로", "에서", "에게", "까지", "부터", "이야", "인가", "인지", "해야", "하나",
    "하는", "할", "해", "돼", "한", "과", "와", "은", "는", "이", "가", "을", "를", "에", "의", "도", "만", "로", "야", "요", "?",
], key=len, reverse=True)
STOPWORDS = {"있어", "있나", "있는", "되나", "되는", "돼", "뭐", "뭐야", "알려줘", "어떻게", "이", "그", "수", "이공고",
             "공고", "이건", "여부", "필요", "가능", "참여", "적용", "말고", "신고", "비율"}


def norm(s):
    return "".join((s or "").split()).lower()


@lru_cache(maxsize=1)
def synonym_groups(path=SYNONYM_FILE):
    groups = []
    for line in Path(path).read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        terms = [norm(t) for t in line.split(",") if norm(t)]
        if terms:
            groups.append(tuple(dict.fromkeys(terms)))
    return tuple(groups)


def strip_ending(word, times=2):
    """조사·어미를 최대 times번 뗀다 ("공고야?" → "공고야" → "공고")."""
    for _ in range(times):
        for e in ENDINGS:
            if word.endswith(e) and len(word) - len(e) >= 2:
                word = word[: -len(e)]
                break
        else:
            break
    return word


def query_terms(question, groups=None):
    """질문 → 키워드 목록 (질문 단어 + 동의어). 순서 유지, 중복 없음."""
    groups = synonym_groups() if groups is None else groups
    words = []
    for w in question.replace(",", " ").replace(".", " ").split():
        w = strip_ending(norm(w))
        if len(w) >= 2 and w not in STOPWORDS:
            words.append(w)
    q = norm(question)
    expanded = [t for g in groups if any(t in q for t in g) for t in g]
    return list(dict.fromkeys(words + expanded))


def vector_query(question, groups=None):
    """벡터 검색용 질문: 맞은 동의어 묶음의 대표어(첫 단어)를 질문에 없으면 덧붙인다.

    "자격 뭐 필요해?"처럼 짧은 질문은 임베딩이 흐려서 정답 청크가 벡터 19위였다.
    "참가자격"을 덧붙이면 4위 (2026-10-22, R26BK01761240).
    """
    groups = synonym_groups() if groups is None else groups
    q = norm(question)
    heads = [g[0] for g in groups if any(t in q for t in g) and g[0] not in q]
    return " ".join([question, *dict.fromkeys(heads)])
