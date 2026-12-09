import { describe, expect, it } from 'vitest'

import router, { requireAuth } from '@/router'
import { useAuthStore } from '@/stores/auth'
import GoogleCallbackView from '@/views/GoogleCallbackView.vue'

// FR-USER-10.8: 돌아오는 화면은 로그인 없이 열고, 이미 로그인한 사람은 로그인 메인으로 보낸다 (로그인 · 가입과 같다)
const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

describe('구글 로그인 돌아오는 라우트 (FR-USER-10.8)', () => {
  it('/auth/google/callback이 GoogleCallbackView로 풀리고 로그인이 필요 없다', () => {
    const resolved = router.resolve('/auth/google/callback?code=C&state=S')
    expect(resolved.name).toBe('google-callback')
    expect(resolved.matched[0].components.default).toBe(GoogleCallbackView)
    expect(resolved.meta.requiresAuth).toBeFalsy()
  })

  it('비로그인은 그대로, 로그인한 사람은 / 로', () => {
    expect(requireAuth({ path: '/auth/google/callback', meta: {} })).toBe(true)
    useAuthStore().setLogin({ accessToken: 'a', member })
    expect(requireAuth({ path: '/auth/google/callback', meta: {} })).toEqual({ path: '/' })
  })
})
