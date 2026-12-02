import http from './http'

// 분류 선택지 목록 `{ groups, collectedAt }` (FR-BID-02.21, D-61). 검색 필터·관심 분류·맞춤이 같이 쓴다.
export function getCategories() {
  return http.get('/bids/categories')
}
