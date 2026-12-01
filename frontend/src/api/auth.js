import http from './http'

// 인증 API (FR-USER-02.6)
// Refresh 쿠키로 새 Access 토큰과 회원 정보를 받는다. 앱 시작 복구용이라 5초 안에 끝나지 않으면 실패로 본다.
export function refresh() {
  return http.post('/auth/refresh', null, { timeout: 5000 })
}

// 로그인 (FR-USER-02.9). 본문은 { email, password } 그대로, 결과는 { accessToken, member }.
// 401 INVALID_CREDENTIALS · 400 INVALID_INPUT · 네트워크 오류는 ApiError로 던진다. timeout은 정하지 않는다.
export function login({ email, password }) {
  return http.post('/auth/login', { email, password })
}
