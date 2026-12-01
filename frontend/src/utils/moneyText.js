// FR-BID-01.7·FR-BID-03.6 금액 글자 (순수 함수)

// 천 단위 쉼표용 포매터. 모듈에서 한 번만 만들어 재사용한다.
const numberFormat = new Intl.NumberFormat('ko-KR')

// 금액이 있는 값인지 본다: 숫자이고 1 초과여야 한다 (null·undefined·0·1·숫자 아님은 없음).
function hasAmount(value) {
  return Number.isFinite(value) && value > 1
}

/**
 * 추정가격 → 배정예산 → 「금액 미공개」 중 고르고 이름을 붙인다.
 * @param {number|null} estimatedPrice 추정가격(원)
 * @param {number|null} budgetAmount 배정예산(원)
 * @returns {string} 예: 「추정가격 1억 2,000만원」
 */
export function formatPrice(estimatedPrice, budgetAmount) {
  if (hasAmount(estimatedPrice)) return `추정가격 ${formatWon(estimatedPrice)}`
  if (hasAmount(budgetAmount)) return `배정예산 ${formatWon(budgetAmount)}`
  return '금액 미공개'
}

/**
 * 억·만 단위로 줄인 금액 글자를 만든다 (만원 아래는 버리고, 1만원 미만은 원 단위).
 * @param {number} amount 금액(원)
 * @returns {string} 예: 「1억 2,345만원」
 */
export function formatWon(amount) {
  const eok = Math.floor(amount / 1e8)
  const man = Math.floor((amount % 1e8) / 1e4)
  if (eok > 0 && man > 0) return `${numberFormat.format(eok)}억 ${numberFormat.format(man)}만원`
  if (eok > 0) return `${numberFormat.format(eok)}억원`
  if (man > 0) return `${numberFormat.format(man)}만원`
  return `${numberFormat.format(amount)}원`
}

/**
 * 금액 하나를 억·만 단위 글자로, 없으면 「미공개」로 만든다.
 * @param {number|null} amount 금액(원)
 * @returns {string} 예: 「1억 2,000만원」, 금액이 없으면 「미공개」
 */
export function formatAmount(amount) {
  return hasAmount(amount) ? formatWon(amount) : '미공개'
}
