import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'

import { refresh } from '@/api/auth'
import router, { requireAuth } from '@/router'
import { useAuthStore } from '@/stores/auth'
import ForgotPasswordView from '@/views/ForgotPasswordView.vue'
import ResetPasswordView from '@/views/ResetPasswordView.vue'

vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

describe('비밀번호 찾기 라우트 (FR-USER-08.7)', () => {
  beforeEach(() => {
    vi.mocked(refresh).mockRejectedValue(new Error('쿠키 없음'))
  })
  afterEach(async () => {
    await router.replace('/')
  })

  it('/forgot-password가 ForgotPasswordView로 풀리고 로그인이 필요 없다', () => {
    const resolved = router.resolve('/forgot-password')

    expect(resolved.name).toBe('forgot-password')
    expect(resolved.matched[0].components.default).toBe(ForgotPasswordView)
    expect(resolved.meta.requiresAuth).toBeFalsy()
  })

  it('비로그인이면 그대로 연다', async () => {
    await router.push('/forgot-password')

    expect(router.currentRoute.value.path).toBe('/forgot-password')
  })

  it('로그인한 사람도 그대로 연다 (실제 라우터, 로그인 메인으로 보내지 않는다)', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await router.push('/forgot-password')

    expect(router.currentRoute.value.path).toBe('/forgot-password')
  })

  it('로그인 상태에서 requireAuth({ path: "/forgot-password", meta: {} })는 true다', () => {
    useAuthStore().setLogin({ accessToken: 'a', member })

    expect(requireAuth({ path: '/forgot-password', meta: {} })).toBe(true)
    expect(requireAuth({ path: '/login', meta: {} })).toEqual({ path: '/' })
  })
})

describe('새 비밀번호 라우트 (FR-USER-08.8)', () => {
  beforeEach(() => {
    vi.mocked(refresh).mockRejectedValue(new Error('쿠키 없음'))
  })
  afterEach(async () => {
    await router.replace('/')
  })

  it('/reset-password가 ResetPasswordView로 풀리고 로그인이 필요 없다', () => {
    const resolved = router.resolve('/reset-password?token=T')

    expect(resolved.name).toBe('reset-password')
    expect(resolved.matched[0].components.default).toBe(ResetPasswordView)
    expect(resolved.meta.requiresAuth).toBeFalsy()
  })

  it('로그인한 사람도 그대로 연다 (실제 라우터)', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await router.push('/reset-password')

    expect(router.currentRoute.value.path).toBe('/reset-password')
  })

  it('로그인 상태에서 requireAuth({ path: "/reset-password", meta: {} })는 true다', () => {
    useAuthStore().setLogin({ accessToken: 'a', member })

    expect(requireAuth({ path: '/reset-password', meta: {} })).toBe(true)
  })
})
