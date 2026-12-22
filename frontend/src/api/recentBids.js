import http from './http'

// FR-BID-08.3 「최근 본 공고」 기록. 본문 없이 보내고 data는 null이다. 재시도는 없다.
export function recordRecentBid(bidNo) {
  return http.post(`/members/me/recent-bids/${encodeURIComponent(bidNo)}`)
}

// 최근 본 공고 API (FR-BID-08.4). 돌려주는 값은 인터셉터가 꺼낸 data `{ items: [{ bid, closed, canceled }], collectedAt }`, 오류는 ApiError.
// 최대 3개 · 최근 본 순서이며 파라미터는 없다 (BID.md 「응답 모양」).
export function getRecentBids() {
  return http.get('/members/me/recent-bids')
}
