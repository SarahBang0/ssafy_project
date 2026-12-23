// FR-BOARD-02.4·02.5 게시판 목록 주소 쿼리 ↔ 목록 조건 (순수 함수).
// 쪽 번호·검색어 규칙은 공고 검색과 같다 (쪽: 숫자만 1~2147483647 아니면 1, 검색어: trim 뒤 비었거나 100자 초과면 없음).
// 정렬(FR-BOARD-02.11)은 sort=oldest(오래된순)만 쓰고, 그 밖의 값은 없는 것(최신순)으로 본다.
// 분류는 POST_CATEGORIES 값과 정확히 같을 때만 쓴다. 모르는 키는 읽지 않는다.
import { categoryFromQuery } from '@/utils/postCategories'
import { firstValue, parsePage, parseText } from '@/utils/searchQuery'

/**
 * @param {Record<string, string | null | (string | null)[]>} query vue-router 쿼리 모양
 * @returns {{ page: number, category: string | undefined, keyword: string | undefined, sort: 'oldest' | undefined }} 목록 조건 (없는 칸은 undefined)
 */
export function parsePostsQuery(query) {
  return {
    page: parsePage(firstValue(query, 'page')),
    category: categoryFromQuery(query.category) ?? undefined,
    keyword: parseText(firstValue(query, 'keyword')),
    sort: query.sort === 'oldest' ? 'oldest' : undefined,
  }
}

/**
 * 목록 조건 → 주소 쿼리 (값은 모두 글자, 없는 값과 1쪽은 뺀다). 받은 조건은 다시 검사하지 않는다.
 * @param {{ page?: number, category?: string, keyword?: string, sort?: string }} condition
 */
export function toPostsQuery({ page, category, keyword, sort }) {
  const query = {}
  if (category) query.category = category
  if (keyword) query.keyword = keyword
  if (sort) query.sort = sort
  if (page && page !== 1) query.page = String(page)
  return query
}
