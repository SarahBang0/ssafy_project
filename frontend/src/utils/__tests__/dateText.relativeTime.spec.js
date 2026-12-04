import process from 'node:process'
import { afterAll, beforeAll, describe, expect, it } from 'vitest'

import { formatRelativeTime } from '../dateText.js'

// FR-BOARD-02.3 목록의 상대 날짜 글자 (docs/tdd/FR-BOARD-02/FR-BOARD-02.3.md 케이스 1~10)
// 시각은 모두 KST(+09:00)로 적는다.
const at = (text) => new Date(`${text}+09:00`)

describe('formatRelativeTime (FR-BOARD-02.3)', () => {
  // 기준 1: 실행 환경이 UTC여도 KST로 계산한다. 로컬 PC(KST)에서도 UTC로 고정해 돌린다.
  const originalTz = process.env.TZ

  beforeAll(() => {
    process.env.TZ = 'UTC'
  })

  afterAll(() => {
    if (originalTz === undefined) {
      delete process.env.TZ
    } else {
      process.env.TZ = originalTz
    }
  })

  it('[1] 59초 전은 「방금 전」, 60초 전은 「1분 전」이다', () => {
    const now = at('2026-12-04T15:00:00')

    expect(formatRelativeTime('2026-12-04T14:59:01+09:00', now)).toBe('방금 전')
    expect(formatRelativeTime(at('2026-12-04T14:59:01'), now)).toBe('방금 전')
    expect(formatRelativeTime('2026-12-04T14:59:00+09:00', now)).toBe('1분 전')
  })

  it('[2] 59분 59초 전은 「59분 전」, 60분 전은 「1시간 전」이다', () => {
    const now = at('2026-12-04T15:00:00')

    expect(formatRelativeTime('2026-12-04T14:00:01+09:00', now)).toBe('59분 전')
    expect(formatRelativeTime('2026-12-04T14:00:00+09:00', now)).toBe('1시간 전')
  })

  it('[3] 같은 날이면 흐른 시간을 내려 「N시간 전」이다', () => {
    expect(formatRelativeTime('2026-12-04T13:01:00+09:00', at('2026-12-04T15:00:00'))).toBe(
      '1시간 전',
    )
    expect(formatRelativeTime('2026-12-04T00:00:00+09:00', at('2026-12-04T23:59:00'))).toBe(
      '23시간 전',
    )
  })

  it('[4] 날짜가 바뀌는 자정에는 23:59 「1분 전」, 23:01 「59분 전」, 23:00 「어제」다', () => {
    const now = at('2026-12-04T00:00:00')

    expect(formatRelativeTime('2026-12-03T23:59:00+09:00', now)).toBe('1분 전')
    expect(formatRelativeTime('2026-12-03T23:01:00+09:00', now)).toBe('59분 전')
    expect(formatRelativeTime('2026-12-03T23:00:00+09:00', now)).toBe('어제')
  })

  it('[5] KST 달력으로 어제 00:00은 「어제」, 그제 23:59는 「2일 전」이다', () => {
    const now = at('2026-12-04T10:00:00')

    expect(formatRelativeTime('2026-12-03T00:00:00+09:00', now)).toBe('어제')
    expect(formatRelativeTime('2026-12-02T23:59:00+09:00', now)).toBe('2일 전')
  })

  it('[6] 6일 전까지는 「N일 전」, 7일 전부터는 「MM.DD」다', () => {
    const now = at('2026-12-10T10:00:00')

    expect(formatRelativeTime('2026-12-04T00:00:00+09:00', now)).toBe('6일 전')
    expect(formatRelativeTime('2026-12-03T23:59:00+09:00', now)).toBe('12.03')
  })

  it('[7] 해가 바뀌어도 2일 전은 「N일 전」, 7일 이상이면서 해가 다르면 「YYYY.MM.DD」다', () => {
    expect(formatRelativeTime('2026-12-31T12:00:00+09:00', at('2027-01-02T10:00:00'))).toBe(
      '2일 전',
    )
    expect(formatRelativeTime('2026-12-31T23:59:00+09:00', at('2027-01-08T10:00:00'))).toBe(
      '2026.12.31',
    )
  })

  it('[8] 흐른 시간이 3일이 안 돼도 KST 날짜 차이가 3이면 「3일 전」이다', () => {
    expect(formatRelativeTime('2026-12-01T23:59:00+09:00', at('2026-12-04T00:01:00'))).toBe(
      '3일 전',
    )
  })

  it('[9] 미래 시각은 얼마나 앞서든 「방금 전」이다', () => {
    const now = at('2026-12-04T15:00:00')

    expect(formatRelativeTime('2026-12-04T15:00:30+09:00', now)).toBe('방금 전')
    expect(formatRelativeTime('2026-12-07T15:00:00+09:00', now)).toBe('방금 전')
  })

  it('[10] null·undefined·읽을 수 없는 글자는 null이다', () => {
    const now = at('2026-12-04T15:00:00')

    expect(formatRelativeTime(null, now)).toBeNull()
    expect(formatRelativeTime(undefined, now)).toBeNull()
    expect(formatRelativeTime('abc', now)).toBeNull()
  })
})
