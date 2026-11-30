import { beforeEach, describe, it, expect, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'

import ApiError from '@/api/ApiError'
import { refresh } from '@/api/auth'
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

  it('[6] restore를 연달아·끝난 뒤에 다시 불러도 refresh는 1번이고 같은 Promise다', async () => {
    vi.mocked(refresh).mockResolvedValue(loginResult)
    const store = useAuthStore()

    const first = store.restore()
    const second = store.restore()
    await Promise.all([first, second])
    const third = store.restore()
    await third

    expect(first).toBeInstanceOf(Promise)
    expect(second).toBe(first)
    expect(third).toBe(first)
    expect(refresh).toHaveBeenCalledTimes(1)
  })
})
