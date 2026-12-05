// FR-BOARD-01.6 게시판 분류 값 ↔ 이름. 틀(LNB·위쪽 탭)이 쓰고, 목록(02.4)·글 보기(01.7)도 이 상수를 쓴다.
export const POST_CATEGORIES = [
  { value: 'FREE', label: '자유' },
  { value: 'QUESTION', label: '질문' },
  { value: 'BID_TALK', label: '공고 이야기' },
]

// 주소의 category 값을 분류 값으로 바꾼다. 틀린 값·빈 값·소문자·반복 값은 null(= 전체)이다.
export function categoryFromQuery(raw) {
  return POST_CATEGORIES.some((category) => category.value === raw) ? raw : null
}
