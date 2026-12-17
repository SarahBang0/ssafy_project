// 날짜 칸 달력(FR-BID-02.33): 「YYYY-MM-DD」 글자 ↔ 달력이 쓰는 Date.
// 기기 시간대의 그날 0시로만 다룬다. Date.toISOString()은 UTC로 바꿔 한국 0시가 전날로 밀리므로 쓰지 않는다.

const ISO_DATE = /^(\d{4})-(\d{2})-(\d{2})$/

// 「2026-12-03」 → 그날 0시(로컬) Date. 형식이 틀리거나 없는 날(2026-02-30)이면 null
export function parseIsoDate(text) {
  const match = ISO_DATE.exec(text ?? '')
  if (!match) return null
  const [year, month, day] = [Number(match[1]), Number(match[2]), Number(match[3])]
  const date = new Date(year, month - 1, day)
  if (date.getFullYear() !== year || date.getMonth() !== month - 1 || date.getDate() !== day) {
    return null
  }
  return date
}

// Date → 「YYYY-MM-DD」 (기기 시간대 기준 그날). 날짜가 아니면 빈 글자
export function formatIsoDate(date) {
  if (!(date instanceof Date) || Number.isNaN(date.getTime())) return ''
  const pad = (n, length = 2) => String(n).padStart(length, '0')
  return `${pad(date.getFullYear(), 4)}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}
