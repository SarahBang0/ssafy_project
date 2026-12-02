import { describe, expect, it } from 'vitest'

import { formatOpinionDeadline } from '../dateText.js'

// FR-WATCH-03.6 의견 마감 줄 글자 (docs/tdd/FR-WATCH-03/FR-WATCH-03.6.md 「의견 마감 MM/DD (요일)」 빈틈)

// 현재 시각: 2026-12-03 10:00 KST (목)
const NOW = new Date('2026-12-03T10:00:00+09:00')

describe('FR-WATCH-03.6 formatOpinionDeadline', () => {
  it('[O-1] 같은 해면 「의견 마감 MM/DD (요일)」다', () => {
    expect(formatOpinionDeadline('2026-12-04T10:00:00+09:00', NOW)).toBe('의견 마감 12/04 (금)')
  })

  it('[O-2] 해가 다르면 연도를 붙인다', () => {
    expect(formatOpinionDeadline('2027-01-04T10:00:00+09:00', NOW)).toBe(
      '의견 마감 2027/01/04 (월)',
    )
  })

  it('[O-3] KST 날짜로 센다 (UTC로는 전날이어도 KST 날짜)', () => {
    expect(formatOpinionDeadline('2026-12-04T00:30:00+09:00', NOW)).toBe('의견 마감 12/04 (금)')
  })

  it.each([
    ['null', null],
    ['undefined', undefined],
    ['읽을 수 없는 글자', 'abc'],
  ])('[O-4] %s이면 「마감일 미정」이다', (_label, value) => {
    expect(formatOpinionDeadline(value, NOW)).toBe('마감일 미정')
  })
})
