import http from './http'

// 입찰 과정 보드 API (FR-PLAN-01.6)
// 돌려주는 값은 인터셉터가 꺼낸 data, 오류는 ApiError. 재시도·캐시는 없다.
// watchId는 보드 응답의 숫자를 그대로 쓴다. 값을 확인하거나 고치지 않고 경로에 넣는다.

// 보드 한 장. 페이지 없이 포기하지 않은 카드 전부와 collectedAt을 준다.
export function getBoard() {
  return http.get('/plans')
}

// 카드를 다른 단계로 옮긴다. stage는 고치지 않고 그대로 보낸다 (값 검사는 서버).
export function moveStage(watchId, stage) {
  return http.patch(`/plans/${watchId}/stage`, { stage })
}

// 포기한다. 본문은 없다.
export function giveUp(watchId) {
  return http.post(`/plans/${watchId}/give-up`)
}

// 포기를 되돌린다. 본문은 없다.
export function undoGiveUp(watchId) {
  return http.delete(`/plans/${watchId}/give-up`)
}
