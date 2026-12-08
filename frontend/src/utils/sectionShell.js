// FR-MYPAGE-01.7 묶음 틀(SectionShell)이 안쪽 화면에 내려 주는 값의 키 (커뮤니티 틀의 utils/communityLayout.js와 같은 방식).
// 입찰 관리 틀이 provide하는 값은 「LNB 맞춤 조건 요약을 이 조건으로 바꾸는」 함수 (conditions) => void 이다.
// 입찰 현황(/me)이 맞춤 조건 줄에서 저장한 뒤 inject로 받아 보낸 6키를 넘긴다 (다시 부르지 않는다, MATCH 정한 것 43번과 같다).
export const SECTION_CONDITIONS_KEY = Symbol('sectionConditions')
