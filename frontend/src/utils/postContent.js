// FR-BOARD-01.8 글 본문을 글자 조각과 링크 조각으로 나누기 (순수 함수).

// 주소 후보: `http://`·`https://`(대소문자 무시) 뒤로 공백·ASCII 밖 글자(한글 등) 앞까지
const URL_CANDIDATE = /https?:\/\/[\x21-\x7E]*/gi
// 문장 끝 글자와 주소를 감싸는 닫는 글자("…" '…' <…> […], #696 리뷰)
const TRAILING_PUNCTUATION = '.,;:!?"\'>]'

/**
 * 후보 끝에서 문장 끝 글자를 남지 않을 때까지 반복해서 뺀다.
 * `.,;:!?`와 닫는 따옴표·꺾쇠·대괄호(`"` `'` `>` `]`)는 항상 빼고, `)`는 주소 안에 짝 `(`가 없을 때만 뺀다.
 * @param {string} candidate 주소 후보
 * @returns {string} 끝 글자를 뺀 주소
 */
function trimTrailing(candidate) {
  let url = candidate
  for (;;) {
    const last = url.at(-1)
    if (TRAILING_PUNCTUATION.includes(last)) {
      url = url.slice(0, -1)
    } else if (last === ')' && countOf(url, '(') < countOf(url, ')')) {
      url = url.slice(0, -1)
    } else {
      return url
    }
  }
}

function countOf(text, char) {
  return text.split(char).length - 1
}

/**
 * 본문을 글자 조각과 링크 조각으로 나눈다. 조각 `value`를 모두 이으면 원문과 같다.
 * 링크는 `http://`·`https://`(대소문자 무시) 주소뿐이고, 주소는 공백이나 ASCII 밖 글자 앞에서 끝난다.
 * 바로 앞에 영문·숫자가 붙어 있거나, 끝 글자를 뺀 뒤 `://` 다음에 글자가 없으면 링크가 아니다.
 * @param {unknown} content 글 본문
 * @returns {Array<{ type: 'text' | 'link', value: string }>} 이어지는 글자는 한 조각이다. null·''이면 빈 배열
 */
export function splitContentLinks(content) {
  if (typeof content !== 'string' || content === '') return []

  const parts = []
  const pushText = (value) => {
    if (value === '') return
    if (parts.at(-1)?.type === 'text') parts.at(-1).value += value
    else parts.push({ type: 'text', value })
  }

  let cursor = 0
  for (const match of content.matchAll(URL_CANDIDATE)) {
    const candidate = match[0]
    const start = match.index
    const url = trimTrailing(candidate)
    const afterScheme = url.slice(url.indexOf('://') + 3)
    const glued = /[A-Za-z0-9]/.test(content[start - 1] ?? '')

    pushText(content.slice(cursor, start))
    if (glued || afterScheme === '') {
      pushText(candidate)
    } else {
      parts.push({ type: 'link', value: url })
      pushText(candidate.slice(url.length))
    }
    cursor = start + candidate.length
  }
  pushText(content.slice(cursor))
  return parts
}
