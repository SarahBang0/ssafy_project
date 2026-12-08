// FR-BOARD-01.6 게시판 분류 값 ↔ 이름. 틀(LNB·위쪽 탭)이 쓰고, 목록(02.4)·글 보기(01.7)·글쓰기(01.9)도 이 상수를 쓴다.
// FR-BOARD-01.13: 네 값과 순서는 서버 01.12와 같다. 옛 값 BID_TALK은 없다 (주소에 오면 「전체」).
export const POST_CATEGORIES = [
  { value: 'QUESTION', label: '질문' },
  { value: 'INFO', label: '정보 공유' },
  { value: 'BID_REVIEW', label: '입찰 후기' },
  { value: 'FREE', label: '자유' },
]

// 주소의 category 값을 분류 값으로 바꾼다. 틀린 값·빈 값·소문자·반복 값은 null(= 전체)이다.
export function categoryFromQuery(raw) {
  return POST_CATEGORIES.some((category) => category.value === raw) ? raw : null
}
