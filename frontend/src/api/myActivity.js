// TODO(API): 아래는 서버에 아직 없는 API라 목 데이터를 돌려준다. 생기면 http 호출로 바꾸고 mock 표시를 지운다.
//   GET /api/members/me/posts     내가 쓴 글   (FR-MYPAGE-02.1)
//   GET /api/members/me/comments  내가 쓴 댓글 (FR-MYPAGE-02.2)
//   GET /api/members/me/reviews   내가 쓴 리뷰 (FR-MYPAGE-02.3)
// 모양은 07 「내가 쓴 글·댓글·리뷰 목록」: 요청 ?page=&size=, 응답 { items, page, size, totalCount }.
import { MOCK_MY_COMMENTS, MOCK_MY_POSTS, MOCK_MY_REVIEWS } from './mocks/myActivity'

// page(1부터)·size로 잘라 07 모양으로 돌려준다. 끝을 넘은 쪽은 빈 items이고 totalCount는 전체 수 그대로다.
async function pageOf(rows, { page = 1, size = 20 } = {}) {
  const start = (page - 1) * size
  return {
    items: structuredClone(rows.slice(start, start + size)),
    page,
    size,
    totalCount: rows.length,
  }
}

export function getMyPosts(params) {
  return pageOf(MOCK_MY_POSTS, params)
}

export function getMyComments(params) {
  return pageOf(MOCK_MY_COMMENTS, params)
}

export function getMyReviews(params) {
  return pageOf(MOCK_MY_REVIEWS, params)
}
