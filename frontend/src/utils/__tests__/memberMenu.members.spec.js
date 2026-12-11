// FR-USER-07.22 「회사 구성원」 항목을 보일지 (순수 함수)
import { describe, expect, it } from 'vitest'

import { showCompanyMembers } from '../memberMenu'

describe('showCompanyMembers (FR-USER-07.22)', () => {
  it('[5] 기업 회원으로 확정됐을 때만 true, 개인 · 받기 전 · 복원 중 · 비로그인은 false', () => {
    const auth = (isRestoring, isLoggedIn, memberType) => ({ isRestoring, isLoggedIn, memberType })

    expect(showCompanyMembers(auth(false, true, 'COMPANY'))).toBe(true)
    expect(showCompanyMembers(auth(false, true, 'PERSONAL'))).toBe(false)
    expect(showCompanyMembers(auth(false, true, null))).toBe(false)
    expect(showCompanyMembers(auth(true, true, 'COMPANY'))).toBe(false)
    expect(showCompanyMembers(auth(false, false, null))).toBe(false)
  })
})
