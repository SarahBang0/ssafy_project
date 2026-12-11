import http from './http'

// 분류 선택지 목록 `{ groups, collectedAt }` (FR-BID-02.21, D-61). 검색 필터·관심 분류·맞춤이 같이 쓴다.
// params(검색 조건)가 있으면 그 조건의 건수로 받는다 (BUG-1394). 없으면 조건 없이 부른다.
export function getCategories(params) {
  return params ? http.get('/bids/categories', { params }) : http.get('/bids/categories')
}
