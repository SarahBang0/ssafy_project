// FR-USER-07.11 개인 회원 메뉴 이름 · 역할 표시 (순수 함수)
import { describe, expect, it } from 'vitest'

import { companyMenuNames } from '@/utils/memberMenu'
import { formatRole } from '@/utils/roleText'

describe('companyMenuNames (FR-USER-07.11)', () => {
  it.each([
    [
      '복원 중',
      { isRestoring: true, isLoggedIn: false, memberType: null },
      ['우리 회사', '회사 프로필', true],
    ],
    [
      '로그인했지만 회원 종류를 받기 전',
      { isRestoring: false, isLoggedIn: true, memberType: null },
      ['우리 회사', '회사 프로필', true],
    ],
    [
      '개인 회원',
      { isRestoring: false, isLoggedIn: true, memberType: 'PERSONAL' },
      ['내 조건', '내 프로필', false],
    ],
    [
      '기업 회원',
      { isRestoring: false, isLoggedIn: true, memberType: 'COMPANY' },
      ['우리 회사', '회사 프로필', false],
    ],
  ])('[1][2] %s → 제목 · 첫 항목 · 자리만 잡는지', (_, auth, [title, profile, pending]) => {
    expect(companyMenuNames(auth)).toEqual({ title, profile, pending })
  })

  it('[3] 개인 회원의 역할 글자는 역할 코드와 관계없이 「개인 회원」이고, 기업 회원 · 받기 전은 그대로다', () => {
    expect(formatRole('OWNER', 'PERSONAL')).toBe('개인 회원')
    expect(formatRole('OWNER', 'COMPANY')).toBe('대표')
    expect(formatRole('MEMBER', null)).toBe('구성원')
  })
})
