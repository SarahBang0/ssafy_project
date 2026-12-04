import http from './http'

// 게시글 API (FR-BOARD-02.4)
// 글 목록 한 쪽을 받는다. 받은 조건은 다시 거르지 않고 그대로 쿼리로 보낸다 (정리는 utils/postsQuery.js).
// 인자: params { page }. 분류·검색어는 FR-BOARD-02.5가 더한다.
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「글 목록」 items·page·size·totalCount), 오류는 ApiError.
export function getPosts(params) {
  return http.get('/posts', { params })
}
