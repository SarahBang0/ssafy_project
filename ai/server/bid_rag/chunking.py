"""쪽 단위 우선 청킹 (설계 2.5, F2005).

쪽 하나가 size 이하면 그대로 한 청크, 넘으면 size/overlap으로 나눈다.
근거에 "공고서 3쪽"처럼 위치를 보여 주려고 쪽 경계를 먼저 지킨다.
쪽 안에서는 절 제목 줄("3. 입찰참가자격")에서 먼저 자르고, 그 경계는 겹치지 않게 한다.
앞 절 끝과 섞인 청크는 어느 질문에도 가깝지 않아 벡터 검색에서 밀린다
(2026-10-22 "자격 뭐 필요해?": 2절 끝 + 3절 시작이 섞인 정답 청크가 벡터 20위 밖).
"""
import re

# 자를 위치로 선호하는 경계 (앞에 있을수록 우선)
BREAKS = ["\n\n", "\n", "다. ", ". ", " "]
# 절 제목 줄: "3. 입찰참가자격", "3-1. 제출서류". 번호 뒤 30자 이하로 끝나는 줄만 (번호 붙은 본문 문장은 길다)
HEADING = re.compile(r"\n(?=\d{1,2}(?:-\d{1,2})?\.\s*[가-힣(][^\n]{0,30}\n)")


def split_text(text, size, overlap):
    """size 이하 조각들로 나눈다. 조각 사이는 overlap만큼 겹친다. 가능하면 줄·문장 경계에서 자른다."""
    if size <= 0 or overlap >= size:
        raise ValueError("size > overlap >= 0 이어야 합니다")
    text = text.strip()
    if len(text) <= size:
        return [text] if text else []
    pieces, start = [], 0
    while start < len(text):
        end = start + size
        if end >= len(text):
            pieces.append(text[start:].strip())
            break
        window = text[start:end]
        heads = [m.start() for m in HEADING.finditer(window) if m.start() >= size // 4]
        if heads:  # 절 제목 앞에서 자르고, 다음 청크는 제목부터 (겹침 없음)
            cut = start + heads[-1] + 1
            pieces.append(text[start:cut].strip())
            start = cut
            continue
        cut = end
        for sep in BREAKS:
            pos = window.rfind(sep, size // 2)  # 너무 앞에서 자르지 않게 뒤쪽 절반에서만 찾는다
            if pos != -1:
                cut = start + pos + len(sep)
                break
        pieces.append(text[start:cut].strip())
        start = max(cut - overlap, start + 1)
    return [p for p in pieces if p]


def chunk_pages(pages, size, overlap, split_by_page=True):
    """[(쪽, 텍스트)] → [{"text", "page", "seq"}]. seq는 문서 안 순번(0부터)."""
    chunks = []
    if split_by_page:
        for page, text in pages:
            for piece in split_text(text, size, overlap):
                chunks.append({"text": piece, "page": page})
    else:
        # 쪽을 이어 붙여 나누고, 각 조각이 시작하는 쪽을 page로 쓴다 (청크 크기 비교 실험용)
        joined, starts = "", []
        for page, text in pages:
            starts.append((len(joined), page))
            joined += text + "\n\n"
        pos = 0
        for piece in split_text(joined, size, overlap):
            at = joined.find(piece[:50], max(pos - overlap, 0))
            pos = at if at != -1 else pos
            page = [p for s, p in starts if s <= pos][-1]
            chunks.append({"text": piece, "page": page})
    for i, c in enumerate(chunks):
        c["seq"] = i
    return chunks
