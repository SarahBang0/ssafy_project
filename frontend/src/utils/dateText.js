// FR-BID-01.6·FR-BID-03.6 날짜 글자 (순수 함수).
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

/**
 * 수집 기준 시각 짧은 글자 (LNB 아래 기준 시각 상자, FR-MYPAGE-01.11).
 * @param {string|null} collectedAt 수집 일시(ISO 8601)
 * @returns {string|null} KST 「MM/DD HH:mm」, null·읽을 수 없으면 null
 */
export function formatCollectedShort(collectedAt) {
  const collected = toDate(collectedAt)
  if (collected === null) return null

  const p = kstParts(collected)
  return `${p.month}/${p.day} ${p.hour}:${p.minute}`
}

/**
 * 날짜·시각 글자 (「마감」 글자 없이 값만).
 * @param {string|Date|null} value 일시(ISO 8601 또는 Date)
 * @param {Date} now 현재 시각 (연도 표시 여부 판단용)
 * @returns {string|null} 「MM/DD (요일) HH:mm」, KST 연도가 now와 다르면 「YYYY/MM/DD (요일) HH:mm」, 읽을 수 없으면 null
 */
export function formatDateTime(value, now) {
  const date = toDate(value)
  if (date === null) return null

  const p = kstParts(date)
  const year = kstParts(now).year !== p.year ? `${p.year}/` : ''
  return `${year}${p.month}/${p.day} (${p.weekday}) ${p.hour}:${p.minute}`
}

// 마감 임박 기준 날수 (ddayUrgency로 DdayChip·BidDetailSummary가 쓴다).
const URGENT_DAYS = 3

/**
 * 마감 날수 글자의 강조 단계.
 * @param {string|null|undefined} dday formatDday가 돌려준 「D-day」「D-N」「마감」
 * @returns {'urgent'|'normal'|'closed'|null} 임박(D-day~D-3)·보통(D-4 이상)·마감, 모르는 글자·null은 null
 */
export function ddayUrgency(dday) {
  if (dday === '마감') return 'closed'
  if (dday === 'D-day') return 'urgent'
  const match = /^D-(\d+)$/.exec(dday ?? '')
  if (match === null) return null
  return Number(match[1]) <= URGENT_DAYS ? 'urgent' : 'normal'
}

/**
 * 사전규격 의견 마감 줄 글자.
 * @param {string|null} opinionCloseAt 의견 마감 일시(ISO 8601)
 * @param {Date} now 현재 시각 (연도 표시 여부 판단용)
 * @returns {string} 「의견 마감 MM/DD (요일)」, 해가 다르면 연도 포함, 읽을 수 없으면 「마감일 미정」
 */
export function formatOpinionDeadline(opinionCloseAt, now) {
  const close = toDate(opinionCloseAt)
  if (close === null) return '마감일 미정'

  const p = kstParts(close)
  const year = kstParts(now).year !== p.year ? `${p.year}/` : ''
  return `의견 마감 ${year}${p.month}/${p.day} (${p.weekday})`
}

// 「yyyy-MM-dd」: 월 01~12, 일 01~31 (그 달에 실제로 있는 날인지는 보지 않는다)
const REJOIN_DATE = /^(\d{4})-(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])$/

/**
 * 다시 가입할 수 있는 날짜 글자 (FR-USER-09.7). 글자를 나누기만 하고 Date로 바꾸지 않는다 (시간대 때문에 하루 밀리지 않게).
 * @param {unknown} value 서버가 준 「yyyy-MM-dd」 문자열
 * @returns {string|null} 「yyyy년 M월 d일」(월·일 앞 0 없음), 날짜 형식이 아니면 null
 */
export function formatRejoinDate(value) {
  if (typeof value !== 'string') return null
  const match = REJOIN_DATE.exec(value)
  if (match === null) return null
  return `${match[1]}년 ${Number(match[2])}월 ${Number(match[3])}일`
}

const MS_PER_MINUTE = 60_000
const MS_PER_HOUR = 3_600_000
// 이 날수 이상 지나면 「N일 전」 대신 날짜로 보인다
const RELATIVE_DAYS_LIMIT = 7

/** KST 연·월·일만 남긴 UTC 자정 시각(ms). 두 값을 빼면 시간대·DST에 기대지 않는 달력 날짜 차이가 된다. */
function kstDayMs(date) {
  const p = kstParts(date)
  return Date.UTC(Number(p.year), Number(p.month) - 1, Number(p.day))
}

/**
 * 목록의 상대 날짜 글자 (FR-BOARD-02.3). 모든 계산은 KST 기준.
 * @param {string|Date|null|undefined} value 글 쓴 시각(ISO 8601 또는 Date)
 * @param {Date} now 지금 시각
 * @returns {string|null} 「방금 전」「N분 전」「N시간 전」「어제」「N일 전」「MM.DD」「YYYY.MM.DD」, 읽을 수 없으면 null
 */
export function formatRelativeTime(value, now) {
  const date = toDate(value)
  if (date === null) return null

  // 1분 미만(미래 포함)은 날짜와 상관없이 「방금 전」, 60분 미만은 날짜가 달라도 「N분 전」
  const elapsedMs = now.getTime() - date.getTime()
  if (elapsedMs < MS_PER_MINUTE) return '방금 전'
  if (elapsedMs < MS_PER_HOUR) return `${Math.floor(elapsedMs / MS_PER_MINUTE)}분 전`

  // 60분 이상부터는 KST 달력 날짜 차이로 센다
  const days = (kstDayMs(now) - kstDayMs(date)) / MS_PER_DAY
  if (days === 0) return `${Math.floor(elapsedMs / MS_PER_HOUR)}시간 전`
  if (days === 1) return '어제'
  if (days < RELATIVE_DAYS_LIMIT) return `${days}일 전`

  const p = kstParts(date)
  const year = kstParts(now).year !== p.year ? `${p.year}.` : ''
  return `${year}${p.month}.${p.day}`
}

/**
 * 정확한 시각 글자 (목록 `<time title>`, FR-BOARD-02.4).
 * @param {string|Date|null|undefined} value 일시(ISO 8601 또는 Date)
 * @returns {string|null} KST 「YYYY.MM.DD HH:mm」, 읽을 수 없으면 null
 */
export function formatExactTime(value) {
  const date = toDate(value)
  if (date === null) return null

  const p = kstParts(date)
  return `${p.year}.${p.month}.${p.day} ${p.hour}:${p.minute}`
}

/**
 * 날짜 글자 (회사 구성원 가입일, FR-USER-07.22).
 * @param {string|Date|null|undefined} value 일시(ISO 8601 또는 Date)
 * @returns {string|null} KST 「YYYY.MM.DD」, 읽을 수 없으면 null
 */
export function formatExactDate(value) {
  const date = toDate(value)
  if (date === null) return null

  const p = kstParts(date)
  return `${p.year}.${p.month}.${p.day}`
}

/**
 * 월·일 짧은 글자 (관심 기관 줄의 팔로우한 날, FR-FOLLOW-03.10).
 * @param {string|Date|null|undefined} value 일시(ISO 8601 또는 Date)
 * @returns {string} KST 「MM/DD」, null·읽을 수 없으면 빈 글자
 */
export function formatMonthDay(value) {
  const date = toDate(value)
  if (date === null) return ''

  const p = kstParts(date)
  return `${p.month}/${p.day}`
}

const KST_OFFSET_MS = 9 * 3_600_000

/**
 * 이번 주가 끝나는 시각 (FR-BID-01.41 3번: 이번 주 마감 = KST 일요일 23:59:59까지).
 * 주는 월~일이다. 일요일이면 그날 끝이다. 시각은 시계(now)로만 정하고 실행 환경 시간대와 무관하다 (KST는 일광절약이 없다).
 * @param {Date} now 현재 시각
 * @returns {Date} 일요일 23:59:59.999 KST
 */
export function endOfKstWeek(now) {
  const kst = new Date(now.getTime() + KST_OFFSET_MS)
  const midnight = Date.UTC(kst.getUTCFullYear(), kst.getUTCMonth(), kst.getUTCDate())
  const daysToSunday = (7 - kst.getUTCDay()) % 7
  return new Date(midnight + (daysToSunday + 1) * MS_PER_DAY - 1 - KST_OFFSET_MS)
}
