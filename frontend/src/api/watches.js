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
// FR-WATCH-03.10: status(ACTIVE · CLOSED · STOPPED) · type(BID · PRE_SPEC)으로 서버가 거르고, 응답 counts로 탭 건수를 준다 (서버 03.9, WATCH.md 정한 것 31~34번).
export function getWatches({ page, size, sort, status, type } = {}) {
  return http.get('/watches', { params: { page, size, sort, status, type } })
}

// FR-MYPAGE-01.35 건수만 묻는 찜 목록 요청 (size=1). type이 없으면 응답 counts로 상태별 건수를, 있으면 totalCount로 그 종류의 건수를 읽는다
export function getWatchCounts({ type } = {}) {
  return getWatches({ page: 1, size: 1, sort: 'closeAt', type })
}

// FR-PLAN-06.4 체크리스트에 담기 (서버 FR-PLAN-06.3, 07 「입찰 과정 보드·체크리스트」 621행).
// 제목 여러 개를 그 찜의 보드 카드 체크리스트 맨 뒤에 한 번에 담는다. 제목은 고치지 않고 그대로 보낸다
// (99자 + 「…」 자르기는 utils/checklistPick.js toChecklistTitle, 앞뒤 공백 정리 · 같은 제목 건너뛰기는 서버).
// 돌려주는 값: data `{ added, skipped, items }` (items는 새로 담은 ChecklistItem만).
// 오류: 400 INVALID_INPUT(0개 · 21개 이상 · 빈 제목 · 100자 초과), 401, 404 WATCH_NOT_FOUND(찜하지 않음 · 찜이 풀림),
// 응답 없음 NETWORK_ERROR. 화면은 ApiError의 status · code로 나눈다.
export function addBidChecklist(bidNo, titles) {
  return withNo(bidNo, (no) => http.post(`/watches/${no}/checklist`, { titles }))
}

export function addPreSpecChecklist(preSpecNo, titles) {
  return withNo(preSpecNo, (no) => http.post(`/watches/pre-specs/${no}/checklist`, { titles }))
}
