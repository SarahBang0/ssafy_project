// FR-ADMIN-01.4 수집 이력 화면의 글자와 주소 쿼리 (순수 함수). 시각은 KST로만 보인다.
import { formatExactTime } from '@/utils/dateText'
import { firstValue, parsePage } from '@/utils/searchQuery'

export const JOB_TYPES = [
  { value: 'BID', label: '공고' },
  { value: 'PRE_SPEC', label: '사전규격' },
  { value: 'BID_LIMIT', label: '제한 조건' },
]

export const STATUSES = [
  { value: 'RUNNING', label: '진행 중' },
  { value: 'SUCCESS', label: '성공' },
  { value: 'FAILED', label: '실패' },
]

const EMPTY = '-'

const labelOf = (list, value) => list.find((item) => item.value === value)?.label ?? EMPTY

export const jobTypeLabel = (value) => labelOf(JOB_TYPES, value)
export const statusLabel = (value) => labelOf(STATUSES, value)

// 주소 값이 정한 값과 정확히 같을 때만 쓴다 (소문자 · 공백 · 모르는 값은 전체로 본다. 서버 400을 부르지 않게)
function pick(list, value) {
  return list.some((item) => item.value === value) ? value : undefined
}

/**
 * 주소 쿼리 → 목록 조건.
 * @returns {{ page: number, jobType: string | undefined, status: string | undefined }}
 */
export function parseCollectLogQuery(query) {
  return {
    page: parsePage(firstValue(query, 'page')),
    jobType: pick(JOB_TYPES, firstValue(query, 'jobType')),
    status: pick(STATUSES, firstValue(query, 'status')),
  }
}

/** 목록 조건 → 주소 쿼리 (없는 값과 1쪽은 뺀다). */
export function toCollectLogQuery({ page, jobType, status }) {
  const query = {}
  if (jobType) query.jobType = jobType
  if (status) query.status = status
  if (page && page !== 1) query.page = String(page)
  return query
}

/** 시각 「YYYY.MM.DD HH:mm」(KST), 없거나 읽을 수 없으면 「-」 */
export function formatLogTime(value) {
  return formatExactTime(value) ?? EMPTY
}

/**
 * 수집 구간 「시작 ~ 끝」. 끝이 시작과 같은 날(KST)이면 끝은 HH:mm만. 한쪽이 없으면 그쪽을 「-」로, 둘 다 없으면 「-」.
 */
export function formatLogRange(start, end) {
  const from = formatExactTime(start)
  const to = formatExactTime(end)
  if (from === null && to === null) return EMPTY
  if (from !== null && to !== null && from.slice(0, 10) === to.slice(0, 10)) {
    return `${from} ~ ${to.slice(11)}`
  }
  return `${from ?? EMPTY} ~ ${to ?? EMPTY}`
}

/** 소요 시간: 60초 미만 「N초」, 그 이상 「N분 N초」(0초면 「N분」). null · 음수 · 숫자가 아니면 「-」 */
export function formatDuration(seconds) {
  if (typeof seconds !== 'number' || !Number.isFinite(seconds) || seconds < 0) return EMPTY
  const whole = Math.floor(seconds)
  if (whole < 60) return `${whole}초`
  const minutes = Math.floor(whole / 60)
  const rest = whole % 60
  return rest === 0 ? `${minutes}분` : `${minutes}분 ${rest}초`
}

/** 오류 「(코드) 내용」. 코드만 있으면 「(코드)」, 내용만 있으면 내용, 둘 다 없으면 「-」 */
export function formatLogError(code, message) {
  const c = typeof code === 'string' && code.trim() !== '' ? `(${code.trim()})` : ''
  const m = typeof message === 'string' ? message.trim() : ''
  const text = [c, m].filter(Boolean).join(' ')
  return text === '' ? EMPTY : text
}

/** 건수: 숫자면 그대로, 아니면 「-」 */
export function formatCount(value) {
  return typeof value === 'number' && Number.isFinite(value) ? String(value) : EMPTY
}
