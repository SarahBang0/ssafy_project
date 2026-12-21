// FR-USER-04.7 키워드·예산 검사 (순수 함수).
// 키워드 정리·거절 판단과 예산 칸 읽기를 한곳에 모은다. 서버 정리(ConditionTextCleaner)와 같은 결과여야 한다.
import { formatWon } from './moneyText.js'
import { parsePrice } from './searchQuery.js'

const KEYWORD_MAX_LENGTH = 50
const KEYWORD_MAX_COUNT = 20
const KIND_LABEL = { include: '관심', exclude: '제외' }

const DUPLICATE_ERROR = '이미 넣은 키워드입니다'
const OVERLAP_ERROR = '같은 키워드를 관심과 제외에 둘 다 넣을 수 없습니다'
const PRICE_FORMAT_ERROR = '숫자만 입력해 주십시오'
const PRICE_RANGE_ERROR = '최소 금액이 최대 금액보다 큽니다'

// FR-BID-01.64 4-1: 맞춤 조건을 저장했을 때 토스트 문구 (맞춤 조건 화면 · 「조건 바꾸기」 박스가 같이 쓴다)
export const CONDITIONS_SAVED_TOAST = '맞춤 조건이 저장되었습니다'

// 칸 글자 → 문자열 (없음·null은 빈 글자)
const text = (value) => String(value ?? '')

// 공백만이면 비었다고 본다 (예산 칸)
const isBlank = (value) => value.trim() === ''

// 서버(Java Character.isWhitespace)가 공백으로 보는 글자인지 코드포인트로 판정한다.
// NBSP(0xA0)·0x2007·0x202F·0x85·0xFEFF는 글자다. JS trim()·\s와 범위가 달라 쓰지 않는다.
function isServerBlank(code) {
  return (
    (code >= 0x9 && code <= 0xd) ||
    (code >= 0x1c && code <= 0x20) ||
    code === 0x1680 ||
    (code >= 0x2000 && code <= 0x2006) ||
    (code >= 0x2008 && code <= 0x200a) ||
    code === 0x2028 ||
    code === 0x2029 ||
    code === 0x205f ||
    code === 0x3000
  )
}

/**
 * 앞뒤 서버 공백을 지우고, 안쪽에 이어진 서버 공백은 일반 공백 한 칸으로 바꾼다.
 * @param {string} value 칸에 적힌 글자
 * @returns {string} 정리한 키워드 (정리 뒤 비면 빈 글자)
 */
export function normalizeKeyword(value) {
  const words = []
  let word = ''
  for (const char of text(value)) {
    if (isServerBlank(char.codePointAt(0))) {
      if (word !== '') words.push(word)
      word = ''
    } else {
      word += char
    }
  }
  if (word !== '') words.push(word)
  return words.join(' ')
}

// 같은 키워드인지 본다 (대소문자 무시)
const hasSame = (list, value) => list.some((item) => item.toLowerCase() === value.toLowerCase())

/**
 * 키워드 하나를 더할지 판단한다. 거절은 길이 → 같은 칸 중복 → 다른 칸 겹침 → 개수 순서의 첫 하나.
 * @param {string} value 칸에 적힌 글자
 * @param {string[]} sameList 같은 칸에 이미 있는 키워드
 * @param {string[]} otherList 다른 칸에 이미 있는 키워드
 * @param {'include'|'exclude'} kind 넣으려는 칸
 * @returns {{ action: 'ignore' } | { action: 'add', value: string } | { action: 'reject', message: string }}
 */
export function judgeKeyword(value, sameList, otherList, kind) {
  const keyword = normalizeKeyword(value)
  if (keyword === '') return { action: 'ignore' }

  const label = KIND_LABEL[kind]
  if ([...keyword].length > KEYWORD_MAX_LENGTH) {
    return {
      action: 'reject',
      message: `${label} 키워드는 한 개에 ${KEYWORD_MAX_LENGTH}자까지 넣을 수 있습니다`,
    }
  }
  if (hasSame(sameList, keyword)) return { action: 'reject', message: DUPLICATE_ERROR }
  if (hasSame(otherList, keyword)) return { action: 'reject', message: OVERLAP_ERROR }
  if (sameList.length >= KEYWORD_MAX_COUNT) {
    return {
      action: 'reject',
      message: `${label} 키워드는 ${KEYWORD_MAX_COUNT}개까지 넣을 수 있습니다`,
    }
  }
  return { action: 'add', value: keyword }
}

/**
 * 칸에 정리하면 남는 글자가 있는지 본다 (더하지 않은 글자가 있는 채 저장하는 것을 막는 데 쓴다).
 * @param {string} value 칸에 적힌 글자
 * @returns {boolean}
 */
export function hasLeftover(value) {
  return normalizeKeyword(value) !== ''
}

// 예산 칸 글자 → 숫자. 빈 칸·읽지 못함은 null (읽지 못한 것은 호출하는 쪽이 따로 가려낸다)
const readAmount = (value) => (isBlank(value) ? null : (parsePrice(value) ?? null))

/**
 * 최소·최대 예산 칸을 읽는다.
 * @param {string} minText 최소 칸 글자
 * @param {string} maxText 최대 칸 글자
 * @returns {{ budgetMin: number|null, budgetMax: number|null, errors: object }}
 *   errors는 걸린 키만 둔다: budgetMin·budgetMax(형식), range(최소>최대)
 */
export function readBudget(minText, maxText) {
  const minValue = text(minText)
  const maxValue = text(maxText)
  const budgetMin = readAmount(minValue)
  const budgetMax = readAmount(maxValue)

  const errors = {}
  if (!isBlank(minValue) && budgetMin === null) errors.budgetMin = PRICE_FORMAT_ERROR
  if (!isBlank(maxValue) && budgetMax === null) errors.budgetMax = PRICE_FORMAT_ERROR
  if (budgetMin !== null && budgetMax !== null && budgetMin > budgetMax) {
    errors.range = PRICE_RANGE_ERROR
  }
  return { budgetMin, budgetMax, errors }
}

/**
 * 예산 칸 글자를 읽어 억·만 단위 읽기 도움 글자로 만든다.
 * @param {string} value 칸에 적힌 글자
 * @returns {string} 예: 「5,000만원」, 빈 칸·읽지 못하면 빈 글자
 */
export function budgetHint(value) {
  const amount = readAmount(text(value))
  return amount === null ? '' : formatWon(amount)
}
