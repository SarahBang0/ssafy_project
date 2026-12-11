import http from './http'

// 인증 API (FR-USER-02.6)
// Refresh 쿠키로 새 Access 토큰과 회원 정보를 받는다. 앱 시작 복구용이라 5초 안에 끝나지 않으면 실패로 본다.
export function refresh() {
  return http.post('/auth/refresh', null, { timeout: 5000 })
}

// 로그아웃 (FR-USER-02.10). POST /auth/logout. Refresh 쿠키만으로 동작하고 5초 안에 끝나지 않으면 실패로 본다.
export function logout() {
  return http.post('/auth/logout', null, { timeout: 5000 })
}

// 로그인 (FR-USER-02.9). 본문은 { email, password } 그대로, 결과는 { accessToken, member }.
// 401 INVALID_CREDENTIALS · 400 INVALID_INPUT · 네트워크 오류는 ApiError로 던진다. timeout은 정하지 않는다.
export function login({ email, password }) {
  return http.post('/auth/login', { email, password })
}

// 이메일 중복 확인 (FR-USER-01.5). GET /auth/email-check?email=. 결과는 { available: true | false }.
// 400 INVALID_INPUT · 500 · 네트워크 오류는 ApiError로 던진다. timeout은 정하지 않는다.
export function checkEmail(email) {
  return http.get('/auth/email-check', { params: { email } })
}

// 가입 (FR-USER-01.5, 07.12). 본문은 { email, password, name, companyName } 네 칸 그대로(값을 가공하지 않는다).
// 초대 코드로 합류할 때(FR-USER-07.12)는 companyName 없이 memberType·inviteCode를 더해 보낸다. 없는 칸은 JSON에서 빠진다.
// 결과는 로그인과 같은 { accessToken, member }.
// 400 INVALID_INPUT · INVITE_CODE_INVALID · 409 EMAIL_ALREADY_EXISTS · 500 · 네트워크 오류는 ApiError로 던진다.
// timeout은 정하지 않는다: 서버는 저장했는데 화면만 실패로 보이는 일을 막기 위해서다.
export function signup({ email, password, name, companyName, memberType, inviteCode }) {
  return http.post('/auth/signup', { email, password, name, companyName, memberType, inviteCode })
}

// 비밀번호 재설정 요청 (FR-USER-08.6, 서버 08.3). POST /auth/password-reset/request. 본문 { email } 그대로, 결과는 null.
// 400 INVALID_INPUT · 404 EMAIL_NOT_REGISTERED · 429 TOO_MANY_REQUESTS · 503 MAIL_SEND_FAILED · 500 · 네트워크는 ApiError로 던진다.
// timeout은 두지 않는다 (메일 발송이 요청 안에서 끝나고 서버가 5초씩 제한한다).
export function requestPasswordReset(email) {
  return http.post('/auth/password-reset/request', { email })
}

// 새 비밀번호 저장 (FR-USER-08.6, 서버 08.5). POST /auth/password-reset/confirm. 본문 { token, newPassword } 두 키만, 결과는 null.
// 400 INVALID_INPUT · 400 INVALID_RESET_TOKEN · 500 · 네트워크는 ApiError로 던진다.
export function confirmPasswordReset({ token, newPassword }) {
  return http.post('/auth/password-reset/confirm', { token, newPassword })
}

// 구글 로그인 (FR-USER-10.8, 서버 10.2). POST /auth/google, 본문 { code, nonce } 그대로.
// 결과 data.status: LOGGED_IN(accessToken · member) · SIGNUP_REQUIRED(ticket · email · name) · PASSWORD_REQUIRED(ticket · email) · WITHDRAWN(rejoinableOn).
// 400 INVALID_INPUT · GOOGLE_AUTH_FAILED · GOOGLE_EMAIL_NOT_VERIFIED · 409 GOOGLE_ACCOUNT_CONFLICT · 503 GOOGLE_UNAVAILABLE는 ApiError로 던진다.
// code는 한 번만 쓸 수 있어 timeout을 두지 않는다.
export function googleLogin({ code, nonce }) {
  return http.post('/auth/google', { code, nonce })
}

// 처음 온 사람의 구글 가입 (FR-USER-10.8, 07.14, 서버 10.3 · 07.6). 본문은 { ticket, name, companyName, memberType, inviteCode } 그대로, 결과는 가입과 같은 { accessToken, member }.
// 갈래마다 보내는 키가 다르다(기업 대표 ticket·name·companyName / 개인 memberType·선택 companyName / 초대 코드 memberType·inviteCode). 없는 칸은 JSON에서 빠진다.
// 400 INVALID_INPUT · INVITE_CODE_INVALID · INVALID_GOOGLE_TICKET · 409 EMAIL_ALREADY_EXISTS · GOOGLE_ACCOUNT_CONFLICT는 ApiError로 던진다.
export function googleSignup({ ticket, name, companyName, memberType, inviteCode }) {
  return http.post('/auth/google/signup', { ticket, name, companyName, memberType, inviteCode })
}

// 이미 가입한 회원에 구글 잇기 (FR-USER-10.8, 서버 10.4). 본문 { ticket, password } 그대로, 결과는 로그인과 같은 { accessToken, member }.
// 401 INVALID_CREDENTIALS · 400 INVALID_INPUT · INVALID_GOOGLE_TICKET · 409 GOOGLE_ACCOUNT_CONFLICT는 ApiError로 던진다.
// 401은 재발급 대상이 아니다 (authInterceptor AUTH_API_PATHS).
export function googleLink({ ticket, password }) {
  return http.post('/auth/google/link', { ticket, password })
}

// 네이버 로그인 (FR-USER-10.18, 서버 10.12). POST /auth/naver, 본문 { code, state } 그대로.
// 결과 data.status는 구글과 같다. 400 INVALID_INPUT · NAVER_AUTH_FAILED · NAVER_EMAIL_NOT_PROVIDED · 409 NAVER_ACCOUNT_CONFLICT · 503 NAVER_UNAVAILABLE는 ApiError로 던진다.
// code는 한 번만 쓸 수 있어 timeout을 두지 않는다.
export function naverLogin({ code, state }) {
  return http.post('/auth/naver', { code, state })
}

// 처음 온 사람의 네이버 가입 (FR-USER-10.18, 07.15, 서버 10.13 · 07.7). 본문은 { ticket, name, companyName, memberType, inviteCode } 그대로, 결과는 { accessToken, member }.
// 갈래마다 보내는 키가 다르다(구글 googleSignup과 같음). 없는 칸은 JSON에서 빠진다.
// 400 INVALID_INPUT · INVITE_CODE_INVALID · INVALID_NAVER_TICKET · 409 EMAIL_ALREADY_EXISTS · NAVER_ACCOUNT_CONFLICT는 ApiError로 던진다.
export function naverSignup({ ticket, name, companyName, memberType, inviteCode }) {
  return http.post('/auth/naver/signup', { ticket, name, companyName, memberType, inviteCode })
}

// 이미 가입한 회원에 네이버 잇기 (FR-USER-10.18, 서버 10.14). 본문 { ticket, password } 그대로, 결과는 로그인과 같은 { accessToken, member }.
// 401 INVALID_CREDENTIALS · 400 INVALID_INPUT · INVALID_NAVER_TICKET · 409 NAVER_ACCOUNT_CONFLICT는 ApiError로 던진다.
// 401은 재발급 대상이 아니다 (authInterceptor AUTH_API_PATHS).
export function naverLink({ ticket, password }) {
  return http.post('/auth/naver/link', { ticket, password })
}
