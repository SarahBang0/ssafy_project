// 찜 실패 종류 → 하트 옆 문구 (FR-WATCH-01.7). 홈·검색·상세가 같이 쓴다.
// kind: useWatchToggle.toggle()의 결과. 문구가 없는 결과(null·'login-required' 등)는 null.
const MESSAGES = {
  'watch-failed': '찜하지 못했어요',
  'unwatch-failed': '찜을 해제하지 못했어요',
  'not-found': '찾을 수 없는 공고예요',
}

export function watchFailureMessage(kind) {
  return Object.hasOwn(MESSAGES, kind) ? MESSAGES[kind] : null
}
