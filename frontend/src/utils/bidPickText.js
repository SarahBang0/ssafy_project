// FR-BOARD-03.4 글쓰기 · 고치기 「관련 공고」의 줄 글자 (순수 함수).
// 금액 · 마감 글자는 공고 목록과 같은 formatPrice · formatDeadline이고, 없는 값은 칸을 빼서 구분점도 남지 않게 한다.
import { formatDday, formatDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'

// formatPrice가 금액이 없을 때 돌려주는 글자. 이 줄에서는 이 글자 대신 칸을 뺀다
const PRICE_UNKNOWN = '금액 미공개'

/**
 * 공고 한 줄의 「수요기관 · 금액 · 마감」 칸들. 없는 값은 빠진다.
 * @param {object} bid 07 BidSummary 모양 (demandAgencyName · estimatedPrice · budgetAmount · closeAt)
 * @param {Date} now 현재 시각 (마감 글자의 연도 표시용)
 * @param {{ price?: boolean }} [options] price가 false면 금액 칸을 넣지 않는다 (고른 공고 줄)
 * @returns {string[]} 예: ['서울특별시교육청', '추정가격 1억 2,000만원', '마감 12/05 (토) 18:00']
 */
export function bidLineParts(bid, now, { price = true } = {}) {
  if (!bid) return []
  const priceText = price ? formatPrice(bid.estimatedPrice, bid.budgetAmount) : null
  return [
    bid.demandAgencyName || null,
    priceText === PRICE_UNKNOWN ? null : priceText,
    bid.closeAt ? formatDeadline(bid.closeAt, now) : null,
  ].filter(Boolean)
}

/**
 * 마감이 지난 공고인지 (공고 목록과 같은 formatDday로 판단한다).
 * @param {string|null} closeAt 마감 일시(ISO 8601)
 * @param {Date} now 현재 시각
 * @returns {boolean} 마감이 지났으면 true, 마감이 없으면 false
 */
export function isClosedBid(closeAt, now) {
  return formatDday(closeAt ?? null, now) === '마감'
}
