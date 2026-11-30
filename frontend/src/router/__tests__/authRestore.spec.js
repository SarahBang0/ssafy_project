import { beforeEach, describe, it, expect, vi } from 'vitest'
import { flushPromises } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { START_LOCATION, createMemoryHistory, createRouter } from 'vue-router'

import { refresh } from '@/api/auth'
import realRouter, { waitForAuthRestore } from '@/router'
import { useAuthStore } from '@/stores/auth'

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

// 실제 router/index.js의 전역 상태를 건드리지 않도록 테스트마다 새 라우터를 만들고,
// 실제 파일이 내보낸 복구 가드를 맨 먼저 등록한다.
function createTestRouter() {
  const page = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: page },
      { path: '/abc', component: page },
    ],
  })
  router.beforeEach(waitForAuthRestore)
  return router
}

describe('앱 시작 복구 가드', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.mocked(refresh).mockReset()
  })

  it('[8] 재발급이 끝나기 전엔 첫 이동이 끝나지 않고, 끝나면 /로 가며 두 번째 이동에도 refresh는 1번이다', async () => {
    let finish
    vi.mocked(refresh).mockReturnValue(
      new Promise((resolve) => {
        finish = resolve
      }),
    )
    const router = createTestRouter()

    const pushing = router.push('/')
    await flushPromises()
    expect(router.currentRoute.value).toBe(START_LOCATION)

    finish(loginResult)
    await pushing
    expect(router.currentRoute.value.path).toBe('/')

    await router.push('/abc')
    expect(router.currentRoute.value.path).toBe('/abc')
    expect(refresh).toHaveBeenCalledTimes(1)
  })

  it('[9] 복구 가드 뒤에 오는 가드가 볼 때 이미 isLoggedIn이 true다', async () => {
    vi.mocked(refresh).mockResolvedValue(loginResult)
    const router = createTestRouter()
    let seenByLaterGuard
    router.beforeEach(() => {
      seenByLaterGuard = useAuthStore().isLoggedIn
    })

    await router.push('/')

    expect(seenByLaterGuard).toBe(true)
  })

  it('[8] 실제 router/index.js도 복구 가드를 등록해 첫 이동에서 refresh를 부른다', async () => {
    vi.mocked(refresh).mockResolvedValue(loginResult)

    await realRouter.push('/')

    expect(refresh).toHaveBeenCalledTimes(1)
  })
})
