// FR-BID-02.8 주소 쿼리 → 검색 조건 (순수 함수).
// vue-router 쿼리를 읽어 정리된 검색 조건 하나로 돌려준다. 라우터·화면에 기대지 않는다.
// 값이 없는 칸은 키 자체를 두지 않는다. size·모르는 키는 읽지 않는다.

const MAX_TEXT_LENGTH = 100 // 서버 length()와 같게 UTF-16으로 센다
const MAX_PAGE = 2147483647 // 서버 Integer 최대
const SORTS = ['latest', 'closeAt', 'price']
const DATE_FORMAT = /^\d{4}-\d{2}-\d{2}$/

// 같은 키가 여러 번이면 첫 값만 본다. 값이 null(`?keyword`)이거나 키가 없으면 undefined.
export function firstValue(query, key) {
  const value = Array.isArray(query[key]) ? query[key][0] : query[key]
  return value ?? undefined
}

// 앞뒤 공백을 지운 뒤 비었거나 100자를 넘으면 없음 (게시판 목록 FR-BOARD-02.5도 같은 규칙을 쓴다)
export function parseText(value) {
  if (value === undefined) return undefined
  const text = value.trim()
  return text === '' || text.length > MAX_TEXT_LENGTH ? undefined : text
}

// 숫자만(부호·공백 없이) 1~MAX_PAGE이면 그 수, 아니면 1
export function parsePage(value) {
  if (value === undefined || !/^[0-9]+$/.test(value)) return 1
  const page = Number(value)
  return page >= 1 && page <= MAX_PAGE ? page : 1
}

function parseSort(value) {
  return SORTS.includes(value) ? value : 'latest'
}

// 쉼표·공백을 지운 뒤 숫자만이고 안전한 정수이면 그 수, 아니면 없음 (필터 패널 칸 검증도 같이 쓴다)
export function parsePrice(value) {
  if (value === undefined) return undefined
  const digits = value.replace(/[,\s]/g, '')
  if (!/^[0-9]+$/.test(digits)) return undefined
  const price = Number(digits)
  return Number.isSafeInteger(price) ? price : undefined
}

// YYYY-MM-DD 형식이고 실제 달력에 있는 날짜(윤년 포함)이면 그대로, 아니면 없음.
// 시간대·Date 파싱에 기대지 않고 연·월·일 숫자로만 계산한다.
function parseDate(value) {
  if (value === undefined || !DATE_FORMAT.test(value)) return undefined
  const [year, month, day] = value.split('-').map(Number)
  return month >= 1 && month <= 12 && day >= 1 && day <= daysInMonth(year, month)
    ? value
    : undefined
}

function daysInMonth(year, month) {
  if (month === 2) return isLeapYear(year) ? 29 : 28
  return [4, 6, 9, 11].includes(month) ? 30 : 31
}

function isLeapYear(year) {
  return (year % 4 === 0 && year % 100 !== 0) || year % 400 === 0
}

// 정확히 'true'일 때만 켜짐
function parseToggle(value) {
  return value === 'true'
}

// 값이 있는 칸만 모은다 (undefined는 키를 두지 않는다)
function withoutEmpty(fields) {
  return Object.fromEntries(Object.entries(fields).filter(([, value]) => value !== undefined))
}

// 앞이 뒤보다 크면 둘 다 없음. 한쪽이 없으면 그대로 둔다. (YYYY-MM-DD 문자열도 비교 가능)
function dropIfReversed(from, to) {
  return from !== undefined && to !== undefined && from > to ? [undefined, undefined] : [from, to]
}

/**
 * @param {Record<string, string | null | (string | null)[]>} query vue-router 쿼리 모양
 * @returns 검색 조건 (page·sort·negotiation·includeClosed는 늘 있고, 나머지는 값이 있을 때만 있다)
 */
export function parseSearchQuery(query) {
  const [minPrice, maxPrice] = dropIfReversed(
    parsePrice(firstValue(query, 'minPrice')),
    parsePrice(firstValue(query, 'maxPrice')),
  )
  const [closeFrom, closeTo] = dropIfReversed(
    parseDate(firstValue(query, 'closeFrom')),
    parseDate(firstValue(query, 'closeTo')),
  )

  return {
    page: parsePage(firstValue(query, 'page')),
    sort: parseSort(firstValue(query, 'sort')),
    negotiation: parseToggle(firstValue(query, 'negotiation')),
    includeClosed: parseToggle(firstValue(query, 'includeClosed')),
    ...withoutEmpty({
      keyword: parseText(firstValue(query, 'keyword')),
      agency: parseText(firstValue(query, 'agency')),
      agencyCode: parseText(firstValue(query, 'agencyCode')), // BUG-1395 기관 상세에서 오는 수요기관 코드
      category: parseText(firstValue(query, 'category')),
      minPrice,
      maxPrice,
      closeFrom,
      closeTo,
    }),
  }
}

// FR-BID-02.9 검색 조건 → 주소 쿼리·요청 파라미터 (순수 함수).
// 받은 조건은 다시 검사하지 않는다 (정리는 02.8·패널 검증·검색창). size·모르는 키는 쓰지 않는다.

// 07 쿼리 순서. 두 함수의 출력 키 순서가 이 배열을 따른다.
const QUERY_KEYS = [
  'keyword',
  'agency',
  'agencyCode',
  'minPrice',
  'maxPrice',
  'closeFrom',
  'closeTo',
  'category',
  'negotiation',
  'includeClosed',
  'sort',
  'page',
]

// 빈 글자·undefined·null·false는 값 없음. 예산 0은 값이다.
function hasValue(value) {
  return value !== undefined && value !== null && value !== '' && value !== false
}

// 07 순서로 값이 있는 칸만 [키, 값] 쌍으로 모은다
function valueEntries(condition) {
  return QUERY_KEYS.filter((key) => hasValue(condition[key])).map((key) => [key, condition[key]])
}

// 주소에서는 기본값(page 1, sort latest)을 생략한다
function isDefaultInQuery(key, value) {
  return (key === 'page' && value === 1) || (key === 'sort' && value === 'latest')
}

/**
 * 검색 조건 → 주소 쿼리 (값은 모두 글자, page 1·sort latest는 생략)
 * @param {object} condition 02.8 출력 모양의 검색 조건
 */
export function toSearchQuery(condition) {
  return Object.fromEntries(
    valueEntries(condition)
      .filter(([key, value]) => !isDefaultInQuery(key, value))
      .map(([key, value]) => [key, String(value)]),
  )
}

/**
 * 검색 조건 → 요청 파라미터 (값은 원래 타입, sort·page는 늘 담음)
 * @param {object} condition 02.8 출력 모양의 검색 조건
 */
export function toSearchParams(condition) {
  return Object.fromEntries(
    valueEntries({
      ...condition,
      sort: condition.sort ?? 'latest',
      page: condition.page ?? 1,
    }),
  )
}
