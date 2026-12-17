import { describe, expect, it } from 'vitest'

import { formatIsoDate, parseIsoDate } from '@/utils/isoDate'

// FR-BID-02.33: 날짜 칸 달력의 글자 ↔ Date 변환. 시간대 때문에 하루가 밀리지 않아야 한다.
describe('isoDate (FR-BID-02.33)', () => {
  it('formatIsoDate: 기기 시간대의 그날을 YYYY-MM-DD로 (0시 · 23:59 모두 같은 날, 한 자리는 0을 채움)', () => {
    expect(formatIsoDate(new Date(2026, 11, 3))).toBe('2026-12-03')
    expect(formatIsoDate(new Date(2026, 0, 1, 0, 0, 0))).toBe('2026-01-01')
    expect(formatIsoDate(new Date(2026, 0, 1, 23, 59, 59))).toBe('2026-01-01')
  })

  it('parseIsoDate: 로컬 그날 0시로 읽고 되돌려도 같은 글자 (하루 밀림 없음)', () => {
    for (const text of ['2026-12-03', '2026-01-01', '2026-12-31', '2028-02-29']) {
      const date = parseIsoDate(text)
      expect([date.getFullYear(), date.getMonth() + 1, date.getDate()]).toEqual(
        text.split('-').map(Number),
      )
      expect(date.getHours()).toBe(0)
      expect(formatIsoDate(date)).toBe(text)
    }
  })

  it('형식이 틀리거나 없는 날이면 null · 빈 글자', () => {
    for (const text of [
      '',
      undefined,
      null,
      '2026-2-3',
      '2026/12/03',
      '2026-02-30',
      '2026-13-01',
    ]) {
      expect(parseIsoDate(text)).toBeNull()
    }
    expect(formatIsoDate(null)).toBe('')
    expect(formatIsoDate(new Date('x'))).toBe('')
  })
})
