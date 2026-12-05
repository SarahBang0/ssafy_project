import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'

import { refresh } from '@/api/auth'
import router from '@/router'
import LoginView from '@/views/LoginView.vue'

vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

describe('로그인 라우트 (FR-USER-02.9)', () => {
  // 이동마다 앱 시작 복구가 불리므로 기본은 비로그인(쿠키 없음)으로 둔다
  beforeEach(() => {
    vi.mocked(refresh).mockRejectedValue(new Error('쿠키 없음'))
  })
  afterEach(async () => {
    await router.replace('/')
  })

  it('[1] /login이 login 이름의 LoginView로 풀리고 로그인이 필요 없다', () => {
    const resolved = router.resolve('/login')

    expect(resolved.name).toBe('login')
    expect(resolved.matched[0].components.default).toBe(LoginView)
    expect(resolved.meta.requiresAuth).toBeFalsy()
  })

  it('[1] 비로그인이면 /login을 그대로 연다', async () => {
    vi.mocked(refresh).mockRejectedValue(new Error('쿠키 없음'))

    await router.push('/login')

    expect(router.currentRoute.value.name).toBe('login')
  })

  it('[1] 로그인한 사람이 /login을 열면 /recommended로 간다 (실제 라우터)', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await router.push('/login')

    expect(router.currentRoute.value.path).toBe('/recommended')
  })
})
