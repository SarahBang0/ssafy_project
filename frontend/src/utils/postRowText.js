// 게시판 글 한 줄의 글자 (순수 함수). 게시판 목록(FR-BOARD-02.4)과 공고 상세의 관련 게시물(FR-BID-04.2)이 같이 쓴다.
import { POST_CATEGORIES } from '@/utils/postCategories'

// 글쓴이가 탈퇴했을 때 보일 이름 (D-80)
export const WITHDRAWN_NAME = '탈퇴한 회원'

/**
 * 분류 값의 이름.
 * @param {string|null|undefined} category 서버 분류 값 (QUESTION · INFO · BID_REVIEW · FREE)
 * @returns {string} 예: 「질문」, 모르는 값은 ''
 */
export function postCategoryLabel(category) {
  return POST_CATEGORIES.find((item) => item.value === category)?.label ?? ''
}

/**
 * 글쓴이 이름. 탈퇴한 회원이면 「탈퇴한 회원」.
 * @param {{ companyName: string|null, withdrawn: boolean }} author 07 「글 목록」 한 줄의 author
 * @returns {string|null}
 */
export function postAuthorName(author) {
  return author?.withdrawn ? WITHDRAWN_NAME : (author?.companyName ?? null)
}
