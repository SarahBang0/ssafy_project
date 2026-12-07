import http from './http'

// 기관 리뷰 API (FR-REVIEW-02). 돌려주는 값은 인터셉터가 꺼낸 data, 오류는 ApiError.

const agencyPath = (agencyCode) => `/agencies/${encodeURIComponent(agencyCode)}/reviews`

// FR-REVIEW-06 모든 기관의 리뷰 목록. sort: 'latest' | 'rating'. 한 줄에는 content 대신 summaryLine이 온다.
export function getReviews({ sort, page, size } = {}) {
  return http.get('/reviews', { params: { sort, page, size } })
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
