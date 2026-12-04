import http from './http'

// 댓글 API (FR-BOARD-04.8)
// FR-BOARD-04.8 글 하나의 댓글을 1쪽(page 없이) 한 번 받는다. 로그인하지 않아도 되고, 로그인했으면 mine이 맞게 온다 (Access는 인터셉터가 붙인다).
// 인자: postId (글 번호).
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「댓글 목록」 items·page·size·totalCount·commentCount,
// items[]는 commentId·parentId·content·author·mine·deleted·createdAt·updatedAt·replies[]),
// 오류는 ApiError (없는 글 404 POST_NOT_FOUND, 번호가 틀리면 400 INVALID_INPUT).
export function getComments(postId) {
  return http.get(`/posts/${postId}/comments`)
}
