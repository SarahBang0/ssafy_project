// FR-PLAN-02.9 체크리스트 항목 이름 검사. 서버 02.x의 공백 정리(Java String.strip, Character.isWhitespace)와 같은 범위로 센다.
// JS trim과 달리 NBSP(0xA0)·0x2007·0x202F·0xFEFF는 지우지 않고, 0x1C~0x1F는 지운다.
// WatchMemoLine.vue 안 비공개 함수와 같은 규칙이다 (그 파일은 다른 ID라 고치지 않고 여기에 따로 둔다).
export const MAX_TITLE_LENGTH = 100

export function isServerWhitespace(code) {
  return (
    (code >= 0x09 && code <= 0x0d) ||
    (code >= 0x1c && code <= 0x20) ||
    code === 0x1680 ||
    (code >= 0x2000 && code <= 0x2006) ||
    (code >= 0x2008 && code <= 0x200a) ||
    code === 0x2028 ||
    code === 0x2029 ||
    code === 0x205f ||
    code === 0x3000
  )
}

// 앞뒤 공백을 지운 뒤의 글자 수 (코드포인트)
export function countTrimmed(text) {
  const chars = [...text]
  let from = 0
  let to = chars.length
  while (from < to && isServerWhitespace(chars[from].codePointAt(0))) from++
  while (to > from && isServerWhitespace(chars[to - 1].codePointAt(0))) to--
  return to - from
}
