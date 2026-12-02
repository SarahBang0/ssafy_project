import http from './http'

// 맞춤 API (FR-MATCH-01.10, 정한 것 16번)
// 맞춤 공고·맞춤 사전규격 한 쪽을 받는다. 두 API 모두 보호 API이고, Access 첨부와 401 재발급은 인터셉터가 한다.
// 받은 값을 고치거나 거르지 않는다. 값이 undefined인 파라미터는 axios가 쿼리에서 뺀다. 취소·캐시·timeout은 없다.
// 경로에 `/api`는 붙이지 않는다 (baseURL이 붙인다).

// 맞춤 공고 한 쪽을 받는다 (GET /bids/recommended).
// 인자: { sort, page }. 둘 다 없으면 쿼리 없이 부른다.
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「맞춤 목록」 items·page·size·totalCount·collectedAt), 오류는 ApiError.
export function getRecommendedBids({ sort, page } = {}) {
  return http.get('/bids/recommended', { params: { sort, page } })
}

// 맞춤 사전규격 한 쪽을 받는다 (GET /pre-specs/recommended).
// 인자: { page }. 받더라도 sort·size는 보내지 않는다. 없으면 쿼리 없이 부른다.
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「맞춤 사전규격」 items·page·size·totalCount·collectedAt), 오류는 ApiError.
export function getRecommendedPreSpecs({ page } = {}) {
  return http.get('/pre-specs/recommended', { params: { page } })
}
