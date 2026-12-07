"""국가/지방 계약 구분 (공통 규정을 공고에 맞게 고르기 위해).

국가 공고에 「지방자치단체 입찰시 낙찰자 결정기준」 같은 지방계약 규정이 근거로 섞이면 틀린 답이 된다.
프롬프트1 규칙만으로는 막지 못해서 (2026-10-21 국립대 공고에 지방 기준이 계속 뽑힘) 규칙으로 정한다.

공고 판정 순서 (2026-10-21 985건 실측: 파일명 단서 284건 중 기관명과 266건 일치, 불일치는 파일명이 맞았음)
 1. 첨부 파일명의 조건 약어: "(지방," "지방_" "지방SW" → 지방 / "(국가," "국가_" "국가+" → 국가
 2. 수요기관·공고기관 이름: 특별시·광역시·도청·시청·군청·구청·교육청, "경기도 …"처럼 도로 시작 → 지방
    (광역시경찰청 등 국가기관은 1번 단서로 걸러진다. "지방조달청"은 국가기관이라 보지 않는다)
 3. 그 밖은 국가
"""
import re

LOCAL, NATIONAL = "지방", "국가"

_FILE_LOCAL = re.compile(r"[(_,\s+]지방[_,)\s+]|\(지방|지방_|_지방|지방SW")
_FILE_NATIONAL = re.compile(r"[(_,\s+]국가[_,)\s+]|\(국가|국가_|_국가|국가\+")
_AGENCY_LOCAL = re.compile(
    r"특별시(?!.*경찰청)|광역시(?!.*경찰청)|특별자치|^[가-힣]+도\s|[가-힣]+도청|교육청|교육지원청"
    r"|[가-힣]+(시|군|구)청|[가-힣]+(시|군|구)의회|^[가-힣]+(시|군|구)$|도시공사|시설관리공단")


def bid_gov_level(demand_agency, notice_agency, attachment_names):
    names = " ".join(attachment_names)
    if _FILE_LOCAL.search(names):
        return LOCAL
    if _FILE_NATIONAL.search(names):
        return NATIONAL
    for agency in (demand_agency or "", notice_agency or ""):
        if _AGENCY_LOCAL.search(agency.strip()):
            return LOCAL
    return NATIONAL


def rule_gov_level(title):
    """공통 규정 문서 제목 → 국가/지방. 행정안전부 예규는 지방계약 규정이다."""
    t = "".join((title or "").split())
    return LOCAL if ("지방" in t or "행정안전부" in t) else NATIONAL
