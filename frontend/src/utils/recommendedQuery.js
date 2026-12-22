// FR-MATCH-01.11 맞춤 주소 쿼리 함수 (순수 함수, 정한 것 20·25번).
// 맞춤 공고·사전규격 화면의 주소 쿼리를 읽고 만들고, 저장된 조건이 비었는지 판정한다.
// Vue·라우터·API에 기대지 않는다. size·모르는 키는 읽지 않는다.
// 검색(searchQuery.js)과 기본 정렬이 달라(score) parseSearchQuery를 쓰지 않고, page 규칙만 같게 따로 둔다.

const MAX_PAGE = 2147483647 // 서버 Integer 최대
const SORTS = ['score', 'closeAt', 'price']
// 사전규격은 latest가 더 있다 (FR-BID-01.66 15번)
const PRE_SPEC_SORTS = ['score', 'latest', 'closeAt', 'price']

// 같은 키가 여러 번이면 첫 값만 본다. 값이 null(`?sort`)이거나 키가 없으면 undefined.
function firstValue(query, key) {
  const value = Array.isArray(query[key]) ? query[key][0] : query[key]
  return value ?? undefined
}

// 정확히 sorts에 있는 값일 때만 그 값, 아니면 score
function parseSort(value, sorts) {
  return sorts.includes(value) ? value : 'score'
}

// 숫자만(부호·공백 없이) 1~MAX_PAGE이면 그 수, 아니면 1
function parsePage(value) {
  if (value === undefined || !/^[0-9]+$/.test(value)) return 1
  const page = Number(value)
  return page >= 1 && page <= MAX_PAGE ? page : 1
}

/**
 * 맞춤 공고 주소 쿼리 → { sort, page } (그대로 요청 파라미터로 쓴다)
 * @param {Record<string, string | null | (string | null)[]>} query vue-router 쿼리 모양
 */
export function parseRecommendedQuery(query) {
  return {
    sort: parseSort(firstValue(query, 'sort'), SORTS),
    page: parsePage(firstValue(query, 'page')),
  }
}

/**
 * 맞춤 사전규격 주소 쿼리 → { sort, page } (그대로 요청 파라미터로 쓴다)
 * @param {Record<string, string | null | (string | null)[]>} query vue-router 쿼리 모양
 */
export function parseRecommendedPreSpecQuery(query) {
  return {
    sort: parseSort(firstValue(query, 'sort'), PRE_SPEC_SORTS),
    page: parsePage(firstValue(query, 'page')),
  }
}

/**
 * { sort, page } → 주소 쿼리 (값은 글자, sort score·page 1은 생략). 사전규격도 같이 쓴다.
 * @param {{ sort?: string, page?: number }} condition
 */
export function toRecommendedQuery({ sort, page }) {
  return {
    ...(sort !== undefined && sort !== 'score' && { sort }),
    ...(page !== undefined && page !== 1 && { page: String(page) }),
  }
}

/**
 * 저장한 조건이 전부 비었는지 판정한다 (예산 0은 값이다)
 * @param {object} conditions getConditions 응답 6키
 */
export function isEmptyConditions(conditions) {
  const { includeKeywords, excludeKeywords, budgetMin, budgetMax, categories, negotiationOnly } =
    conditions
  return (
    includeKeywords.length === 0 &&
    excludeKeywords.length === 0 &&
    categories.length === 0 &&
    budgetMin === null &&
    budgetMax === null &&
    negotiationOnly === false
  )
}
