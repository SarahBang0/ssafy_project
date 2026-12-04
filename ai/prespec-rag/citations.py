"""
NF2005 [근거 표시 영역] 답변 속 [근거 n]을 찾아 실제로 인용된 근거만 돌려준다 (F2008)
"""
import re

_CITE = re.compile(r"\[근거\s*(\d+(?:\s*[,，]\s*\d+)*)\]")  # [근거 1], [근거 1, 3]

NO_CITATION_NOTICE = "답변에 인용된 근거가 없습니다. 사전규격 원문을 직접 확인해 주세요."


def source_label(ev: dict) -> str:
    """F2008, NF2007 출처 표시: 화면에 보여줄 출처. PDF '파일명 p.N', HWP/HWPX '파일명 > 목차 제목', 메타 '사전규격 정보'"""
    if not ev.get("loc"):
        return ev.get("title", "")
    sep = " " if str(ev["loc"]).startswith("p.") else " > "
    return f"{ev['title']}{sep}{ev['loc']}"


def format_context(evidence: list[dict]) -> str:
    """F2007 근거 묶음: 프롬프트3에 넣을 근거 묶음"""
    return "\n\n".join(
        f"[근거 {ev['n']}] ({ev['source_type']}) {source_label(ev)}\n{ev['text']}" for ev in evidence
    )


def cited_numbers(answer: str) -> list[int]:
    """답변에 나온 순서대로, 중복 없이"""
    nums = []
    for m in _CITE.finditer(answer or ""):
        for n in re.split(r"\s*[,，]\s*", m.group(1)):
            if int(n) not in nums:
                nums.append(int(n))
    return nums


def extract_citations(answer: str, evidence: list[dict]) -> list[dict]:
    """F2008 인용 근거 추리기: 인용된 근거만 [{n, title, source_type, loc, label, url, chunk_id}] (없는 번호는 버린다)"""
    by_n = {ev["n"]: ev for ev in evidence}
    return [
        {
            "n": n,
            "title": by_n[n]["title"],
            "source_type": by_n[n]["source_type"],
            "loc": by_n[n]["loc"],
            "label": source_label(by_n[n]),
            "url": by_n[n]["url"],
            "chunk_id": by_n[n]["chunk_id"],
        }
        for n in cited_numbers(answer) if n in by_n
    ]


def renumber_citations(answer: str, evidence: list[dict]) -> tuple[str, list[dict]]:
    """F2008 근거 번호 다시 매기기: 답변에 처음 나온 순서대로 근거 번호를 1, 2, 3…으로 다시 매긴다.
    본문의 [근거 n]과 돌려주는 근거 목록의 n이 같은 번호가 되고, 근거에 없는 번호는 본문에서 지운다.
    예) '…[근거 7] … [근거 3, 7]' → '…[근거 1] … [근거 2][근거 1]'
    """
    cites = extract_citations(answer, evidence)
    new_no = {c["n"]: i for i, c in enumerate(cites, 1)}

    def _sub(m: re.Match) -> str:
        olds = [int(n) for n in re.split(r"\s*[,，]\s*", m.group(1))]
        news = list(dict.fromkeys(new_no[n] for n in olds if n in new_no))
        return "".join(f"[근거 {n}]" for n in news)

    for c in cites:
        c["source_n"] = c["n"]   # 검색 결과에서의 원래 번호 (디버깅용)
        c["n"] = new_no[c["n"]]
    return _CITE.sub(_sub, answer), cites
