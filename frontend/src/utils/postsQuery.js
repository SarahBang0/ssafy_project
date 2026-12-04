// FR-BOARD-02.4 게시판 목록 주소 쿼리 → 목록 조건 (순수 함수).
// 쪽 번호 규칙은 공고 검색과 같다 (숫자만 1~2147483647, 아니면 1). 모르는 키는 읽지 않는다.
// 분류·검색어는 FR-BOARD-02.5가 더한다.
import { firstValue, parsePage } from '@/utils/searchQuery'

/**
 * @param {Record<string, string | null | (string | null)[]>} query vue-router 쿼리 모양
 * @returns {{ page: number }} 목록 조건
 */
export function parsePostsQuery(query) {
  return { page: parsePage(firstValue(query, 'page')) }
}
