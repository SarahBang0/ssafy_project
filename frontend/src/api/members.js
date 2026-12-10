import http from './http'

// 회원 API (FR-USER-05.6)
// 내 정보 조회. GET /members/me. 결과는 member.
// 401 UNAUTHORIZED · 500 · 네트워크 오류는 ApiError로 던진다. timeout은 정하지 않는다.
export function getMe() {
  return http.get('/members/me')
}

// 회원 종류만 읽는다 (FR-USER-07.8). GET /members/me의 memberType("PERSONAL" | "COMPANY").
// 로그인 · 재발급 응답에는 이 값이 없어서(서버 USER-07 정한 것 7번) 로그인한 뒤 스토어가 한 번 부른다.
// 응답에 값이 없으면 null. 오류는 getMe와 같이 ApiError로 던진다.
export async function getMyMemberType() {
  const me = await http.get('/members/me')
  return me?.memberType ?? null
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

// 탈퇴하면 다시 가입할 수 있는 날짜 조회. GET /members/me/rejoin-date (FR-USER-09.6).
// 응답 data.rejoinableOn 문자열("2027-01-02")을 글자 그대로 돌려준다. data나 rejoinableOn이 없으면 null.
// 날짜 형식 검사·화면 글자 만들기는 호출한 쪽이 한다 (FR-USER-09.7).
// 401 UNAUTHORIZED · 500 · 네트워크 오류는 ApiError로 던진다. timeout은 정하지 않는다.
// signal(선택)은 취소용 AbortSignal로, 요청 설정에 그대로 넘긴다. 탈퇴 창이 탈퇴 요청 직전에 취소한다 (FR-USER-09.7).
// 취소되면 응답이 없으므로 http.js 규칙대로 status 없는 ApiError(NETWORK_ERROR)가 된다.
export async function getRejoinDate({ signal } = {}) {
  const data = await http.get('/members/me/rejoin-date', { signal })
  return data?.rejoinableOn ?? null
}

// 회원 탈퇴. DELETE /members/me. DELETE는 본문을 data에 담아 { password }를 보낸다.
// 결과는 다시 가입할 수 있는 날짜 문자열(응답 data.rejoinableOn, 예: "2027-01-02")을 글자 그대로. data나 rejoinableOn이 없으면 null (FR-USER-09.6).
// 400 INVALID_CURRENT_PASSWORD(비밀번호가 틀리거나 비었을 때) · 401 UNAUTHORIZED · 500 · 네트워크 오류는 ApiError로 던진다.
// timeout은 정하지 않는다: 서버는 탈퇴시켰는데 화면만 실패로 보이는 일을 막기 위해서다.
export async function withdraw(password) {
  const data = await http.delete('/members/me', { data: { password } })
  return data?.rejoinableOn ?? null
}

// 비밀번호 없는 회원(구글 가입)의 탈퇴 (FR-USER-10.9, 서버 10.5). DELETE /members/me 본문 { email } 하나. 값은 가공하지 않는다 (서버가 정규화).
// 결과는 withdraw와 같은 날짜 문자열 또는 null. 400 EMAIL_MISMATCH · 401 · 500 · 네트워크 오류는 ApiError로 던진다.
export async function withdrawWithEmail(email) {
  const data = await http.delete('/members/me', { data: { email } })
  return data?.rejoinableOn ?? null
}
