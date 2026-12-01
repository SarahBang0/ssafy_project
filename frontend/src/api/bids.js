import ApiError from './ApiError'
import http from './http'

// 공고 API (FR-BID-03.7)
// 공고 상세를 받는다. 공고번호는 정리하지 않고 URL 경로용으로 인코딩만 해서 보낸다.
// 인자: bidNo 공고번호. 돌려주는 값: 인터셉터가 꺼낸 data (07 「공고 상세」 19개 키), 오류는 ApiError.
// 빈 값('', null, undefined)은 요청 없이 400 INVALID_INPUT으로 reject한다.
// `/bids/`로 가면 상세가 아닌 응답이 올 수 있어, 03.12가 400처럼 「찾을 수 없는 공고예요」로 보이게 한다.
export function getBidDetail(bidNo) {
  if (bidNo === '' || bidNo == null) {
    return Promise.reject(
      new ApiError({
        code: 'INVALID_INPUT',
        message: '공고번호가 비어 있습니다.',
        status: 400,
      }),
    )
  }
  return http.get(`/bids/${encodeURIComponent(bidNo)}`)
}

// 공고 검색 (FR-BID-02.10) — 빈 껍데기 (Red). 구현은 Green 단계에서 한다.
export function searchBids(params) {
  void params
}
