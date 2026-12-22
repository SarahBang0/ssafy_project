import http from './http'

// FR-BID-08.3 「최근 본 공고」 기록. 본문 없이 보내고 data는 null이다. 재시도는 없다.
export function recordRecentBid(bidNo) {
  return http.post(`/members/me/recent-bids/${encodeURIComponent(bidNo)}`)
}
