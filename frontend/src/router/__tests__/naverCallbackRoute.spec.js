import { describe, expect, it } from 'vitest'

import router, { requireAuth } from '@/router'
import { useAuthStore } from '@/stores/auth'
import NaverCallbackView from '@/views/NaverCallbackView.vue'

// FR-USER-10.18 체크리스트 1: 돌아오는 화면은 로그인 없이 열고, 이미 로그인한 사람은 /로 보낸다 (구글과 같다)
const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

describe('네이버 로그인 돌아오는 라우트 (FR-USER-10.18)', () => {
  it('[1] /auth/naver/callback이 NaverCallbackView로 풀리고 로그인이 필요 없다', () => {
    const resolved = router.resolve('/auth/naver/callback?code=C&state=S')
    expect(resolved.name).toBe('naver-callback')
    expect(resolved.matched[0].components.default).toBe(NaverCallbackView)
    expect(resolved.meta.requiresAuth).toBeFalsy()
  })

  it('[1] 비로그인은 그대로, 로그인한 사람은 / 로', () => {
    expect(requireAuth({ path: '/auth/naver/callback', meta: {} })).toBe(true)
    useAuthStore().setLogin({ accessToken: 'a', member })
    expect(requireAuth({ path: '/auth/naver/callback', meta: {} })).toEqual({ path: '/' })
  })
})
