import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'

import { refresh } from '@/api/auth'
import router from '@/router'
import SignupView from '@/views/SignupView.vue'

vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

describe('가입 라우트 (FR-USER-01.9)', () => {
  // 이동마다 앱 시작 복구가 불리므로 기본은 비로그인(쿠키 없음)으로 둔다
  beforeEach(() => {
    vi.mocked(refresh).mockRejectedValue(new Error('쿠키 없음'))
  })
  afterEach(async () => {
    await router.replace('/')
  })

  it('[1] /signup이 signup 이름의 SignupView로 풀리고 로그인이 필요 없다', () => {
    const resolved = router.resolve('/signup')

    expect(resolved.name).toBe('signup')
    expect(resolved.matched[0].components.default).toBe(SignupView)
    expect(resolved.meta.requiresAuth).toBeFalsy()
  })

  it('[2] 비로그인이면 /signup을 그대로 연다', async () => {
    await router.push('/signup')

    expect(router.currentRoute.value.name).toBe('signup')
  })

  it('[3] 로그인한 사람이 /signup을 열면 /recommended로 간다 (실제 라우터)', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await router.push('/signup')

    expect(router.currentRoute.value.path).toBe('/recommended')
  })
})
