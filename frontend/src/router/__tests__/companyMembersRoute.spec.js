// FR-USER-07.22 /company/members 라우트
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { refresh } from '@/api/auth'
import router from '@/router'
import CompanyMembersView from '@/views/CompanyMembersView.vue'

vi.mock('@/api/auth')

describe('회사 구성원 라우트 (FR-USER-07.22)', () => {
  beforeEach(() => {
    vi.mocked(refresh).mockRejectedValue(new Error('쿠키 없음'))
  })
  afterEach(async () => {
    await router.replace('/')
  })

  it('[연결] company-members 이름 · 우리 회사 묶음 · 로그인 필요이고, 비로그인은 /login?redirect=/company/members로 간다', async () => {
    const resolved = router.resolve('/company/members')
    expect(resolved.name).toBe('company-members')
    expect(resolved.matched[0].components.default).toBe(CompanyMembersView)
    expect(resolved.meta).toMatchObject({ requiresAuth: true, section: 'company' })

    await router.push('/company/members')

    const route = router.currentRoute.value
    expect(route.path).toBe('/login')
    expect(route.query.redirect).toBe('/company/members')
  })
})
