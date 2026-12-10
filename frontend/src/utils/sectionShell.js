// FR-MYPAGE-01.7 묶음 틀(SectionShell)이 안쪽 화면에 내려 주는 값의 키 (커뮤니티 틀의 utils/communityLayout.js와 같은 방식).
// 공고 · 입찰 관리 틀이 provide하는 값은 「LNB 아래 기준 시각 상자에 이 수집 시각을 보이는」 함수 (collectedAt) => void 이다 (FR-MYPAGE-01.11).
// 안쪽 화면은 composables/useSectionCollectedAt.js로 자기 응답의 collectedAt을 보낸다. 틀 밖에서 열면 없다.
// (예전 「맞춤 조건 요약」 키 SECTION_CONDITIONS_KEY는 상자를 없애며 뺐다, 디자이너 검수 12/08)
export const SECTION_COLLECTED_KEY = Symbol('sectionCollectedAt')
