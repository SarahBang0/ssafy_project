import { Check, CircleQuestionMark, X } from '@lucide/vue'

// FR-BID-06 자격 검사 응답 → 표의 줄. 서버 판정(지역·면허) 뒤에 AI가 공고문에서 찾은 항목이 붙는다.
// 이유는 코드 + 값으로 오고 문장은 화면이 만든다 (BID.md FR-BID-06 정한 것 1번, 이유 코드는 06.1·06.2·06.3).
export const QUALIFICATION_STATUS = {
  MET: { label: '충족', tone: 'ok', icon: Check },
  // FR-BID-03.21 1번(P4): 충족 초록 · 확인 필요 노랑 · 미충족 빨강
  NOT_MET: { label: '미충족', tone: 'danger', icon: X },
  UNKNOWN: { label: '확인 필요', tone: 'warn', icon: CircleQuestionMark },
}

/** 모르는 판정 값은 「확인 필요」로 본다 */
export const statusInfo = (status) => QUALIFICATION_STATUS[status] ?? QUALIFICATION_STATUS.UNKNOWN

const list = (values) => (values ?? []).filter(Boolean).join(', ')

// 이유의 required·missing은 면허 코드 글자 목록이다 (서버 06.4). 같은 응답 license.groups에서 이름을 찾고, 없으면 코드
const licenseNames = (codes, names) =>
  (codes ?? [])
    .filter(Boolean)
    .map((code) => names.get(code) || code)
    .join(', ')

// 회사 프로필이 비어서 확인 필요인 이유: 「회사 프로필 고치기」로 잇는다
const PROFILE_REASONS = new Set(['COMPANY_REGION_EMPTY', 'COMPANY_LICENSE_EMPTY'])

const REASONS = {
  REGION_MISMATCH: (r, limits) =>
    `회사 소재지(${r.companyRegion ?? '-'})가 제한 지역(${list(r.limits) || limits}) 밖입니다`,
  REGION_DETAIL_UNKNOWN: (r, limits) =>
    `회사 소재지(${r.companyRegion ?? '-'})만으로는 제한 지역(${list(r.limits) || limits})에 드는지 알 수 없습니다`,
  REGION_NAME_EMPTY: () => '공고의 제한 지역 이름이 비어 있습니다',
  COMPANY_REGION_EMPTY: () => '회사 프로필에 소재지가 없습니다',
  LIMIT_NOT_COLLECTED: () => '나라장터 제한 조건을 아직 받지 못했습니다',
  LICENSE_MISSING: (r, _limits, names) => {
    const missing = licenseNames(r.missing, names) || licenseNames(r.required, names)
    // FR-BID-06.12: 공고 조건 칸의 「방법 n」과 같은 이름
    const group = r.groupNo ? `방법 ${r.groupNo}: ` : ''
    return missing ? `필요한 면허가 없습니다 (${group}${missing})` : '필요한 면허가 없습니다'
  },
  LICENSE_CODE_EMPTY: () => '공고의 면허 코드가 비어 있습니다',
  COMPANY_LICENSE_EMPTY: () => '회사 프로필에 면허가 없습니다',
}

// FR-PLAN-06.7: 체크리스트에 담는 글은 판정 문장이 아니라 할 일 문장이다 (표에 보이는 문장은 위 REASONS 그대로).
// 면허를 채우는 방법이 여럿이면 한 줄 「필요한 면허 준비 (방법 1: A 또는 방법 2: B, C)」
function licenseMissingTodo(missingReasons, names) {
  const several = missingReasons.length > 1
  const parts = missingReasons
    .map((r) => ({ r, text: licenseNames(r.missing, names) || licenseNames(r.required, names) }))
    .filter(({ text }) => text)
    .map(({ r, text }) => (several && r.groupNo ? `방법 ${r.groupNo}: ${text}` : text))
  return parts.length ? `필요한 면허 준비 (${parts.join(' 또는 ')})` : '필요한 면허 준비'
}

function licenseTodo(reasons, _limits, names) {
  const missing = reasons.filter((r) => r?.code === 'LICENSE_MISSING')
  return reasons.map((r) => {
    if (r?.code === 'COMPANY_LICENSE_EMPTY') return '회사 프로필에 면허 등록'
    if (r?.code === 'LICENSE_MISSING') return licenseMissingTodo(missing, names)
    return '면허 조건 확인'
  })
}

function regionTodo(reasons, limits) {
  return reasons.map((r) => {
    if (r?.code === 'COMPANY_REGION_EMPTY') return '회사 프로필에 소재지 등록'
    const where = list(r?.limits) || limits
    const known = r?.code === 'REGION_MISMATCH' || r?.code === 'REGION_DETAIL_UNKNOWN'
    return known && where ? `지역 제한 확인 (${where})` : '지역 제한 확인'
  })
}

/** 이유 하나 → 문장. 모르는 코드는 「확인 필요」. names: 면허 코드 → 이름 (license.groups에서) */
export function reasonText(reason, limits = '', names = new Map()) {
  const make = REASONS[reason?.code]
  return make ? make(reason, limits, names) : '확인 필요'
}

// 면허 묶음: 묶음 안의 면허는 모두 있어야 하고(그리고), 묶음끼리는 하나만 채우면 된다(또는) (정한 것 2번)
function licenseText(groups = []) {
  const parts = groups
    .map((group) => (group.licenses ?? []).map((license) => license.name || license.code))
    .filter((names) => names.length > 0)
  return parts
    .map((names) =>
      parts.length > 1 && names.length > 1 ? `(${names.join(' 그리고 ')})` : names.join(' 그리고 '),
    )
    .join(' 또는 ')
}

// FR-BID-06.12: 면허 묶음을 이름 배열의 배열로 (빈 묶음은 뺀다). 화면이 「방법 1 · 방법 2」 칩으로 그린다
function licenseGroupNames(groups = []) {
  return groups
    .map((group) => (group.licenses ?? []).map((license) => license.name || license.code))
    .filter((names) => names.length > 0)
}

// 지역·면허 줄은 서버 판정이라 근거는 「나라장터」이고 공고문 쪽수를 넣지 않는다
function serverRow(key, name, judged, requirement, names, todo, fallbackTodo) {
  const reasons = judged?.reasons ?? []
  const texts = [...new Set(reasons.map((reason) => reasonText(reason, requirement, names)))]
  // FR-PLAN-06.7: 같은 담는 글은 한 번, 서로 다르면 표 문장처럼 「 · 」, 이유가 없으면 그 밖의 이유와 같다
  const todos = [...new Set(todo(reasons, requirement, names))]
  return {
    key,
    name,
    requirement: requirement || '제한 없음',
    company: judged?.status === 'MET' ? '조건에 맞습니다' : texts.join(' · ') || '확인 필요',
    status: QUALIFICATION_STATUS[judged?.status] ? judged.status : 'UNKNOWN',
    source: '나라장터',
    sourceLabel: '나라장터',
    profileLink: reasons.some((reason) => PROFILE_REASONS.has(reason.code)),
    todo: todos.join(' · ') || fallbackTodo,
  }
}

// AI 항목의 근거: 번호(n)면 응답 citations에서 쪽수를 찾고, 객체면 그대로 쓴다
function sourceText(itemCitations, citations) {
  const byNumber = new Map((citations ?? []).map((cite) => [cite.n, cite]))
  const names = (itemCitations ?? [])
    .map((cite) => (typeof cite === 'object' && cite !== null ? cite : byNumber.get(cite)))
    .filter(Boolean)
    .map((cite) => cite.location || cite.title)
  return [...new Set(names)].join(', ') || '-'
}

// FR-BID-06.12: 항목 이름 아래 작은 근거. 쪽수가 있으면 「AI」만(쪽수는 「근거」 칸에만, FR-MYPAGE-01.16 3번),
// 쪽수 없이 문서 이름만 있으면 「AI · 문서 이름」, 둘 다 없으면 「AI」
function aiSourceLabel(itemCitations, citations) {
  const byNumber = new Map((citations ?? []).map((cite) => [cite.n, cite]))
  const cites = (itemCitations ?? [])
    .map((cite) => (typeof cite === 'object' && cite !== null ? cite : byNumber.get(cite)))
    .filter(Boolean)
  if (cites.some((cite) => cite.location)) return 'AI'
  const titles = [...new Set(cites.map((cite) => cite.title).filter(Boolean))]
  return titles.length ? `AI · ${titles.join(', ')}` : 'AI'
}

// FR-BID-03.16: AI 항목의 공고문 쪽수 목록(서버가 준 location 그대로). 없으면 빈 배열이고 표의 「근거」 칸이 빠진다
function citationPages(itemCitations, citations) {
  const byNumber = new Map((citations ?? []).map((cite) => [cite.n, cite]))
  const cites = (itemCitations ?? [])
    .map((cite) => (typeof cite === 'object' && cite !== null ? cite : byNumber.get(cite)))
    .filter(Boolean)
  return [...new Set(cites.map((cite) => cite.location).filter(Boolean))]
}

// FR-BID-06.12: 미충족 → 확인 필요 → 충족 (같은 판정 안은 받은 순서 그대로)
const STATUS_ORDER = { NOT_MET: 0, UNKNOWN: 1, MET: 2 }
export function sortRowsByStatus(rows) {
  return rows
    .map((row, index) => ({ row, index }))
    .sort(
      (a, b) =>
        (STATUS_ORDER[a.row.status] ?? 1) - (STATUS_ORDER[b.row.status] ?? 1) || a.index - b.index,
    )
    .map(({ row }) => row)
}

export function qualificationRows(qualification, explain) {
  const { region, license } = qualification
  const names = new Map(
    (license?.groups ?? [])
      .flatMap((group) => group.licenses ?? [])
      .map((item) => [item.code, item.name]),
  )
  const server = [
    serverRow(
      'region',
      '지역 제한',
      region,
      list(region?.limits),
      names,
      regionTodo,
      '지역 제한 확인',
    ),
    {
      ...serverRow(
        'license',
        '면허',
        license,
        licenseText(license?.groups),
        names,
        licenseTodo,
        '면허 조건 확인',
      ),
      licenseGroups: licenseGroupNames(license?.groups),
    },
  ]
  const ai = (explain?.items ?? []).map((item, index) => ({
    key: `ai-${index}`,
    name: item.name,
    requirement: item.requirement || '-',
    company: item.companyValue || '-',
    status: QUALIFICATION_STATUS[item.status] ? item.status : 'UNKNOWN',
    source: sourceText(item.citations, explain.citations),
    sourceLabel: aiSourceLabel(item.citations, explain.citations),
    pages: citationPages(item.citations, explain.citations),
    ai: true,
  }))
  return [...server, ...ai]
}
