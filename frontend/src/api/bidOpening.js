import http from './http'

// FR-BID-07.6 공고 상세 「개찰 결과」. data: { bidNo, status: 'OK'|'EMPTY'|'NOT_OPENED'|'CANCELED', fetchedAt(+09:00)|null,
//   totalCount, firstPlace: { companyName, bidAmount, bidRate, mine }|null, rows[{ rank, companyName, bidAmount, bidRate, remark, mine }] }
export function getBidOpeningResult(bidNo) {
  return http.get(`/bids/${encodeURIComponent(bidNo)}/opening-result`)
}
