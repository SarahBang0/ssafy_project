import { afterEach, beforeEach, describe, it, expect } from 'vitest'
import { AxiosError } from 'axios'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '../ApiError'
import { installAuthInterceptor } from '../authInterceptor'
import http from '../http'
import { useAuthStore } from '@/stores/auth'

const originalAdapter = http.defaults.adapter

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'USER',
  companyId: 10,
  companyName: '테스트(주)',
}
const newLogin = { accessToken: 'new-access', member }

const ok = (data) => ({ status: 200, body: { success: true, data } })
const unauthorized = () => ({
  status: 401,
  body: { success: false, error: { code: 'UNAUTHORIZED', message: '인증이 필요해요' } },
})

// URL별로 응답하는 가짜 어댑터. handler(config, 그 URL의 몇 번째 호출인지)가 { status, body }를 돌려주거나 'network'.
// 받은 요청은 calls에 쌓는다 (url, Authorization 헤더).
function fakeServer(handler) {
  const calls = []
  http.defaults.adapter = (config) => {
    const authorization = config.headers.get('Authorization') ?? null
    const count = calls.filter((c) => c.url === config.url).length + 1
    calls.push({ url: config.url, authorization })
    return Promise.resolve(handler(config, count, authorization)).then((result) => {
      if (result === 'network') {
        throw new AxiosError('Network Error', 'ERR_NETWORK', config)
      }
      const response = {
        data: result.body,
        status: result.status,
        statusText: '',
        headers: {},
        config,
        request: {},
      }
      if (config.validateStatus(result.status)) return response
      throw new AxiosError(
        `Request failed with status code ${result.status}`,
        'ERR_BAD_RESPONSE',
        config,
        {},
        response,
      )
    })
  }
  return calls
}

const refreshCalls = (calls) => calls.filter((c) => c.url === '/auth/refresh')

async function catchError(promise) {
  try {
    await promise
  } catch (e) {
    return e
  }
  throw new Error('오류가 던져지지 않았다')
}

function makeRouter() {
  const page = { template: '<div />' }
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/public', component: page },
      { path: '/protected', component: page, meta: { requiresAuth: true } },
      { path: '/login', component: page },
    ],
  })
}

describe('installAuthInterceptor', () => {
  let auth
  let router
  let uninstall

  beforeEach(async () => {
    http.defaults.adapter = originalAdapter
    setActivePinia(createPinia())
    auth = useAuthStore()
    router = makeRouter()
    await router.push('/protected?tab=2')
    uninstall = installAuthInterceptor({ http, auth, router })
  })
  afterEach(() => {
    uninstall()
    http.defaults.adapter = originalAdapter
  })

  describe('Access 헤더', () => {
    it('[1] 스토어에 Access가 있으면 Authorization: Bearer <Access>를 붙인다', async () => {
      auth.setLogin({ accessToken: 'my-access', member })
      const calls = fakeServer(() => ok('x'))

      await http.get('/bids')

      expect(calls[0].authorization).toBe('Bearer my-access')
    })

    it('[1] Access가 없으면 Authorization 헤더가 없다 (이미 붙어 있던 것도 지운다)', async () => {
      const calls = fakeServer(() => ok('x'))

      await http.get('/bids', { headers: { Authorization: 'Bearer stale' } })

      expect(calls[0].authorization).toBeNull()
    })
  })

  describe('401 재발급', () => {
    // 보호 API는 새 Access(new-access)로만 200, 아니면 401. 재발급은 새 로그인 결과를 준다.
    function protectedServer() {
      return fakeServer((config, count, authorization) => {
        if (config.url === '/auth/refresh') return ok(newLogin)
        return authorization === 'Bearer new-access' ? ok({ id: 7 }) : unauthorized()
      })
    }

    it('[2] 401이면 재발급을 한 번 하고 스토어에 담은 뒤, 새 Access로 다시 보내 그 결과를 돌려준다', async () => {
      auth.setLogin({ accessToken: 'old-access', member })
      const calls = protectedServer()

      const result = await http.get('/watches')

      expect(result).toEqual({ id: 7 })
      expect(refreshCalls(calls)).toHaveLength(1)
      expect(auth.accessToken).toBe('new-access')
      const watches = calls.filter((c) => c.url === '/watches')
      expect(watches.map((c) => c.authorization)).toEqual([
        'Bearer old-access',
        'Bearer new-access',
      ])
    })

    it('[2] POST 요청도 같은 본문으로 다시 보낸다', async () => {
      auth.setLogin({ accessToken: 'old-access', member })
      const bodies = []
      fakeServer((config, count, authorization) => {
        if (config.url === '/auth/refresh') return ok(newLogin)
        bodies.push(config.data)
        return authorization === 'Bearer new-access' ? ok(null) : unauthorized()
      })

      await http.post('/watches', { bidNo: 'R1' })

      expect(bodies).toHaveLength(2)
      expect(bodies[1]).toBe(bodies[0])
    })

    it('[3] 다시 보낸 요청도 401이면 재발급을 더 하지 않고 그 401 ApiError로 실패한다', async () => {
      auth.setLogin({ accessToken: 'old-access', member })
      const calls = fakeServer((config) =>
        config.url === '/auth/refresh' ? ok(newLogin) : unauthorized(),
      )

      const error = await catchError(http.get('/watches'))

      expect(error).toBeInstanceOf(ApiError)
      expect(error.status).toBe(401)
      expect(error.code).toBe('UNAUTHORIZED')
      expect(refreshCalls(calls)).toHaveLength(1)
      expect(calls.filter((c) => c.url === '/watches')).toHaveLength(2)
    })

    it.each(['/auth/login', '/auth/refresh', '/auth/logout'])(
      '[4] 인증 API %s의 401은 재발급 없이 그대로 실패한다',
      async (url) => {
        const calls = fakeServer(() => ({
          status: 401,
          body: { success: false, error: { code: 'INVALID_CREDENTIALS', message: '맞지 않아요' } },
        }))

        const error = await catchError(http.post(url))

        expect(error).toBeInstanceOf(ApiError)
        expect(error.code).toBe('INVALID_CREDENTIALS')
        expect(calls).toHaveLength(1)
        expect(auth.sessionExpired).toBe(false)
      },
    )

    // FR-USER-10.8: 구글 세 API도 인증 API다. 잇기의 401은 비밀번호가 틀린 것이라 재발급하지 않는다
    it.each(['/auth/google', '/auth/google/signup', '/auth/google/link'])(
      '[FR-USER-10.8] 구글 API %s의 401은 재발급 없이 그대로 실패한다',
      async (url) => {
        const calls = fakeServer(() => ({
          status: 401,
          body: { success: false, error: { code: 'INVALID_CREDENTIALS', message: '맞지 않아요' } },
        }))

        const error = await catchError(http.post(url))

        expect(error.code).toBe('INVALID_CREDENTIALS')
        expect(calls).toHaveLength(1)
        expect(auth.sessionExpired).toBe(false)
      },
    )

    it('[5] 요청 3개가 함께 401이면 재발급은 한 번만 하고 셋 다 새 Access로 다시 보내 성공한다', async () => {
      auth.setLogin({ accessToken: 'old-access', member })
      const calls = protectedServer()

      const results = await Promise.all([http.get('/a'), http.get('/b'), http.get('/c')])

      expect(results).toEqual([{ id: 7 }, { id: 7 }, { id: 7 }])
      expect(refreshCalls(calls)).toHaveLength(1)
      for (const url of ['/a', '/b', '/c']) {
        const sent = calls.filter((c) => c.url === url).map((c) => c.authorization)
        expect(sent).toEqual(['Bearer old-access', 'Bearer new-access'])
      }
    })
  })

  describe('재발급 실패', () => {
    // 보호 API는 항상 401, 재발급은 주어진 결과로 실패
    function failingRefreshServer(refreshResult) {
      return fakeServer((config) =>
        config.url === '/auth/refresh' ? refreshResult : unauthorized(),
      )
    }
    const refreshFailures = {
      401: () => unauthorized(),
      '네트워크 오류': () => 'network',
      500: () => ({
        status: 500,
        body: { success: false, error: { code: 'INTERNAL', message: '서버 오류' } },
      }),
    }

    it.each(Object.entries(refreshFailures))(
      '[6] 재발급이 %s로 실패하면 스토어를 비운다',
      async (name, makeResult) => {
        auth.setLogin({ accessToken: 'old-access', member })
        failingRefreshServer(makeResult())

        await catchError(http.get('/watches'))

        expect(auth.accessToken).toBeNull()
        expect(auth.member).toBeNull()
        expect(auth.isLoggedIn).toBe(false)
      },
    )

    it('[7] 로그인이 필요한 화면이면 /login?redirect=<지금 fullPath>로 보내고 sessionExpired를 true로 둔다', async () => {
      auth.setLogin({ accessToken: 'old-access', member })
      failingRefreshServer(unauthorized())

      await catchError(http.get('/watches'))

      expect(router.currentRoute.value.path).toBe('/login')
      expect(router.currentRoute.value.query).toEqual({ redirect: '/protected?tab=2' })
      expect(auth.sessionExpired).toBe(true)
    })

    it('[7] 로그인이 필요한 화면이면 원래 호출은 원래 401 ApiError로 실패하고 다시 보내지 않는다', async () => {
      auth.setLogin({ accessToken: 'old-access', member })
      const calls = failingRefreshServer(unauthorized())

      const error = await catchError(http.get('/watches'))

      expect(error).toBeInstanceOf(ApiError)
      expect(error.status).toBe(401)
      expect(error.code).toBe('UNAUTHORIZED')
      expect(calls.filter((c) => c.url === '/watches')).toHaveLength(1)
    })

    it('[7] 동시 401이어도 로그인 화면 이동은 한 번, 표시도 한 번이다', async () => {
      auth.setLogin({ accessToken: 'old-access', member })
      const calls = failingRefreshServer(unauthorized())
      const replaced = []
      const originalReplace = router.replace.bind(router)
      router.replace = (to) => {
        replaced.push(to)
        return originalReplace(to)
      }

      const errors = await Promise.all([
        catchError(http.get('/a')),
        catchError(http.get('/b')),
        catchError(http.get('/c')),
      ])

      expect(errors.every((e) => e.status === 401)).toBe(true)
      expect(refreshCalls(calls)).toHaveLength(1)
      expect(replaced).toEqual([{ path: '/login', query: { redirect: '/protected?tab=2' } }])
      expect(auth.sessionExpired).toBe(true)
    })

    it('[7] 다시 로그인하면(setLogin) sessionExpired가 false로 돌아간다', async () => {
      auth.setLogin({ accessToken: 'old-access', member })
      failingRefreshServer(unauthorized())
      await catchError(http.get('/watches'))

      auth.setLogin(newLogin)

      expect(auth.sessionExpired).toBe(false)
    })

    describe('공개 화면', () => {
      beforeEach(async () => {
        await router.push('/public')
      })

      it('[8] 원래 요청을 토큰 없이 한 번 다시 보내 그 결과를 돌려주고, 로그인 화면으로 가지 않는다', async () => {
        auth.setLogin({ accessToken: 'old-access', member })
        const calls = fakeServer((config, count, authorization) => {
          if (config.url === '/auth/refresh') return unauthorized()
          return authorization ? unauthorized() : ok({ items: [] })
        })

        const result = await http.get('/bids')

        expect(result).toEqual({ items: [] })
        const bids = calls.filter((c) => c.url === '/bids')
        expect(bids.map((c) => c.authorization)).toEqual(['Bearer old-access', null])
        expect(refreshCalls(calls)).toHaveLength(1)
        expect(auth.isLoggedIn).toBe(false)
        expect(auth.sessionExpired).toBe(false)
        expect(router.currentRoute.value.path).toBe('/public')
      })

      it('[8] 토큰 없이 다시 보낸 것도 401이면 재발급을 더 하지 않고 그대로 실패한다', async () => {
        auth.setLogin({ accessToken: 'old-access', member })
        const calls = fakeServer(() => unauthorized())

        const error = await catchError(http.get('/bids'))

        expect(error).toBeInstanceOf(ApiError)
        expect(error.status).toBe(401)
        expect(refreshCalls(calls)).toHaveLength(1)
        expect(calls.filter((c) => c.url === '/bids')).toHaveLength(2)
      })
    })
  })

  describe('401이 아닌 실패', () => {
    const failure = (status, code) => ({
      status,
      body: { success: false, error: { code, message: 'm' } },
    })

    it.each([
      ['400', failure(400, 'BAD'), 'BAD', 400],
      ['403', failure(403, 'FORBIDDEN'), 'FORBIDDEN', 403],
      ['500', failure(500, 'INTERNAL'), 'INTERNAL', 500],
      ['네트워크 오류', 'network', 'NETWORK_ERROR', undefined],
    ])('[9] %s은 재발급 없이 원래 ApiError 그대로 실패한다', async (name, result, code, status) => {
      auth.setLogin({ accessToken: 'old-access', member })
      const calls = fakeServer(() => result)

      const error = await catchError(http.get('/watches'))

      expect(error).toBeInstanceOf(ApiError)
      expect(error.code).toBe(code)
      expect(error.status).toBe(status)
      expect(calls).toHaveLength(1)
      expect(auth.accessToken).toBe('old-access')
      expect(auth.sessionExpired).toBe(false)
    })
  })

  describe('앱에 연결', () => {
    it('[10] 설치하면 실제 http 인스턴스에 요청·응답 인터셉터가 붙고, 돌려받은 함수로 떼면 원래대로 돌아간다', async () => {
      const requestCount = () => http.interceptors.request.handlers.filter(Boolean).length
      const responseCount = () => http.interceptors.response.handlers.filter(Boolean).length
      const installedRequests = requestCount()
      const installedResponses = responseCount()
      auth.setLogin({ accessToken: 'my-access', member })
      const calls = fakeServer(() => ok('x'))

      await http.get('/bids')
      uninstall()
      await http.get('/bids')

      expect(calls[0].authorization).toBe('Bearer my-access')
      expect(calls[1].authorization).toBeNull()
      expect(requestCount()).toBe(installedRequests - 1)
      expect(responseCount()).toBe(installedResponses - 1)
    })
  })
})
