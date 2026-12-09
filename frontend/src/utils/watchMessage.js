// 찜 실패 종류 → 하트 옆 문구 (FR-WATCH-01.7). 홈·검색·상세가 같이 쓴다.
// kind: useWatchToggle.toggle()의 결과. 문구가 없는 결과(null·'login-required' 등)는 null.
const MESSAGES = {
  'watch-failed': '찜하지 못했습니다',
  'unwatch-failed': '찜을 해제하지 못했습니다',
  'not-found': '찾을 수 없는 공고입니다',
}

export function watchFailureMessage(kind) {
  return Object.hasOwn(MESSAGES, kind) ? MESSAGES[kind] : null
}

// FR-PLAN-01.12 내 찜 카드의 「포기 되돌리기」 실패 문구. error: undoGiveUp이 던진 오류(ApiError). 404면 찾을 수 없는 찜, 그 밖은 일반 실패.
const UNDO_GIVE_UP_NOT_FOUND = '찾을 수 없는 찜입니다'
const UNDO_GIVE_UP_FAILED = '되돌리지 못했습니다'

export function undoGiveUpFailureMessage(error) {
  return error?.status === 404 ? UNDO_GIVE_UP_NOT_FOUND : UNDO_GIVE_UP_FAILED
}
