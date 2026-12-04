import http from './http'

// 게시글 API (FR-BOARD-02.4)
// 글 목록 한 쪽을 받는다. 받은 조건은 다시 거르지 않고 그대로 쿼리로 보낸다 (정리는 utils/postsQuery.js).
// 인자: params { page }. 분류·검색어는 FR-BOARD-02.5가 더한다.
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「글 목록」 items·page·size·totalCount), 오류는 ApiError.
export function getPosts(params) {
  return http.get('/posts', { params })
}

// FR-BOARD-01.7 글 하나를 받는다. 로그인하지 않아도 되고, 로그인했으면 mine이 맞게 온다 (Access는 인터셉터가 붙인다).
// 인자: postId (주소의 숫자 글 번호).
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「글 보기」 postId·category·title·content·author·mine·createdAt·updatedAt),
// 오류는 ApiError (없는 글 404 POST_NOT_FOUND, 번호가 틀리면 400 INVALID_INPUT).
export function getPost(postId) {
  return http.get(`/posts/${postId}`)
}
