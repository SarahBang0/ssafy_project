import ApiError from './ApiError'
import http from './http'

// 공고 API (FR-BID-03.7)
// 공고 상세를 받는다. 공고번호는 정리하지 않고 URL 경로용으로 인코딩만 해서 보낸다.
// 인자: bidNo 공고번호. 돌려주는 값: 인터셉터가 꺼낸 data (07 「공고 상세」 19개 키), 오류는 ApiError.
// 빈 값('', null, undefined)은 요청 없이 400 INVALID_INPUT으로 reject한다.
// `/bids/`로 가면 상세가 아닌 응답이 올 수 있어, 03.12가 400처럼 「찾을 수 없는 공고입니다」로 보이게 한다.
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

// 공고 검색 (FR-BID-02.10)
// 검색 조건으로 공고 목록 한 쪽을 받는다. 받은 조건 객체를 그대로 쿼리로 보내고 이 모듈에서 다시 거르거나 고치지 않는다.
// 인자: params 검색 조건 (keyword·agency·category·minPrice·maxPrice·closeFrom·closeTo·negotiation·includeClosed·sort·page).
// 값이 undefined·null인 조건은 axios가 쿼리에서 뺀다. 인자가 없으면 쿼리 없이 GET /bids.
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「공고 검색」 items·page·size·totalCount·collectedAt), 오류는 ApiError.
// 취소·캐시는 없다.
export function searchBids(params) {
  return http.get('/bids', { params })
}

// 공고 3줄 요약 (FR-BID-03.14, 서버 FR-AI-02.5 #996). 로그인 없이 본다.
// 인자: bidNo 공고번호 (URL 경로용으로 인코딩만 한다).
// 돌려주는 값: 인터셉터가 꺼낸 data `{ bidNoticeNo, bidNoticeOrd, summary: { lines: [3개], madeAt } | null }`, 오류는 ApiError.
// 빈 값('', null, undefined)은 요청 없이 400 INVALID_INPUT으로 reject한다 (getBidDetail과 같다).
export function getBidSummary(bidNo) {
  if (bidNo === '' || bidNo == null) {
    return Promise.reject(
      new ApiError({ code: 'INVALID_INPUT', message: '공고번호가 비어 있습니다.', status: 400 }),
    )
  }
  return http.get(`/bids/${encodeURIComponent(bidNo)}/summary`)
}
