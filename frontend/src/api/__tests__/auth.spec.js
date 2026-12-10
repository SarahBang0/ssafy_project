import { afterEach, beforeEach, describe, it, expect } from 'vitest'

import http from '../http'
import ApiError from '../ApiError'
import {
  checkEmail,
  confirmPasswordReset,
  login,
  logout,
  refresh,
  requestPasswordReset,
  signup,
} from '../auth'

const originalAdapter = http.defaults.adapter

describe('api/auth refresh', () => {
  let captured
  const member = {
    id: 1,
    name: '홍길동',
    email: 'a@b.com',
    role: 'USER',
    companyId: 10,
    companyName: '테스트(주)',
  }

  beforeEach(() => {
    captured = undefined
    // 실제 네트워크 없이 adapter를 가짜로 바꿔 요청 config를 붙잡고 공통 응답을 돌려준다
    http.defaults.adapter = (config) => {
      captured = config
      return Promise.resolve({
        data: { success: true, data: { accessToken: 'new-token', member } },
        status: 200,
        statusText: '',
        headers: {},
        config,
        request: {},
      })
    }
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('[7] refresh()는 본문 없이 POST /auth/refresh를 timeout 5000으로 보내고 결과는 data다', async () => {
    const result = await refresh()

    expect(captured).toBeDefined()
    expect(captured.method).toBe('post')
    expect(captured.url).toBe('/auth/refresh')
    expect([null, undefined]).toContain(captured.data)
    expect(captured.timeout).toBe(5000)
    expect(result).toEqual({ accessToken: 'new-token', member })
  })
})

describe('api/auth login (FR-USER-02.9)', () => {
  let captured
  const member = {
    id: 1,
    name: '홍길동',
    email: 'a@b.com',
    role: 'OWNER',
    companyId: 10,
    companyName: '테스트(주)',
  }

  function respondWith(status, body) {
    http.defaults.adapter = (config) => {
      captured = config
      const response = { data: body, status, statusText: '', headers: {}, config, request: {} }
      if (status >= 200 && status < 300) return Promise.resolve(response)
      const error = new Error(`Request failed with status code ${status}`)
      error.config = config
      error.response = response
      return Promise.reject(error)
    }
  }

  beforeEach(() => {
    captured = undefined
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('[2] login()은 POST /auth/login으로 본문을 그대로 보내고 결과는 data다 (timeout을 넘기지 않는다)', async () => {
    respondWith(200, { success: true, data: { accessToken: 'tok', member } })

    const result = await login({ email: 'a@b.com', password: ' pw ' })

    expect(captured.method).toBe('post')
    expect(captured.url).toBe('/auth/login')
    expect(JSON.parse(captured.data)).toEqual({ email: 'a@b.com', password: ' pw ' })
    expect(captured.timeout).toBe(0)
    expect(result).toEqual({ accessToken: 'tok', member })
  })

  it.each([
    [401, 'INVALID_CREDENTIALS'],
    [400, 'INVALID_INPUT'],
  ])('[2] %i 응답은 code %s인 ApiError로 던진다', async (status, code) => {
    respondWith(status, { success: false, data: null, error: { code, message: '서버 메시지' } })

    const failure = await login({ email: 'a@b.com', password: 'pw' }).catch((e) => e)

    expect(failure).toBeInstanceOf(ApiError)
    expect(failure.code).toBe(code)
    expect(failure.status).toBe(status)
  })

  it('[2] 응답이 없으면(네트워크) NETWORK_ERROR인 ApiError로 던진다', async () => {
    http.defaults.adapter = () => Promise.reject(new Error('Network Error'))

    const failure = await login({ email: 'a@b.com', password: 'pw' }).catch((e) => e)

    expect(failure).toBeInstanceOf(ApiError)
    expect(failure.code).toBe('NETWORK_ERROR')
  })
})

describe('api/auth checkEmail·signup (FR-USER-01.5)', () => {
  let captured
  const member = {
    id: 1,
    name: '홍길동',
    email: 'a@b.com',
    role: 'OWNER',
    companyId: 10,
    companyName: '테스트(주)',
  }
  const input = {
    email: 'a@b.com',
    password: ' pw1234567 ',
    name: ' 홍길동 ',
    companyName: ' 테스트(주) ',
  }

  function respondWith(status, body) {
    http.defaults.adapter = (config) => {
      captured = config
      const response = { data: body, status, statusText: '', headers: {}, config, request: {} }
      if (status >= 200 && status < 300) return Promise.resolve(response)
      const error = new Error(`Request failed with status code ${status}`)
      error.config = config
      error.response = response
      return Promise.reject(error)
    }
  }

  const calls = {
    checkEmail: () => checkEmail('a@b.com'),
    signup: () => signup(input),
  }

  beforeEach(() => {
    captured = undefined
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it.each([true, false])(
    '[1] checkEmail()은 GET /auth/email-check에 params.email을 담고 결과 { available: %s }를 data 그대로 돌려준다',
    async (available) => {
      respondWith(200, { success: true, data: { available } })

      const result = await checkEmail('a@b.com')

      expect(captured.method).toBe('get')
      expect(captured.url).toBe('/auth/email-check')
      expect(captured.params).toEqual({ email: 'a@b.com' })
      expect(result).toEqual({ available })
    },
  )

  it('[2] signup()은 POST /auth/signup으로 네 칸을 가공 없이 보내고 결과는 { accessToken, member }다', async () => {
    respondWith(201, { success: true, data: { accessToken: 'tok', member } })

    const result = await signup(input)

    expect(captured.method).toBe('post')
    expect(captured.url).toBe('/auth/signup')
    expect(JSON.parse(captured.data)).toEqual(input)
    expect(Object.keys(JSON.parse(captured.data)).sort()).toEqual([
      'companyName',
      'email',
      'name',
      'password',
    ])
    expect(result).toEqual({ accessToken: 'tok', member })
  })

  it.each([
    ['checkEmail', 400, 'INVALID_INPUT'],
    ['checkEmail', 500, 'INTERNAL_ERROR'],
    ['signup', 400, 'INVALID_INPUT'],
    ['signup', 409, 'EMAIL_ALREADY_EXISTS'],
    ['signup', 500, 'INTERNAL_ERROR'],
  ])('[3] %s: %i 응답은 code %s인 ApiError로 던진다', async (name, status, code) => {
    respondWith(status, { success: false, data: null, error: { code, message: '서버 메시지' } })

    const failure = await calls[name]().catch((e) => e)

    expect(failure).toBeInstanceOf(ApiError)
    expect(failure.code).toBe(code)
    expect(failure.status).toBe(status)
  })

  it.each(['checkEmail', 'signup'])(
    '[3] %s: 응답이 없으면(네트워크) NETWORK_ERROR인 ApiError로 던진다',
    async (name) => {
      http.defaults.adapter = () => Promise.reject(new Error('Network Error'))

      const failure = await calls[name]().catch((e) => e)

      expect(failure).toBeInstanceOf(ApiError)
      expect(failure.code).toBe('NETWORK_ERROR')
    },
  )

  // 함수마다 실제 응답 모양을 돌려준다
  const okData = { checkEmail: { available: true }, signup: { accessToken: 'tok', member } }

  it.each(['checkEmail', 'signup'])(
    '[4] %s: 요청 설정에 timeout을 넘기지 않는다 (제한 시간 없음)',
    async (name) => {
      respondWith(200, { success: true, data: okData[name] })

      await calls[name]()

      expect(captured.timeout).toBe(0)
    },
  )
})

describe('api/auth logout (FR-USER-02.10)', () => {
  let captured
  let calls

  beforeEach(() => {
    captured = undefined
    calls = 0
    http.defaults.adapter = (config) => {
      captured = config
      calls += 1
      return Promise.resolve({
        data: { success: true, data: null },
        status: 200,
        statusText: '',
        headers: {},
        config,
        request: {},
      })
    }
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('[7] logout()은 본문 없이 POST /auth/logout을 timeout 5000으로 한 번 보낸다', async () => {
    await logout()

    expect(calls).toBe(1)
    expect(captured.method).toBe('post')
    expect(captured.url).toBe('/auth/logout')
    expect([null, undefined]).toContain(captured.data)
    expect(captured.timeout).toBe(5000)
  })
})

describe('api/auth 비밀번호 찾기 (FR-USER-08.6)', () => {
  let captured
  let calls

  function respondWith(status, body) {
    http.defaults.adapter = (config) => {
      captured = config
      calls += 1
      const response = { data: body, status, statusText: '', headers: {}, config, request: {} }
      if (status >= 200 && status < 300) return Promise.resolve(response)
      const error = new Error(`Request failed with status code ${status}`)
      error.config = config
      error.response = response
      return Promise.reject(error)
    }
  }

  const call = {
    request: () => requestPasswordReset(' A@B.com '),
    confirm: () => confirmPasswordReset({ token: 'tok-1', newPassword: ' pass1234 ' }),
  }

  beforeEach(() => {
    captured = undefined
    calls = 0
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('requestPasswordReset(email)은 POST /auth/password-reset/request에 { email }만 가공 없이 한 번 싣고 결과는 null이다', async () => {
    respondWith(200, { success: true, data: null, error: null })

    const result = await call.request()

    expect(calls).toBe(1)
    expect(captured.method).toBe('post')
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe('/auth/password-reset/request')
    expect(JSON.parse(captured.data)).toEqual({ email: ' A@B.com ' })
    expect(captured.timeout).toBe(0)
    expect(result).toBeNull()
  })

  it('confirmPasswordReset({ token, newPassword })는 POST /auth/password-reset/confirm에 두 키만 가공 없이 싣고 결과는 null이다', async () => {
    respondWith(200, { success: true, data: null, error: null })

    const result = await confirmPasswordReset({
      token: 'tok-1',
      newPassword: ' pass1234 ',
      extra: 'x',
    })

    expect(calls).toBe(1)
    expect(captured.method).toBe('post')
    expect(captured.url).toBe('/auth/password-reset/confirm')
    expect(JSON.parse(captured.data)).toEqual({ token: 'tok-1', newPassword: ' pass1234 ' })
    expect(captured.timeout).toBe(0)
    expect(result).toBeNull()
  })

  it.each([
    ['request', 400, 'INVALID_INPUT', '이메일 형식이 올바르지 않아요'],
    ['request', 404, 'EMAIL_NOT_REGISTERED', '가입되지 않은 이메일이에요'],
    ['request', 429, 'TOO_MANY_REQUESTS', '잠시 후 다시 요청해 주세요'],
    ['request', 503, 'MAIL_SEND_FAILED', '메일을 보내지 못했어요. 잠시 후 다시 시도해 주세요'],
    ['request', 500, 'INTERNAL_ERROR', '서버 오류'],
    ['confirm', 400, 'INVALID_RESET_TOKEN', '링크가 만료되었거나 이미 사용됐어요'],
    ['confirm', 400, 'INVALID_INPUT', '이전과 다른 비밀번호를 입력해 주세요'],
    ['confirm', 500, 'INTERNAL_ERROR', '서버 오류'],
  ])(
    '%s %i %s → code · status · message가 그대로인 ApiError',
    async (name, status, code, message) => {
      respondWith(status, { success: false, data: null, error: { code, message } })

      const failure = await call[name]().catch((e) => e)

      expect(failure).toBeInstanceOf(ApiError)
      expect(failure.code).toBe(code)
      expect(failure.status).toBe(status)
      expect(failure.message).toBe(message)
    },
  )

  it.each(['request', 'confirm'])(
    '%s: 응답이 없으면(네트워크) NETWORK_ERROR인 ApiError',
    async (name) => {
      http.defaults.adapter = () => Promise.reject(new Error('Network Error'))

      const failure = await call[name]().catch((e) => e)

      expect(failure).toBeInstanceOf(ApiError)
      expect(failure.code).toBe('NETWORK_ERROR')
    },
  )
})
