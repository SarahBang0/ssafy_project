import { describe, expect, it } from 'vitest'

import { internalPath } from '@/utils/redirectPath'

// 로그인 뒤 돌아갈 주소 규칙 (USER.md FR-USER-02 정한 것 13번, FR-USER-10.7이 로그인 화면에서 꺼내 같이 쓴다)
describe('internalPath', () => {
  it.each([
    ['/bids/R26BK01736987', '/bids/R26BK01736987'],
    ['/me?tab=1', '/me?tab=1'],
    ['/', '/'],
  ])('%s → 그대로', (value, expected) => {
    expect(internalPath(value)).toBe(expected)
  })

  it.each([['//evil.com'], ['https://evil.com'], ['bids'], [''], [null], [undefined], [['/a']]])(
    '%s → null',
    (value) => {
      expect(internalPath(value)).toBeNull()
    },
  )
})
