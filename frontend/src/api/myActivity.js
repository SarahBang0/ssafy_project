import http from './http'

// FR-MYPAGE-02.5 「내 활동」 API: 로그인한 회원 본인이 쓴 글 · 댓글 · 리뷰 목록 (Access는 인터셉터가 붙인다).
//   GET /api/members/me/posts     내가 쓴 글   (FR-MYPAGE-02.1)
//   GET /api/members/me/comments  내가 쓴 댓글 (FR-MYPAGE-02.2)
//   GET /api/members/me/reviews   내가 쓴 리뷰 (FR-MYPAGE-02.3)
// 인자: { page, size }. 돌려주는 값: 인터셉터가 꺼낸 data (07 「내가 쓴 글·댓글·리뷰 목록」 { items, page, size, totalCount }),
// 오류는 ApiError (Access 없음·만료·탈퇴 401 UNAUTHORIZED, page·size 400 INVALID_INPUT).
export function getMyPosts({ page, size } = {}) {
  return http.get('/members/me/posts', { params: { page, size } })
}

export function getMyComments({ page, size } = {}) {
  return http.get('/members/me/comments', { params: { page, size } })
}

export function getMyReviews({ page, size } = {}) {
  return http.get('/members/me/reviews', { params: { page, size } })
}
