// FR-MATCH-01.24 맞춤 공고 틀(RecommendedView)이 탭(공고·사전규격)에 내려 주는 값의 키.
// 틀이 provide하는 값은 반응형 { status, conditions, reloadToken }이다 (MATCH 정한 것 43·49번).
// - status: 'loading' | 'error' | 'ready' (맞춤 조건을 불러온 상태)
// - conditions: getConditions 응답 6키. ready가 아니면 null
// - counts: { bid, preSpec } 각 탭이 받은 totalCount (FR-MATCH-01.26 탭 건수). 아직 모르면 null
// - reloadToken: 저장했는데 주소가 그대로일 때(이미 1쪽) 올려서 탭이 목록을 한 번 더 부르게 하는 신호
// 두 탭은 inject(RECOMMENDED_CONDITIONS_KEY, null)로 받는다. 틀 밖에서 마운트하면 null이고 지금처럼 동작한다.
export const RECOMMENDED_CONDITIONS_KEY = Symbol('recommendedConditions')
