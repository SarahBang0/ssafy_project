import http from './http'

// FR-BID-05 차수별 변경 내역. data: { bidNoticeNo, steps[{ bidNoticeOrd, prevBidOrd, changedAt, changes[{ type, oldValue, newValue }] }], collectedAt }
export function getBidChanges(bidNo) {
  return http.get(`/bids/${encodeURIComponent(bidNo)}/changes`)
}
