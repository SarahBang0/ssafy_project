import http from './http'

// 인증 API (FR-USER-02.6)
// Refresh 쿠키로 새 Access 토큰과 회원 정보를 받는다. 앱 시작 복구용이라 5초 안에 끝나지 않으면 실패로 본다.
export function refresh() {
  return http.post('/auth/refresh', null, { timeout: 5000 })
}
