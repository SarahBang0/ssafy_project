// FR-BID-01.6 날짜 글자 (순수 함수).
// 실행 환경 시간대와 무관하게 KST 부분(연·월·일·시·분·요일)으로만 계산한다.

const MS_PER_DAY = 86_400_000

// 한 번 만들어 다시 쓴다. h23: 자정을 「24:00」이 아닌 「00:00」으로 만든다.
const kstFormatter = new Intl.DateTimeFormat('ko-KR', {
  timeZone: 'Asia/Seoul',
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  weekday: 'short',
  hourCycle: 'h23',
})

/** 날짜 값(ISO 문자열·Date)을 Date로 바꾼다. null·읽을 수 없는 값은 null. */
function toDate(value) {
  if (value === null || value === undefined) return null
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? null : date
}

/** Date를 KST의 연·월·일·시·분·요일 문자열 부분으로 나눈다. */
function kstParts(date) {
  const parts = {}
  for (const { type, value } of kstFormatter.formatToParts(date)) {
    parts[type] = value
  }
  return parts
}

/**
 * 마감까지 남은 날수 글자.
 * @param {string|null} closeAt 마감 일시(ISO 8601)
 * @param {Date} now 현재 시각
 * @returns {string|null} 「D-day」「D-N」「마감」, 읽을 수 없으면 null
 */
export function formatDday(closeAt, now) {
  const close = toDate(closeAt)
  if (close === null) return null
  if (now.getTime() > close.getTime()) return '마감'

  // KST 연·월·일로 만든 UTC 자정끼리 빼면 시간대·DST에 기대지 않는다.
  const toDayMs = (date) => {
    const p = kstParts(date)
    return Date.UTC(Number(p.year), Number(p.month) - 1, Number(p.day))
  }
  const days = (toDayMs(close) - toDayMs(now)) / MS_PER_DAY
  return days === 0 ? 'D-day' : `D-${days}`
}

/**
 * 마감 줄 글자.
 * @param {string|null} closeAt 마감 일시(ISO 8601)
 * @param {Date} now 현재 시각 (연도 표시 여부 판단용)
 * @returns {string} 「마감 MM/DD (요일) HH:mm」, 해가 다르면 연도 포함, 읽을 수 없으면 「마감일 미정」
 */
export function formatDeadline(closeAt, now) {
  const close = toDate(closeAt)
  if (close === null) return '마감일 미정'

  const p = kstParts(close)
  const year = kstParts(now).year !== p.year ? `${p.year}/` : ''
  return `마감 ${year}${p.month}/${p.day} (${p.weekday}) ${p.hour}:${p.minute}`
}

/**
 * 수집 기준 시각 글자.
 * @param {string|null} collectedAt 수집 일시(ISO 8601)
 * @returns {string|null} 「M월 D일 HH:mm 기준」, null·읽을 수 없으면 null
 */
export function formatCollectedAt(collectedAt) {
  const collected = toDate(collectedAt)
  if (collected === null) return null

  const p = kstParts(collected)
  return `${Number(p.month)}월 ${Number(p.day)}일 ${p.hour}:${p.minute} 기준`
}

export function formatDateTime() {
  return undefined
}

export function ddayUrgency() {
  return undefined
}
