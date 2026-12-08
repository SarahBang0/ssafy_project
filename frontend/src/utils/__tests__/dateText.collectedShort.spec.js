import process from 'node:process'
import { afterAll, beforeAll, describe, expect, it } from 'vitest'

import { formatCollectedShort } from '../dateText.js'

// FR-MYPAGE-01.11 LNB 「기준 시각 MM/DD HH:mm」 글자 (디자이너 검수 12/08). 실행 환경이 UTC여도 KST로 보인다.
describe('formatCollectedShort (FR-MYPAGE-01.11)', () => {
  const originalTz = process.env.TZ

  beforeAll(() => {
    process.env.TZ = 'UTC'
  })

  afterAll(() => {
    if (originalTz === undefined) delete process.env.TZ
    else process.env.TZ = originalTz
  })

  it('KST 시각을 「MM/DD HH:mm」로, 한 자리 월 · 일 · 시 · 분은 0을 채운다', () => {
    expect(formatCollectedShort('2026-12-08T10:00:00+09:00')).toBe('12/08 10:00')
    expect(formatCollectedShort('2027-01-02T03:04:00+09:00')).toBe('01/02 03:04')
  })

  it('UTC 값도 KST로 바꿔 보인다 (날짜가 넘어가는 때 포함)', () => {
    expect(formatCollectedShort('2026-12-03T01:05:00Z')).toBe('12/03 10:05')
    expect(formatCollectedShort('2026-12-31T15:30:00Z')).toBe('01/01 00:30')
    expect(formatCollectedShort(new Date('2026-12-08T01:00:00Z'))).toBe('12/08 10:00')
  })

  it.each([[null], [undefined], [''], ['읽을 수 없음']])('%s이면 null이다', (value) => {
    expect(formatCollectedShort(value)).toBeNull()
  })
})
