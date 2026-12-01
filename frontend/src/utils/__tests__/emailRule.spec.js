import { describe, expect, it } from 'vitest'

import { validateEmail } from '@/utils/emailRule'

// 길이 경계: 로컬 64자 + @ + 도메인 35자 = 100자, 도메인 36자면 101자
const LOCAL = 'a'.repeat(64)
const EMAIL_100 = `${LOCAL}@${'b'.repeat(31)}.com`
const EMAIL_101 = `${LOCAL}@${'b'.repeat(32)}.com`

describe('validateEmail', () => {
  it('길이 경계 입력은 의도한 글자 수다', () => {
    expect(EMAIL_100).toHaveLength(100)
    expect(EMAIL_101).toHaveLength(101)
  })

  it.each([
    ['', 'EMPTY'],
    ['   ', 'EMPTY'],
    ['\t\n', 'EMPTY'],
    [null, 'EMPTY'],
    [undefined, 'EMPTY'],
    ['abc', 'FORMAT'],
    ['a@', 'FORMAT'],
    ['@b', 'FORMAT'],
    ['@', 'FORMAT'],
    ['a b@c.com', 'FORMAT'],
    ['a@b@c', 'FORMAT'],
    [EMAIL_101, 'FORMAT'],
  ])('%j는 실패(%s)다', (value, reason) => {
    expect(validateEmail(value)).toBe(reason)
  })

  it.each([['a@b'], [' a@b.com '], [EMAIL_100], ['A@B.COM']])('%j는 통과다', (value) => {
    expect(validateEmail(value)).toBeNull()
  })

  it('길이는 글자(코드포인트) 수로 센다: 이모지 100개짜리는 통과, 101개는 실패', () => {
    expect(validateEmail(`${'😀'.repeat(98)}@b`)).toBeNull()
    expect(validateEmail(`${'😀'.repeat(99)}@b`)).toBe('FORMAT')
  })
})
