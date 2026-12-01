import { describe, expect, it } from 'vitest'

import { formatRole } from '@/utils/roleText'

// FR-USER-05.8 [5] 역할 글자
describe('formatRole (FR-USER-05.8)', () => {
  it.each([
    ['OWNER', '대표'],
    ['MEMBER', '구성원'],
    ['USER', '-'],
    ['owner', '-'],
    ['', '-'],
    [null, '-'],
    [undefined, '-'],
    [1, '-'],
    ['toString', '-'],
  ])('[5] %j는 %s로 보인다', (role, text) => {
    expect(formatRole(role)).toBe(text)
  })
})
