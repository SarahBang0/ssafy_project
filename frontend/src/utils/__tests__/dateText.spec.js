import process from 'node:process'
import { afterAll, beforeAll, describe, expect, it } from 'vitest'
import {
  ddayUrgency,
  formatCollectedAt,
  formatDateTime,
  formatDeadline,
  formatDday,
  endOfKstWeek,
} from '../dateText.js'

// FR-BID-01.6 날짜 글자, FR-BID-03.6 상세 글자 함수 (docs/tdd/FR-BID-03/FR-BID-03.6.md 케이스 1~5·9·10)

// 현재 시각: 2026-12-03 10:00 KST (목)
const NOW = new Date('2026-12-03T10:00:00+09:00')

// 실행 환경 시간대가 UTC여도 KST여도 같은 글자가 나와야 한다 (정한 것 16번)
describe.each(['UTC', 'Asia/Seoul'])('실행 환경 시간대 %s', (tz) => {
  const originalTz = process.env.TZ

  beforeAll(() => {
    process.env.TZ = tz
  })

  afterAll(() => {
    if (originalTz === undefined) {
      delete process.env.TZ
    } else {
      process.env.TZ = originalTz
    }
  })

  it(`[시간대 확인] 실행 환경 시간대가 ${tz}로 바뀌어 있다`, () => {
    const expectedOffset = tz === 'UTC' ? 0 : -540
    expect(new Date('2026-12-03T00:00:00Z').getTimezoneOffset()).toBe(expectedOffset)
  })

  describe('formatDday', () => {
    it('[1] 마감이 오늘 17:00이면 「D-day」다', () => {
      expect(formatDday('2026-12-03T17:00:00+09:00', NOW)).toBe('D-day')
    })

    it('[2] 마감이 지금과 같은 정각이면 「D-day」다', () => {
      expect(formatDday('2026-12-03T10:00:00+09:00', NOW)).toBe('D-day')
    })

    it('[3] 마감이 1분 지났으면 「마감」이다', () => {
      expect(formatDday('2026-12-03T09:59:00+09:00', NOW)).toBe('마감')
    })

    it.each([
      ['2026-12-04T00:00:00+09:00', 'D-1'],
      ['2026-12-06T23:59:00+09:00', 'D-3'],
    ])('[4] 마감이 %s이면 「%s」다', (closeAt, expected) => {
      expect(formatDday(closeAt, NOW)).toBe(expected)
    })

    it.each([
      ['null', null],
      ['읽을 수 없는 글자', 'abc'],
    ])('[5] 마감이 %s이면 null이다', (_label, closeAt) => {
      expect(formatDday(closeAt, NOW)).toBeNull()
    })

    it('[6] 현재가 KST 12/03 00:30이고 마감이 같은 날 23:00이면 「D-day」다 (UTC 날짜로 세지 않는다)', () => {
      const now = new Date('2026-12-02T15:30:00Z')
      expect(formatDday('2026-12-03T23:00:00+09:00', now)).toBe('D-day')
    })
  })

  describe('formatDeadline', () => {
    it.each([
      ['+09:00 문자열', '2026-12-03T17:00:00+09:00', '마감 12/03 (목) 17:00'],
      ['Z 문자열(KST로 바꿔 날짜가 넘어간다)', '2026-12-03T16:00:00Z', '마감 12/04 (금) 01:00'],
    ])('[7] 마감이 %s이면 KST 마감 줄로 만든다', (_label, closeAt, expected) => {
      expect(formatDeadline(closeAt, NOW)).toBe(expected)
    })

    it('[8] 마감이 현재와 다른 해이면 연도를 붙인다', () => {
      expect(formatDeadline('2027-01-05T17:00:00+09:00', NOW)).toBe('마감 2027/01/05 (화) 17:00')
    })

    it('[9] 현재가 KST 2027-01-01이면 2027-01-05 마감에는 연도를 붙이지 않는다 (UTC 연도로 비교하지 않는다)', () => {
      const now = new Date('2026-12-31T15:30:00Z')
      expect(formatDeadline('2027-01-05T17:00:00+09:00', now)).toBe('마감 01/05 (화) 17:00')
    })

    it.each([
      ['null', null],
      ['읽을 수 없는 글자', 'abc'],
    ])('[10] 마감이 %s이면 「마감일 미정」이다', (_label, closeAt) => {
      expect(formatDeadline(closeAt, NOW)).toBe('마감일 미정')
    })
  })

  describe('formatCollectedAt', () => {
    it.each([
      ['+09:00 문자열', '2026-12-03T10:00:00+09:00', '12월 3일 10:00 기준'],
      ['Z 문자열(KST로 바꿔 09:05가 된다)', '2026-12-03T00:05:00Z', '12월 3일 09:05 기준'],
    ])(
      '[11] 기준 시각이 %s이면 KST 「M월 D일 HH:mm 기준」이다',
      (_label, collectedAt, expected) => {
        expect(formatCollectedAt(collectedAt)).toBe(expected)
      },
    )

    it('[12] 기준 시각이 null이면 null이다', () => {
      expect(formatCollectedAt(null)).toBeNull()
    })
  })

  describe('formatDateTime', () => {
    it.each([
      ['오늘 17:00', '2026-12-03T17:00:00+09:00', '12/03 (목) 17:00'],
      ['내일 11:00', '2026-12-04T11:00:00+09:00', '12/04 (금) 11:00'],
      ['지난 시각(「마감」 글자가 붙지 않는다)', '2026-12-03T09:59:00+09:00', '12/03 (목) 09:59'],
    ])('[1] 값이 %s이면 「%s」다', (_label, value, expected) => {
      expect(formatDateTime(value, NOW)).toBe(expected)
    })

    it('[2] Z 문자열(UTC 날짜는 12/03)은 KST로 바꿔 「12/04 (금) 01:00」이다', () => {
      expect(formatDateTime('2026-12-03T16:00:00Z', NOW)).toBe('12/04 (금) 01:00')
    })

    it('[3] 현재와 다른 해이면 연도를 붙여 「2027/01/05 (화) 17:00」이다', () => {
      expect(formatDateTime('2027-01-05T17:00:00+09:00', NOW)).toBe('2027/01/05 (화) 17:00')
    })

    it('[4] 현재가 KST 2027-01-01이면 2027-01-05 값에는 연도를 붙이지 않는다 (UTC 연도로 비교하지 않는다)', () => {
      const now = new Date('2026-12-31T15:30:00Z')
      expect(formatDateTime('2027-01-05T17:00:00+09:00', now)).toBe('01/05 (화) 17:00')
    })

    it.each([
      ['null', null],
      ['읽을 수 없는 글자', 'abc'],
    ])('[5] 값이 %s이면 null이다', (_label, value) => {
      expect(formatDateTime(value, NOW)).toBe(null)
    })
  })

  describe('ddayUrgency', () => {
    it.each([['D-day'], ['D-1'], ['D-3']])("[9] 「%s」는 'urgent'다", (dday) => {
      expect(ddayUrgency(dday)).toBe('urgent')
    })

    it.each([['D-4'], ['D-10']])("[9] 「%s」는 'normal'이다", (dday) => {
      expect(ddayUrgency(dday)).toBe('normal')
    })

    it("[9] 「마감」은 'closed'다", () => {
      expect(ddayUrgency('마감')).toBe('closed')
    })

    it('[9] null이면 null이다', () => {
      expect(ddayUrgency(null)).toBe(null)
    })

    it.each([
      ['빈 글자', ''],
      ['「D-」', 'D-'],
      ['모르는 글자', 'abc'],
      ['undefined', undefined],
    ])('[10] %s이면 null이다', (_label, dday) => {
      expect(ddayUrgency(dday)).toBe(null)
    })
  })
})

// FR-BID-01.41 3: 이번 주 끝 = KST 일요일 23:59:59 (월~일 주). 시각은 시계로만 정한다
describe('endOfKstWeek (FR-BID-01.41)', () => {
  it('평일 · 토요일 · 일요일 어느 때든 그 주 일요일 23:59:59.999 KST이고, 월요일 0시는 다음 주다', () => {
    const end = (iso) => endOfKstWeek(new Date(iso)).toISOString()
    // 일요일 2026-12-13 23:59:59.999 KST = 14:59:59.999 UTC
    expect(end('2026-12-08T10:00:00+09:00')).toBe('2026-12-13T14:59:59.999Z')
    expect(end('2026-12-12T23:59:59+09:00')).toBe('2026-12-13T14:59:59.999Z')
    expect(end('2026-12-13T00:00:00+09:00')).toBe('2026-12-13T14:59:59.999Z')
    expect(end('2026-12-13T23:59:59+09:00')).toBe('2026-12-13T14:59:59.999Z')
    expect(end('2026-12-14T00:00:00+09:00')).toBe('2026-12-20T14:59:59.999Z')
    // UTC로는 일요일 15:00 = KST 월요일 0시 → 다음 주
    expect(end('2026-12-13T15:00:00Z')).toBe('2026-12-20T14:59:59.999Z')
  })
})
