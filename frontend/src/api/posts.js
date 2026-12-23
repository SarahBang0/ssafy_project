import http from './http'

// 게시글 API (FR-BOARD-02.4)
// 글 목록 한 쪽을 받는다. 받은 조건은 다시 거르지 않고 그대로 쿼리로 보낸다 (정리는 utils/postsQuery.js).
// 인자: params { page, category?, keyword?, sort? }. 없는 값은 키 자체를 보내지 않는다 (FR-BOARD-02.5).
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「글 목록」 items·page·size·totalCount), 오류는 ApiError.
export function getPosts(params) {
  return http.get('/posts', { params })
}

// FR-BOARD-01.7 글 하나를 받는다. 로그인하지 않아도 되고, 로그인했으면 mine이 맞게 온다 (Access는 인터셉터가 붙인다).
// 인자: postId (주소의 숫자 글 번호).
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「글 보기」 postId·category·title·content·author·mine·createdAt·updatedAt),
// 오류는 ApiError (없는 글 404 POST_NOT_FOUND, 번호가 틀리면 400 INVALID_INPUT).
// FR-BOARD-03.5: data.bid(연결된 공고 카드, 없으면 null)를 글 보기 화면이 카드로 그린다 (BOARD.md FR-BOARD-03 정한 것 7번).
// 서버 FR-BOARD-03.2(#1083, PR #1113)가 develop에 들어와 실제 응답으로 bid 키 · 카드 칸을 확인했다 (2026-12-09).
export function getPost(postId) {
  return http.get(`/posts/${postId}`)
}

// FR-BOARD-01.9 글을 쓴다. 로그인이 필요하다 (Access는 인터셉터가 붙인다).
// 인자: { category, title, content, bidNo }. 이 네 칸만 보내고, 제목은 입력 그대로다 (앞뒤 공백은 서버가 뺀다).
// FR-BOARD-03.4: bidNo(관련 공고번호)는 늘 담는다. 없거나 undefined면 null (BOARD.md FR-BOARD-03 정한 것 4 · 6번).
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「글 쓰기」 201, 「글 보기」와 같은 모양, postId로 그 글로 간다),
// 오류는 ApiError (입력 400 INVALID_INPUT, 없는 공고 404 BID_NOT_FOUND, Access 없음·탈퇴한 회원 401).
// 서버 FR-BOARD-03.1(#1082, PR #1091)이 develop에 들어와 실제 서버로 bidNo(연결 · null · 없는 공고 404)를 확인했다 (2026-12-09).
export function createPost({ category, title, content, bidNo }) {
  return http.post('/posts', { category, title, content, bidNo: bidNo ?? null })
}

// FR-BOARD-01.10 글을 고친다. 로그인이 필요하다 (Access는 인터셉터가 붙인다).
// 인자: postId (주소의 숫자 글 번호), { category, title, content, bidNo }. 이 네 칸만 보내고, 값이 그대로여도 보낸다.
// FR-BOARD-03.4: bidNo는 늘 담는다. 없으면 null이고 서버는 공고를 뺀다 (BOARD.md FR-BOARD-03 정한 것 6번).
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「글 고치기」 200, 「글 보기」와 같은 모양),
// 오류는 ApiError (남의 글 403 FORBIDDEN, 없는 글 404 POST_NOT_FOUND, 없는 공고 404 BID_NOT_FOUND, 입력 400 INVALID_INPUT, Access 없음 401).
// 서버 FR-BOARD-03.3(#1084, PR #1115)이 develop에 들어와 실제 서버로 bidNo(바꾸기 · null로 빼기 · 없는 공고 404)를 확인했다 (2026-12-09).
export function updatePost(postId, { category, title, content, bidNo }) {
  return http.put(`/posts/${postId}`, { category, title, content, bidNo: bidNo ?? null })
}

// FR-BOARD-01.11 글을 지운다. 글쓴이 본인만 된다 (Access는 인터셉터가 붙인다).
// 인자: postId (글 번호).
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「글 지우기」 200, data는 null),
// 오류는 ApiError (없는 글·이미 지운 글 404 POST_NOT_FOUND, 남의 글 403 FORBIDDEN, 번호 400 INVALID_INPUT, Access 없음 401 UNAUTHORIZED).
export function deletePost(postId) {
  return http.delete(`/posts/${postId}`)
}
