import process from 'node:process'
import { describe, expect, it } from 'vitest'

import { formatRejoinDate } from '../dateText.js'

// FR-USER-09.7 다시 가입할 수 있는 날짜 글자 (USER.md FR-USER-09 정한 것 12번, 09.7 「날짜로 보는 값」)

describe('FR-USER-09.7 formatRejoinDate', () => {
  it.each([
    ['2027-01-02', '2027년 1월 2일'],
    ['2027-10-09', '2027년 10월 9일'],
    ['2028-02-29', '2028년 2월 29일'],
    ['2026-12-31', '2026년 12월 31일'],
    ['2027-01-01', '2027년 1월 1일'],
  ])('[R-1] %s는 월·일 앞의 0을 없애 「%s」로 쓴다', (value, expected) => {
    expect(formatRejoinDate(value)).toBe(expected)
  })

  it.each([
    ['null', null],
    ['undefined', undefined],
    ['빈 글자', ''],
    ['0이 빠진 날짜', '2027-1-2'],
    ['앞 공백', ' 2027-01-02'],
    ['뒤 공백', '2027-01-02 '],
    ['시각이 붙은 값', '2027-01-02T00:00:00'],
    ['월이 13', '2027-13-40'],
    ['월이 00', '2027-00-10'],
    ['일이 00', '2027-01-00'],
    ['일이 32', '2027-01-32'],
    ['슬래시', '2027/01/02'],
    ['숫자', 20270102],
    ['객체', { rejoinableOn: '2027-01-02' }],
    ['문자열 하나가 든 배열', ['2027-01-02']],
  ])('[R-2] 날짜가 아닌 값(%s)은 null이다', (_label, value) => {
    expect(formatRejoinDate(value)).toBeNull()
  })

  it('[R-3] 시간대와 상관없이 글자를 나누기만 한다 (하루 밀리지 않는다)', () => {
    const originalTz = process.env.TZ
    try {
      process.env.TZ = 'America/Los_Angeles'
      expect(formatRejoinDate('2027-01-02')).toBe('2027년 1월 2일')
      process.env.TZ = 'Pacific/Kiritimati'
      expect(formatRejoinDate('2027-01-02')).toBe('2027년 1월 2일')
    } finally {
      if (originalTz === undefined) delete process.env.TZ
      else process.env.TZ = originalTz
    }
  })
})
