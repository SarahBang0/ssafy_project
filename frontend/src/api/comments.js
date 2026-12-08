import http from './http'

// 댓글 API (FR-BOARD-04.8, 04.9, 04.10, 04.11)
// FR-BOARD-04.8 글 하나의 댓글을 받는다. 로그인하지 않아도 되고, 로그인했으면 mine이 맞게 온다 (Access는 인터셉터가 붙인다).
// FR-BOARD-04.9 page(2 이상)를 주면 ?page=n으로 그 쪽을 받고, 없으면 1쪽을 쿼리 없이 받는다.
// 인자: postId (글 번호), page (선택, 쪽 번호).
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「댓글 목록」 items·page·size·totalCount·commentCount,
// items[]는 commentId·parentId·content·author·mine·deleted·createdAt·updatedAt·replies[]),
// 오류는 ApiError (없는 글 404 POST_NOT_FOUND, 번호가 틀리면 400 INVALID_INPUT).
export function getComments(postId, page) {
  const url = `/posts/${postId}/comments`
  return page ? http.get(url, { params: { page } }) : http.get(url)
}

// FR-BOARD-04.10 댓글을 쓴다 (Access 필요, 인터셉터가 붙인다). 보내는 것은 content 하나다.
// 인자: postId (글 번호), { content (최대 500자), parentId (선택) }.
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「댓글 쓰기」 201, 새 댓글 한 줄: commentId·parentId·content·author·mine·deleted·createdAt·updatedAt),
// 오류는 ApiError (없는 글 404 POST_NOT_FOUND, 입력 규칙 위반 400 INVALID_INPUT, 로그인 안 함·만료 401 UNAUTHORIZED).
// FR-BOARD-04.11 답글이면 부모 댓글 번호 parentId(숫자)를 함께 보낸다. null·undefined면 키 없이 { content }만 보낸다 (최상위).
// 답글 오류는 위에 더해 404 COMMENT_NOT_FOUND (부모 댓글이 그사이 지워짐).
export function createComment(postId, { content, parentId }) {
  const body = parentId === undefined || parentId === null ? { content } : { content, parentId }
  return http.post(`/posts/${postId}/comments`, body)
}

// FR-BOARD-04.12 내 댓글을 고친다 (Access 필요). 보내는 것은 content 하나다.
// 돌려주는 값: 고친 댓글 한 줄 (07 「댓글 고치기」, replies 없음).
// 오류는 ApiError (없는·지운 댓글 404 COMMENT_NOT_FOUND, 남의 댓글 403 FORBIDDEN, 입력 400 INVALID_INPUT, 401).
export function updateComment(commentId, { content }) {
  return http.put(`/comments/${commentId}`, { content })
}

// FR-BOARD-04.13 내 댓글을 지운다 (Access 필요). 돌려주는 data는 null이다.
// 오류는 ApiError (없는·지운 댓글 404 COMMENT_NOT_FOUND, 남의 댓글 403 FORBIDDEN, 401).
export function deleteComment(commentId) {
  return http.delete(`/comments/${commentId}`)
}
