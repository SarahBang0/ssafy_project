import http from './http'

// 회원 API (FR-USER-05.6)
// 내 정보 조회. GET /members/me. 결과는 member.
// 401 UNAUTHORIZED · 500 · 네트워크 오류는 ApiError로 던진다. timeout은 정하지 않는다.
export function getMe() {
  return http.get('/members/me')
}

// 이름 변경. PATCH /members/me. 본문은 { name } 그대로(값을 가공하지 않는다). 결과는 member.
// 400 INVALID_INPUT · 401 UNAUTHORIZED · 500 · 네트워크 오류는 ApiError로 던진다.
// timeout은 정하지 않는다: 서버는 바꿨는데 화면만 실패로 보이는 일을 막기 위해서다.
export function updateName(name) {
  return http.patch('/members/me', { name })
}

// 비밀번호 변경. PATCH /members/me/password. 본문은 { currentPassword, newPassword } 두 칸만 보낸다. 결과는 null.
// 400 INVALID_CURRENT_PASSWORD(현재 비밀번호가 틀리거나 비었을 때) · 400 INVALID_INPUT(새 비밀번호 규칙 위반, 현재와 같은 비밀번호)
// · 401 UNAUTHORIZED · 500 · 네트워크 오류는 ApiError로 던진다.
// timeout은 정하지 않는다: 서버는 바꿨는데 화면만 실패로 보이는 일을 막기 위해서다.
export function changePassword({ currentPassword, newPassword }) {
  return http.patch('/members/me/password', { currentPassword, newPassword })
}

// 회원 탈퇴. DELETE /members/me. DELETE는 본문을 data에 담아 { password }를 보낸다. 결과는 null.
// 400 INVALID_CURRENT_PASSWORD(비밀번호가 틀리거나 비었을 때) · 401 UNAUTHORIZED · 500 · 네트워크 오류는 ApiError로 던진다.
// timeout은 정하지 않는다: 서버는 탈퇴시켰는데 화면만 실패로 보이는 일을 막기 위해서다.
export function withdraw(password) {
  return http.delete('/members/me', { data: { password } })
}
