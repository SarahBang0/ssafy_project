import { AxiosError } from 'axios'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '../ApiError'
import { installAuthInterceptor } from '../authInterceptor'
import http from '../http'
import { useAuthStore } from '@/stores/auth'

// FR-USER-10.18 체크리스트 8: 네이버 세 API의 401은 재발급을 부르지 않는다 (구글과 같다)
const originalAdapter = http.defaults.adapter

function fakeServer401() {
  const calls = []
  http.defaults.adapter = (config) => {
    calls.push(config.url)
    const response = {
      data: { success: false, error: { code: 'INVALID_CREDENTIALS', message: '맞지 않아요' } },
      status: 401,
      statusText: '',
      headers: {},
      config,
      request: {},
    }
    return Promise.reject(
      new AxiosError(
        'Request failed with status code 401',
        'ERR_BAD_RESPONSE',
        config,
        {},
        response,
      ),
    )
  }
  return calls
}

describe('FR-USER-10.18 authInterceptor 네이버 API', () => {
  let auth
  let uninstall

  beforeEach(async () => {
    http.defaults.adapter = originalAdapter
    setActivePinia(createPinia())
    auth = useAuthStore()
    const page = { template: '<div />' }
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/protected', component: page, meta: { requiresAuth: true } },
        { path: '/login', component: page },
      ],
    })
    await router.push('/protected')
    uninstall = installAuthInterceptor({ http, auth, router })
  })
  afterEach(() => {
    uninstall()
    http.defaults.adapter = originalAdapter
  })

  it.each(['/auth/naver', '/auth/naver/signup', '/auth/naver/link'])(
    '[8] 네이버 API %s의 401은 재발급 없이 그대로 실패한다',
    async (url) => {
      const calls = fakeServer401()

      const error = await http.post(url).catch((e) => e)

      expect(error).toBeInstanceOf(ApiError)
      expect(error.code).toBe('INVALID_CREDENTIALS')
      expect(calls).toEqual([url])
      expect(auth.sessionExpired).toBe(false)
    },
  )
})
