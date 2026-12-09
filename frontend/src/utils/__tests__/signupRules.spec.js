import { describe, expect, it } from 'vitest'

import {
  validateSignupCompanyName,
  validateSignupEmail,
  validateSignupName,
  validateSignupPassword,
  validateSignupPasswordConfirm,
} from '@/utils/signupRules'

// FR-MYPAGE-01.17: 화면 글이 하십시오체로 바뀌어 기대 글자를 고침 (확인하는 규칙은 그대로)
const EMAIL_MESSAGE = '이메일 형식이 올바르지 않습니다'
const PASSWORD_MESSAGE = '비밀번호는 8~64자, 영문과 숫자를 포함해야 합니다'
const CONFIRM_MESSAGE = '비밀번호가 서로 달라요'
const NAME_MESSAGE = '이름은 1~50자로 입력해 주세요'
const COMPANY_MESSAGE = '회사명은 1~100자로 입력해 주세요'

// 이메일 길이 경계: 로컬 64자 + @ + 도메인 35자 = 100자, 도메인 36자면 101자
const LOCAL = 'a'.repeat(64)
const EMAIL_100 = `${LOCAL}@${'b'.repeat(31)}.com`
const EMAIL_101 = `${LOCAL}@${'b'.repeat(32)}.com`

describe('validateSignupEmail', () => {
  it('길이 경계 입력은 의도한 글자 수다', () => {
    expect(EMAIL_100).toHaveLength(100)
    expect(EMAIL_101).toHaveLength(101)
  })

  it.each([
    [''],
    ['   '],
    [undefined],
    ['abc'],
    ['a@'],
    ['@b'],
    ['a b@c.com'],
    ['a@b@c'],
    [EMAIL_101],
  ])('%j는 실패다 (빈 값도 형식 문구)', (value) => {
    expect(validateSignupEmail(value)).toBe(EMAIL_MESSAGE)
  })

  it.each([['a@b'], [' a@b.com '], [EMAIL_100]])('%j는 통과다', (value) => {
    expect(validateSignupEmail(value)).toBeNull()
  })
})

describe('validateSignupPassword', () => {
  it.each([
    ['7자', 'abc1234'.slice(0, 7)],
    ['65자', 'a1'.repeat(32) + 'a'],
    ['숫자만', '12345678'],
    ['영문만', 'abcdefgh'],
    ['빈 값', ''],
    ['한글 포함', 'abc1234한'],
    ['이모지 포함', 'abc1234😀'],
    ['탭 포함', 'abc1234\t'],
    ['줄바꿈 포함', 'abc1234\n'],
    ['DEL(0x7F) 포함', 'abc1234\x7f'],
    ['undefined', undefined],
  ])('%s는 실패다', (_name, value) => {
    expect(validateSignupPassword(value)).toBe(PASSWORD_MESSAGE)
  })

  it.each([
    ['8자', 'abc12345'],
    ['64자', 'a1'.repeat(32)],
    ['공백 포함', 'abc 1234'],
    ['특수문자 포함', 'abc1234!@#'],
    ['앞뒤 공백 포함(그대로 센다)', ' abc1234 '],
  ])('%s는 통과다', (_name, value) => {
    expect(validateSignupPassword(value)).toBeNull()
  })

  it('길이 경계 입력은 의도한 글자 수다', () => {
    expect('abc1234'.slice(0, 7)).toHaveLength(7)
    expect('a1'.repeat(32) + 'a').toHaveLength(65)
    expect('a1'.repeat(32)).toHaveLength(64)
  })
})

describe('validateSignupName', () => {
  it.each([
    ['빈 값', ''],
    ['공백뿐', '   '],
    ['전각 공백뿐', '　　'],
    ['trim 뒤 51자', ` ${'가'.repeat(51)} `],
    ['이모지 51개', '😀'.repeat(51)],
  ])('%s는 실패다', (_name, value) => {
    expect(validateSignupName(value)).toBe(NAME_MESSAGE)
  })

  it.each([
    ['한글 50자', '가'.repeat(50)],
    ['이모지 50개', '😀'.repeat(50)],
    ['전각 공백·앞뒤 공백 포함 이름', '　홍길동 '],
  ])('%s는 통과다', (_name, value) => {
    expect(validateSignupName(value)).toBeNull()
  })
})

describe('validateSignupCompanyName', () => {
  it.each([
    ['빈 값', ''],
    ['공백뿐', '   '],
    ['trim 뒤 101자', ` ${'가'.repeat(101)} `],
  ])('%s는 실패다', (_name, value) => {
    expect(validateSignupCompanyName(value)).toBe(COMPANY_MESSAGE)
  })

  it.each([
    ['100자', '가'.repeat(100)],
    ['앞뒤 공백 포함 회사명', ' 가나다건설 '],
  ])('%s는 통과다', (_name, value) => {
    expect(validateSignupCompanyName(value)).toBeNull()
  })
})

describe('validateSignupPasswordConfirm', () => {
  it.each([
    ['abc12345', 'abc12345 '],
    ['abc12345', ''],
  ])('비밀번호 %j / 확인 %j는 서로 다르다', (password, confirm) => {
    expect(validateSignupPasswordConfirm(password, confirm)).toBe(CONFIRM_MESSAGE)
  })

  it.each([
    ['abc12345', 'abc12345'],
    [' abc1234 ', ' abc1234 '],
  ])('비밀번호 %j / 확인 %j는 같아서 통과다', (password, confirm) => {
    expect(validateSignupPasswordConfirm(password, confirm)).toBeNull()
  })
})
