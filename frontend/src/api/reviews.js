import http from './http'

// 기관 리뷰 API (FR-REVIEW-02). 돌려주는 값은 인터셉터가 꺼낸 data, 오류는 ApiError.

const agencyPath = (agencyCode) => `/agencies/${encodeURIComponent(agencyCode)}/reviews`

// FR-REVIEW-06 모든 기관의 리뷰 목록. 한 줄에는 content 대신 summaryLine이 온다.
// FR-REVIEW-06.4: q는 기관명 검색(앞뒤 공백 정리는 화면, 100자까지), sort: 'latest' | 'rating' | 'rating_asc' (서버 06.3).
// undefined인 조건은 axios가 쿼리에서 뺀다.
// 서버 06.3(#1154) 실제 응답으로 확인함 (2026-12-09: q 대소문자 무시 · % 글자 그대로 · rating_asc · 101자 400).
export function getReviews({ q, sort, page, size } = {}) {
  return http.get('/reviews', { params: { q, sort, page, size } })
}

// 기관별 리뷰 목록. sort: 'latest' | 'rating'. data: { items, page, size, totalCount }
export function getAgencyReviews(agencyCode, { sort, page, size } = {}) {
  return http.get(agencyPath(agencyCode), { params: { sort, page, size } })
}

// 리뷰 쓰기 (Access 필요). 409 REVIEW_ALREADY_EXISTS면 error.details.reviewId에 기존 리뷰 번호가 있다.
export function createReview(
  agencyCode,
  { ratingChange, ratingPayment, ratingCommunication, content },
) {
  return http.post(agencyPath(agencyCode), {
    ratingChange,
    ratingPayment,
    ratingCommunication,
    content,
  })
}

// 리뷰 고치기 (쓴 회원만). 별점 셋과 글을 한꺼번에 바꾼다.
export function updateReview(
  reviewId,
  { ratingChange, ratingPayment, ratingCommunication, content },
) {
  return http.put(`/reviews/${reviewId}`, {
    ratingChange,
    ratingPayment,
    ratingCommunication,
    content,
  })
}

// 리뷰 지우기 (쓴 회원만). data는 null
export function deleteReview(reviewId) {
  return http.delete(`/reviews/${reviewId}`)
}
