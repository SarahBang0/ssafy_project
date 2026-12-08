import http from './http'

// FR-BID-05 차수별 변경 내역. data: { bidNoticeNo, steps[{ bidNoticeOrd, prevBidOrd, changedAt, changes[{ type, oldValue, newValue }] }], collectedAt }
export function getBidChanges(bidNo) {
  return http.get(`/bids/${encodeURIComponent(bidNo)}/changes`)
}

// FR-BID-05.4 「변경됨」 따로 묻기. 목록을 받은 뒤 그 쪽 카드 번호(최대 100개)로 한 번 부른다.
// data: { changedBidNos: [공고번호…] } — 변경 내역이 있는 번호만
export function getChangedBidNos(bidNos) {
  return http.get('/bids/changed', { params: { bidNos: bidNos.join(',') } })
}
