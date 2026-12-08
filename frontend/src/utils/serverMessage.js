// 서버 message를 화면에 그대로 보일 때 쓴다 (USER-08 정한 것 24번, frontend/CLAUDE.md 「서버 message」 예외).
// message가 비었거나 code가 UNKNOWN_ERROR(공통 응답 모양이 아니라 http.js가 넣은 문구)면 대신 fallback을 돌려준다.
export function serverMessageOr(error, fallback) {
  const message = typeof error?.message === 'string' ? error.message.trim() : ''
  if (message === '' || error?.code === 'UNKNOWN_ERROR') return fallback
  return error.message
}
