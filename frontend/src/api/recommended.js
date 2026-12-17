import http from './http'

// 맞춤 API (FR-MATCH-01.10, 정한 것 16번)
// 맞춤 공고·맞춤 사전규격 한 쪽을 받는다. 두 API 모두 보호 API이고, Access 첨부와 401 재발급은 인터셉터가 한다.
// 받은 값을 고치거나 거르지 않는다. 값이 undefined인 파라미터는 axios가 쿼리에서 뺀다. 취소·캐시·timeout은 없다.
// size는 FR-MYPAGE-01.3(입찰 관리 요약의 두 박스)이 앞 3건만 받으려고 더했다. 맞춤 탭은 size를 안 넘겨 그대로다.
// 경로에 `/api`는 붙이지 않는다 (baseURL이 붙인다).

// 맞춤 공고 한 쪽을 받는다 (GET /bids/recommended).
// 인자: { sort, page, size }. 모두 없으면 쿼리 없이 부른다.
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「맞춤 목록」 items·page·size·totalCount·collectedAt), 오류는 ApiError.
export function getRecommendedBids({ sort, page, size } = {}) {
  return http.get('/bids/recommended', { params: { sort, page, size } })
}

// 맞춤 사전규격 한 쪽을 받는다 (GET /pre-specs/recommended).
// 인자: { page, size }. 받더라도 sort는 보내지 않는다(사전규격은 정렬이 없다). 모두 없으면 쿼리 없이 부른다.
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「맞춤 사전규격」 items·page·size·totalCount·collectedAt), 오류는 ApiError.
export function getRecommendedPreSpecs({ page, size } = {}) {
  return http.get('/pre-specs/recommended', { params: { page, size } })
}

// FR-MATCH-02.9 맞춤 화면 탭 건수용 (02.6 M3 되돌림). 같은 두 API를 한 건짜리(page 1 · size 1)로 부른다.
// 목록 함수와 따로 두어 탭 목록 요청과 섞이지 않는다. 돌려주는 값은 위 두 함수와 같은 data이고 화면은 totalCount만 쓴다.
export function countRecommendedBids() {
  return http.get('/bids/recommended', { params: { page: 1, size: 1 } })
}

export function countRecommendedPreSpecs() {
  return http.get('/pre-specs/recommended', { params: { page: 1, size: 1 } })
}
