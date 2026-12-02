import { beforeEach, describe, it, expect, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'

import ApiError from '@/api/ApiError'
import { logout, refresh } from '@/api/auth'
import { useAuthStore } from '../auth'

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

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

function clearBrowserStorage() {
  localStorage.clear()
  sessionStorage.clear()
  for (const cookie of document.cookie.split(';')) {
    const name = cookie.split('=')[0].trim()
    if (name) document.cookie = `${name}=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/`
  }
}

describe('useAuthStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.mocked(refresh).mockReset()
    vi.mocked(logout).mockReset()
    clearBrowserStorage()
  })

  it('[1] setLogin 하면 토큰과 회원이 담기고 isLoggedIn이 true가 된다', () => {
    const store = useAuthStore()
    expect(store.accessToken).toBeNull()
    expect(store.member).toBeNull()
    expect(store.isLoggedIn).toBe(false)

    store.setLogin(loginResult)

    expect(store.accessToken).toBe('a')
    expect(store.member).toEqual(member)
    expect(store.isLoggedIn).toBe(true)
  })

  it('[2] clear 하면 토큰과 회원이 null이 되고 isLoggedIn이 false가 된다', () => {
    const store = useAuthStore()
    store.$patch({ accessToken: 'a', member })

    store.clear()

    expect(store.accessToken).toBeNull()
    expect(store.member).toBeNull()
    expect(store.isLoggedIn).toBe(false)
  })

  it('[3] setLogin 뒤에도 localStorage·sessionStorage·cookie에는 아무것도 없다 (메모리만)', () => {
    const store = useAuthStore()

    store.setLogin(loginResult)

    expect(store.isLoggedIn).toBe(true)
    expect(localStorage.length).toBe(0)
    expect(sessionStorage.length).toBe(0)
    expect(document.cookie).toBe('')
  })

  it('[4] 재발급이 성공하면 restore 뒤 스토어가 채워진다', async () => {
    vi.mocked(refresh).mockResolvedValue(loginResult)
    const store = useAuthStore()

    await store.restore()

    expect(store.accessToken).toBe('a')
    expect(store.member).toEqual(member)
    expect(store.isLoggedIn).toBe(true)
  })

  it.each([
    ['401 UNAUTHORIZED', new ApiError({ code: 'UNAUTHORIZED', status: 401 })],
    ['NETWORK_ERROR', new ApiError({ code: 'NETWORK_ERROR' })],
    ['500 INTERNAL_ERROR', new ApiError({ code: 'INTERNAL_ERROR', status: 500 })],
  ])(
    '[5] 재발급이 %s로 실패해도 restore는 예외 없이 끝나고 비로그인이다',
    async (_label, error) => {
      vi.mocked(refresh).mockRejectedValue(error)
      const store = useAuthStore()

      const done = store.restore()
      expect(done).toBeInstanceOf(Promise)
      await done // 거부되면 여기서 테스트가 실패한다

      expect(refresh).toHaveBeenCalledTimes(1)
      expect(store.accessToken).toBeNull()
      expect(store.member).toBeNull()
      expect(store.isLoggedIn).toBe(false)
    },
  )

  it('[6] restore를 연달아·끝난 뒤에 다시 불러도 refresh는 1번이고, 재발급 중에 부른 restore도 재발급이 끝나야 끝난다', async () => {
    let resolveRefresh
    vi.mocked(refresh).mockReturnValue(
      new Promise((resolve) => {
        resolveRefresh = resolve
      }),
    )
    const store = useAuthStore()

    let secondDone = false
    const first = store.restore()
    const second = store.restore().then(() => {
      secondDone = true
    })
    await new Promise((resolve) => setTimeout(resolve))
    expect(first).toBeInstanceOf(Promise)
    expect(secondDone).toBe(false)

    resolveRefresh(loginResult)
    await Promise.all([first, second])
    expect(secondDone).toBe(true)
    expect(store.isLoggedIn).toBe(true)

    await store.restore()
    expect(refresh).toHaveBeenCalledTimes(1)
  })

  describe('FR-USER-02.10 로그아웃·복구 중 표시', () => {
    it.each([
      ['500 INTERNAL_ERROR', new ApiError({ code: 'INTERNAL_ERROR', status: 500 })],
      ['NETWORK_ERROR', new ApiError({ code: 'NETWORK_ERROR' })],
    ])(
      '[6] 로그아웃 API가 %s로 실패해도 logout은 거부하지 않고 스토어를 비운다',
      async (_label, error) => {
        vi.mocked(logout).mockRejectedValue(error)
        const store = useAuthStore()
        store.setLogin(loginResult)

        const done = store.logout()
        await done // 거부되면 여기서 테스트가 실패한다

        expect(logout).toHaveBeenCalledTimes(1)
        expect(store.accessToken).toBeNull()
        expect(store.member).toBeNull()
        expect(store.isLoggedIn).toBe(false)
      },
    )

    it('[8] 로그아웃이 진행 중일 때 logout을 또 불러도 API는 한 번이고, 둘 다 응답이 와야 끝난다', async () => {
      const response = deferred()
      vi.mocked(logout).mockReturnValue(response.promise)
      const store = useAuthStore()
      store.setLogin(loginResult)

      let secondDone = false
      const first = store.logout()
      const second = store.logout().then(() => {
        secondDone = true
      })
      await new Promise((resolve) => setTimeout(resolve))
      expect(logout).toHaveBeenCalledTimes(1)
      expect(secondDone).toBe(false)
      expect(store.isLoggedIn).toBe(true)

      response.resolve(null)
      await Promise.all([first, second])

      expect(secondDone).toBe(true)
      expect(logout).toHaveBeenCalledTimes(1)
      expect(store.isLoggedIn).toBe(false)
    })

    it('[10] restore 전에는 isRestoring이 false이고, 재발급이 진행 중인 동안은 true다', async () => {
      const response = deferred()
      vi.mocked(refresh).mockReturnValue(response.promise)
      const store = useAuthStore()
      expect(store.isRestoring).toBe(false)

      const done = store.restore()

      expect(store.isRestoring).toBe(true)
      response.resolve(loginResult)
      await done
    })

    it('[10] 재발급이 성공으로 끝나면 isRestoring은 다시 false다', async () => {
      const response = deferred()
      vi.mocked(refresh).mockReturnValue(response.promise)
      const store = useAuthStore()

      const done = store.restore()
      expect(store.isRestoring).toBe(true)
      response.resolve(loginResult)
      await done

      expect(store.isRestoring).toBe(false)
    })

    it('[10] 재발급이 실패로 끝나도 isRestoring은 다시 false다', async () => {
      const response = deferred()
      vi.mocked(refresh).mockReturnValue(response.promise)
      const store = useAuthStore()

      const done = store.restore()
      expect(store.isRestoring).toBe(true)
      response.reject(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
      await done

      expect(store.isRestoring).toBe(false)
    })

    // 리뷰 제안으로 더한 회귀 테스트 (승인된 케이스 표 밖): 끝난 복구를 다시 기다릴 때 헤더가 다시 비지 않는다
    it('[10] 복구가 끝난 뒤 restore를 다시 불러도 isRestoring은 false로 남고 재발급도 다시 부르지 않는다', async () => {
      vi.mocked(refresh).mockResolvedValue(loginResult)
      const store = useAuthStore()
      await store.restore()

      const again = store.restore()

      expect(store.isRestoring).toBe(false)
      await again
      expect(refresh).toHaveBeenCalledTimes(1)
    })
  })
})

describe('useAuthStore.setMember (FR-USER-05.8)', () => {
  it('[4] setMember는 member만 바꾸고 Access·로그인 상태는 그대로다', () => {
    const store = useAuthStore()
    store.setLogin(loginResult)
    const updated = { ...member, companyName: '바뀐(주)' }

    store.setMember(updated)

    expect(store.member).toEqual(updated)
    expect(store.accessToken).toBe('a')
    expect(store.isLoggedIn).toBe(true)
  })
})
