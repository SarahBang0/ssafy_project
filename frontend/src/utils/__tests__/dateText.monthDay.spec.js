import process from 'node:process'
import { afterAll, beforeAll, describe, expect, it } from 'vitest'

import { formatMonthDay } from '../dateText.js'

// FR-FOLLOW-03.10 관심 기관 줄 「MM/DD 팔로우」의 날짜 글자. 실행 환경이 UTC여도 KST로 보인다.
describe('formatMonthDay (FR-FOLLOW-03.10)', () => {
  const originalTz = process.env.TZ

  beforeAll(() => {
    process.env.TZ = 'UTC'
  })

  afterAll(() => {
    if (originalTz === undefined) delete process.env.TZ
    else process.env.TZ = originalTz
  })

  it('KST 날짜 경계: 23:59:59는 그날, 00:00:00은 다음 날', () => {
    expect(formatMonthDay('2026-12-09T23:59:59+09:00')).toBe('12/09')
    expect(formatMonthDay('2026-12-10T00:00:00+09:00')).toBe('12/10')
  })

  it('Z 시각도 KST로 바꿔 날짜가 넘어간다', () => {
    expect(formatMonthDay('2026-12-09T15:00:00Z')).toBe('12/10')
  })

  it('한 자리 월·일은 0을 채운다', () => {
    expect(formatMonthDay('2027-01-02T10:00:00+09:00')).toBe('01/02')
  })

  it.each([[null], [undefined], ['abc']])('%s이면 빈 글자다', (value) => {
    expect(formatMonthDay(value)).toBe('')
  })
})
