// FR-BID-03.24 공고 칩 이름 (순수 함수). 공고 상세 머리 · 공고 줄(BidRow) · 홈 카드(BidCard)가 같은 이름을 쓴다.
// 공고 종류(나라장터 ntceKindNm) → 칩 이름. 등록공고는 칩이 없고(null), 표에 없는 값은 그대로 보인다.
// (FR-BID-03.19 이름 바꾸기 · 12/10 예진 결정 4의 「변경공고 배지 없음」을 03.24에서 「변경된 공고」로 바꿈)
const NOTICE_KIND_TEXT = Object.freeze({
  등록공고: null,
  변경공고: '변경된 공고',
  재공고: '다시 낸 공고',
  취소공고: '취소된 공고',
})

// 협상에 의한 계약(isNegotiation) 칩 이름
export const NEGOTIATION_TEXT = '협상 계약'

/**
 * @param {string|null|undefined} kind 공고 종류 (예: 「변경공고」)
 * @returns {string|null} 칩 이름. 칩이 없으면 null
 */
export function noticeKindText(kind) {
  if (!kind) return null
  return Object.hasOwn(NOTICE_KIND_TEXT, kind) ? NOTICE_KIND_TEXT[kind] : kind
}
