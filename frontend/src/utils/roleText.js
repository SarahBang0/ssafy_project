// FR-USER-05.8 역할 글자 (순수 함수)
// OWNER는 「대표」, MEMBER는 「구성원」, 그 밖의 값은 코드를 그대로 보이지 않고 「-」로 보인다.
const ROLE_TEXT = { OWNER: '대표', MEMBER: '구성원' }

/**
 * @param {string|null|undefined} role 서버가 준 역할 코드
 * @returns {string} 예: 「대표」, 알 수 없으면 「-」
 */
export function formatRole(role) {
  return Object.hasOwn(ROLE_TEXT, role) ? ROLE_TEXT[role] : '-'
}
