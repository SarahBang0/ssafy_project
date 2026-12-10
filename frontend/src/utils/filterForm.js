// FR-BID-02.12 필터 패널 칸 글자 → 읽은 값·칸별 오류·적용 가능 여부 (순수 함수).
// 패널은 이 결과를 그리기만 한다. 값이 없는 칸은 키 자체를 두지 않는다 (02.8 출력과 같은 방식).
import { parsePrice } from './searchQuery.js'

// FR-BID-02.24: 하십시오체 (디자인 시안 v2 문구 규칙)
const PRICE_FORMAT_ERROR = '숫자만 입력하십시오'
const PRICE_RANGE_ERROR = '최소 금액이 최대 금액보다 큽니다'
const DATE_RANGE_ERROR = '시작일이 종료일보다 늦습니다'

// 칸 글자 → 문자열 (없음·null은 빈 글자)
const text = (value) => String(value ?? '')

// 공백만이면 비었다고 본다 (예산 칸)
const isBlank = (value) => value.trim() === ''

// 값이 있는 칸만 모은다
function withoutEmpty(fields) {
  return Object.fromEntries(Object.entries(fields).filter(([, value]) => value !== undefined))
}

/**
 * @param {{ agency?: string, minPrice?: string, maxPrice?: string, closeFrom?: string,
 *   closeTo?: string, category?: string }} form 칸에 적힌 글자
 * @returns {{ values: object, errors: object, canApply: boolean }}
 *   errors는 오류가 있는 칸만 키를 둔다: minPrice·maxPrice(형식), price(최소>최대, 예산 칸 아래), closeDate(시작>끝, 마감일 칸 아래)
 */
export function readFilterForm(form) {
  const agency = text(form.agency).trim()
  const minText = text(form.minPrice)
  const maxText = text(form.maxPrice)
  const closeFrom = text(form.closeFrom)
  const closeTo = text(form.closeTo)
  const category = text(form.category)

  const minPrice = isBlank(minText) ? undefined : parsePrice(minText)
  const maxPrice = isBlank(maxText) ? undefined : parsePrice(maxText)

  const errors = {}
  if (!isBlank(minText) && minPrice === undefined) errors.minPrice = PRICE_FORMAT_ERROR
  if (!isBlank(maxText) && maxPrice === undefined) errors.maxPrice = PRICE_FORMAT_ERROR
  if (minPrice !== undefined && maxPrice !== undefined && minPrice > maxPrice) {
    errors.price = PRICE_RANGE_ERROR
  }
  // YYYY-MM-DD 문자열은 글자 순서가 날짜 순서와 같다
  if (closeFrom !== '' && closeTo !== '' && closeFrom > closeTo) errors.closeDate = DATE_RANGE_ERROR

  return {
    values: withoutEmpty({
      agency: agency === '' ? undefined : agency,
      minPrice,
      maxPrice,
      closeFrom: closeFrom === '' ? undefined : closeFrom,
      closeTo: closeTo === '' ? undefined : closeTo,
      category: category === '' ? undefined : category,
    }),
    errors,
    canApply: Object.keys(errors).length === 0,
  }
}
