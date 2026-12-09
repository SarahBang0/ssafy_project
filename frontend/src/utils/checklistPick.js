// FR-PLAN-06.4 체크리스트에 담기의 글자 (순수 함수). 자격 검사(06.5)와 준비할 것 미리보기(06.6)가 같이 쓴다.

// 한 번에 담을 수 있는 최대 개수 (PLAN.md FR-PLAN-06 정한 것 7번)
export const CHECKLIST_PICK_MAX = 20
// 서버가 받는 제목 최대 길이 (코드포인트, 직접 추가와 같다)
export const CHECKLIST_TITLE_MAX = 100

export const PICK_LIMIT_MESSAGE = `한 번에 ${CHECKLIST_PICK_MAX}개까지 담을 수 있습니다`
export const PICK_WATCH_NEEDED_MESSAGE = '찜하면 체크리스트에 담을 수 있습니다'
export const PICK_FAILED_MESSAGE = '체크리스트에 담지 못했습니다'

/**
 * 담을 제목. 앞뒤 공백을 지우고, 100자(코드포인트)를 넘으면 99자 + 「…」로 자른다 (정한 것 9번).
 * @param {string} text 화면에 보이는 줄 글자
 * @returns {string}
 */
export function toChecklistTitle(text) {
  const chars = Array.from(String(text ?? '').trim())
  if (chars.length <= CHECKLIST_TITLE_MAX) return chars.join('')
  return `${chars.slice(0, CHECKLIST_TITLE_MAX - 1).join('')}…`
}

/**
 * 담은 결과 문구. 모두 이미 있으면 「이미 모두 담겨 있습니다」.
 * @param {{ added: number, skipped: number }} result 서버 응답
 * @returns {string[]} 보일 문장들 (예: ['3개를 담았습니다', '1개는 이미 있습니다'])
 */
export function pickResultLines({ added = 0, skipped = 0 } = {}) {
  if (added === 0) return ['이미 모두 담겨 있습니다']
  const lines = [`${added}개를 담았습니다`]
  if (skipped > 0) lines.push(`${skipped}개는 이미 있습니다`)
  return lines
}
