// 로그인 뒤 돌아갈 주소 규칙 (USER.md FR-USER-02 정한 것 13번).
// 문자열 하나이고 「/」로 시작하며 「//」로 시작하지 않는 내부 경로만 따른다. 아니면 null.
// 로그인 화면과 구글 로그인(FR-USER-10.7 · 10.8)이 같이 쓴다.
export function internalPath(value) {
  return typeof value === 'string' && value.startsWith('/') && !value.startsWith('//')
    ? value
    : null
}
