import ApiError from './ApiError'
import http from './http'

// 찜 API (FR-WATCH-01.5)
// 번호는 정리하지 않고 URL 경로용으로 인코딩만 해서 보낸다. 돌려주는 값은 인터셉터가 꺼낸 data, 오류는 ApiError.
// 재시도·캐시는 없다.

// 번호가 비면(''·null·undefined) 요청 없이 400 INVALID_INPUT으로 reject한다 (getBidDetail과 같다).
// 번호가 비면 경로가 `/watches/`로 바뀌어 다른 API가 응답할 수 있어서다.
function withNo(no, request) {
  if (no === '' || no == null) {
    return Promise.reject(
      new ApiError({
        code: 'INVALID_INPUT',
        message: '번호가 비어 있습니다.',
        status: 400,
      }),
    )
  }
  return request(encodeURIComponent(no))
}

export function watchBid(bidNo) {
  return withNo(bidNo, (no) => http.post(`/watches/${no}`))
}

export function unwatchBid(bidNo) {
  return withNo(bidNo, (no) => http.delete(`/watches/${no}`))
}

export function watchPreSpec(preSpecNo) {
  return withNo(preSpecNo, (no) => http.post(`/watches/pre-specs/${no}`))
}

export function unwatchPreSpec(preSpecNo) {
  return withNo(preSpecNo, (no) => http.delete(`/watches/pre-specs/${no}`))
}

// 메모는 고치지 않고 그대로 보낸다 (공백 정리는 서버).
// 메모를 지울 때는 null을 보낸다. undefined면 JSON에서 memo가 빠져 {}가 가고 서버는 400이다 (#305 리뷰).
export function saveBidMemo(bidNo, memo) {
  return withNo(bidNo, (no) => http.patch(`/watches/${no}/memo`, { memo }))
}

export function savePreSpecMemo(preSpecNo, memo) {
  return withNo(preSpecNo, (no) => http.patch(`/watches/pre-specs/${no}/memo`, { memo }))
}

// 찜 목록 한 쪽. undefined인 조건은 axios가 쿼리에서 뺀다.
export function getWatches({ page, size, sort } = {}) {
  return http.get('/watches', { params: { page, size, sort } })
}
