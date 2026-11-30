import { beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { refresh } from '@/api/auth'
import realRouter, { requireAuth, waitForAuthRestore } from '@/router'

vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'USER',
  companyId: 10,
  companyName: '테스트(주)',
}
const loginResult = { accessToken: 'a', member }

// 첫 이동 때 앱 시작 복구가 로그인 상태를 정하게 한다
function restoreAsLoggedIn() {
  vi.mocked(refresh).mockResolvedValue(loginResult)
}
function restoreAsLoggedOut() {
  vi.mocked(refresh).mockRejectedValue(
    new ApiError({ code: 'UNAUTHORIZED', message: '재발급 실패', status: 401 }),
  )
}

// 실제 router/index.js의 전역 상태를 건드리지 않도록 테스트마다 새 라우터를 만들고,
// 실제 파일이 내보낸 가드를 같은 순서(복구 → 보호 판단)로 등록한다.
function createTestRouter() {
  const page = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: page },
      { path: '/public', component: page },
      { path: '/private', component: page, meta: { requiresAuth: true } },
      { path: '/login', component: page },
      { path: '/signup', component: page },
      { path: '/recommended', component: page },
    ],
  })
  router.beforeEach(waitForAuthRestore)
  router.beforeEach(requireAuth)
  return router
}

describe('라우터 가드 (보호 화면·로그인 화면)', () => {
  beforeEach(() => {
    vi.mocked(refresh).mockReset()
  })

  it('[1] 비로그인으로 보호 화면에 가면 /login?redirect=원래 주소(쿼리 포함)로 간다', async () => {
    restoreAsLoggedOut()
    const router = createTestRouter()

    await router.push('/private?tab=memo')

    const route = router.currentRoute.value
    expect(route.path).toBe('/login')
    expect(route.query.redirect).toBe('/private?tab=memo')
  })

  it('[2] 비로그인으로 공개 화면에 가면 그대로 열린다', async () => {
    restoreAsLoggedOut()
    const router = createTestRouter()

    await router.push('/public')

    expect(router.currentRoute.value.path).toBe('/public')
  })

  it('[3] 로그인 상태로 보호 화면에 가면 그대로 열린다', async () => {
    restoreAsLoggedIn()
    const router = createTestRouter()

    await router.push('/private')

    expect(router.currentRoute.value.path).toBe('/private')
  })

  it.each(['/login', '/signup'])(
    '[4] 로그인 상태로 %s에 가면 /recommended로 간다',
    async (path) => {
      restoreAsLoggedIn()
      const router = createTestRouter()

      await router.push(path)

      expect(router.currentRoute.value.path).toBe('/recommended')
    },
  )

  it('[5] 비로그인으로 /login에 가면 그대로 /login이다 (다시 보내기가 돌지 않는다)', async () => {
    restoreAsLoggedOut()
    const router = createTestRouter()

    await router.push('/login')

    expect(router.currentRoute.value.path).toBe('/login')
  })

  it('[6] 시작 복구가 성공하면 첫 이동 /private가 그대로 열린다 (복구 뒤 판단)', async () => {
    restoreAsLoggedIn()
    const router = createTestRouter()

    await router.push('/private')

    expect(router.currentRoute.value.path).toBe('/private')
  })

  it('[7] 시작 복구가 실패하면(401) 첫 이동 /private가 /login?redirect=/private로 간다', async () => {
    restoreAsLoggedOut()
    const router = createTestRouter()

    await router.push('/private')

    const route = router.currentRoute.value
    expect(route.path).toBe('/login')
    expect(route.query.redirect).toBe('/private')
  })

  it('[8] 실제 router/index.js에서 복구가 성공하면 /login이 /recommended로 간다 (복구 가드 뒤에 등록됨)', async () => {
    restoreAsLoggedIn()

    await realRouter.push('/login')

    expect(realRouter.currentRoute.value.path).toBe('/recommended')
  })
})
