// FR-AI-01.15 챗봇 답의 마크다운 일부를 블록 · 글 조각으로 읽는다 (순수 함수, v-html 없이 Vue 요소로 그리기 위함).
// 읽는 것: 굵게(**…**) · 제목(#~######) · 목록(- * • 1. 1)) · 문단(빈 줄로 나눔) · [근거 n].
// 그 밖의 문법(표 · 링크 · 코드 · 인용)과 짝이 없는 **는 글자 그대로 둔다. 태그도 글자일 뿐이다.

const HEADING = /^(#{1,6})\s+(.+)$/
const BULLET = /^\s*[-*•]\s+(.+)$/
const NUMBERED = /^\s*\d{1,3}[.)]\s+(.+)$/
const CITE = /\[근거\s*(\d+(?:\s*[,，]\s*\d+)*)\]/g
// 「이름: 값」. 이름은 **로 감싸도 된다 (예: **제출 서류**: 사업자등록증)
const PAIR = /^(?:\*\*([^*:：]{1,20})\*\*|([^*:：]{1,20}))\s*[:：]\s+(.+)$/
const PAIR_STACK_LENGTH = 40

/**
 * 한 줄 글 → 조각 배열. 조각은 { type: 'text', text, bold } 또는 { type: 'cite', n, bold }.
 * 근거 목록에 없는 번호는 뺀다 (known이 없으면 모두 둔다).
 * @param {string} line
 * @param {Set<number>} [known]
 */
export function parseInline(line, known) {
  const marks = []
  for (let i = line.indexOf('**'); i !== -1; i = line.indexOf('**', i + 2)) marks.push(i)
  if (marks.length % 2 === 1) marks.pop() // 닫히지 않은 마지막 **는 글자 그대로

  const runs = []
  let from = 0
  for (let k = 0; k < marks.length; k += 2) {
    runs.push({ text: line.slice(from, marks[k]), bold: false })
    runs.push({ text: line.slice(marks[k] + 2, marks[k + 1]), bold: true })
    from = marks[k + 1] + 2
  }
  runs.push({ text: line.slice(from), bold: false })

  const pieces = []
  for (const run of runs) {
    let last = 0
    for (const match of run.text.matchAll(CITE)) {
      // 번호 표시는 앞 글자에 붙인다 (앞 빈칸을 뺀다)
      const before = run.text.slice(last, match.index).replace(/\s+$/, '')
      if (before) pieces.push({ type: 'text', text: before, bold: run.bold })
      for (const raw of match[1].split(/[,，]/)) {
        const n = Number(raw.trim())
        if (!known || known.has(n)) pieces.push({ type: 'cite', n, bold: run.bold })
      }
      last = match.index + match[0].length
    }
    if (last < run.text.length)
      pieces.push({ type: 'text', text: run.text.slice(last), bold: run.bold })
  }
  return mergeText(trimEnds(pieces))
}

// 근거 표시를 지운 자리에 남은 앞뒤 빈칸을 줄인다
function trimEnds(pieces) {
  const out = pieces.filter((p) => p.type !== 'text' || p.text !== '')
  const last = out.at(-1)
  if (last?.type === 'text') last.text = last.text.replace(/\s+$/, '')
  return out.filter((p) => p.type !== 'text' || p.text !== '')
}

function mergeText(pieces) {
  const out = []
  for (const piece of pieces) {
    const prev = out.at(-1)
    if (piece.type === 'text' && prev?.type === 'text' && prev.bold === piece.bold)
      prev.text += piece.text
    else out.push({ ...piece })
  }
  return out
}

function toPair(item, known) {
  const match = item.match(PAIR)
  if (!match) return null
  const value = match[3]
  return {
    name: (match[1] ?? match[2]).trim(),
    value: parseInline(value, known),
    stacked: value.replace(CITE, '').trim().length > PAIR_STACK_LENGTH,
  }
}

/**
 * 답 글 → 블록 배열.
 * - { type: 'heading', level, pieces }
 * - { type: 'list', ordered, items: pieces[] }
 * - { type: 'pairs', items: { name, value: pieces, stacked }[] }  (목록의 모든 줄이 「이름: 값」)
 * - { type: 'paragraph', lines: pieces[] }
 * @param {string} text
 * @param {number[]} [citeNumbers] 근거 목록의 번호. 주면 그 밖의 [근거 n]은 숨긴다.
 */
export function parseChatMarkdown(text, citeNumbers) {
  const known = citeNumbers ? new Set(citeNumbers) : undefined
  const blocks = []
  let paragraph = null
  let list = null

  const closeParagraph = () => {
    if (paragraph?.length) blocks.push({ type: 'paragraph', lines: paragraph })
    paragraph = null
  }
  const closeList = () => {
    if (list) {
      const pairs = list.raw.map((item) => toPair(item, known))
      if (pairs.every(Boolean)) blocks.push({ type: 'pairs', items: pairs })
      else
        blocks.push({
          type: 'list',
          ordered: list.ordered,
          items: list.raw.map((item) => parseInline(item, known)),
        })
    }
    list = null
  }

  for (const rawLine of String(text ?? '').split(/\r?\n/)) {
    const line = rawLine.trimEnd()
    if (line.trim() === '') {
      closeParagraph()
      closeList()
      continue
    }
    const heading = line.match(HEADING)
    const bullet = line.match(BULLET)
    const numbered = bullet ? null : line.match(NUMBERED)
    if (heading) {
      closeParagraph()
      closeList()
      blocks.push({
        type: 'heading',
        level: heading[1].length,
        pieces: parseInline(heading[2], known),
      })
    } else if (bullet || numbered) {
      closeParagraph()
      const ordered = Boolean(numbered)
      if (list && list.ordered !== ordered) closeList()
      list ??= { ordered, raw: [] }
      list.raw.push((bullet ?? numbered)[1])
    } else {
      closeList()
      paragraph ??= []
      const pieces = parseInline(line.trim(), known)
      if (pieces.length) paragraph.push(pieces)
    }
  }
  closeParagraph()
  closeList()
  return blocks
}
