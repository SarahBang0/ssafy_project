// 이메일 형식 검사 (순수 함수, FR-USER-02.9). 로그인 화면이 쓰고, 가입 화면(FR-USER-01.6)도 가져다 쓴다.
// 서버 @Email보다 느슨한 최소 검사다. 화면 검사를 통과해도 서버가 400을 줄 수 있다.

export const EMAIL_MAX_LENGTH = 100

/**
 * 이메일 칸 값을 검사한다. 앞뒤 공백(`trim()`)은 빼고 본다.
 * 규칙: 비어 있지 않고, 공백 문자가 없고, `@`가 정확히 하나이며 앞뒤가 비지 않고, 글자(코드포인트) 수가 100 이하.
 * @param {unknown} value 칸에 입력된 값
 * @returns {null | 'EMPTY' | 'FORMAT'} 통과면 null, 앞뒤 공백을 뺀 값이 비면 'EMPTY', 형식이 틀리면 'FORMAT'
 */
export function validateEmail(value) {
  const email = typeof value === 'string' ? value.trim() : ''
  if (email === '') return 'EMPTY'
  if (/\s/.test(email)) return 'FORMAT'
  if ([...email].length > EMAIL_MAX_LENGTH) return 'FORMAT'
  const parts = email.split('@')
  if (parts.length !== 2 || parts[0] === '' || parts[1] === '') return 'FORMAT'
  return null
}
