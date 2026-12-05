import { afterEach, beforeEach, describe, it, expect } from 'vitest'

import http from '../http'
import ApiError from '../ApiError'
import { changePassword, getMe, getRejoinDate, updateName, withdraw } from '../members'

const originalAdapter = http.defaults.adapter

describe('api/members (FR-USER-05.6)', () => {
  let captured
  let calls
  const member = {
    id: 1,
    name: '홍길동',
    email: 'a@b.com',
    role: 'OWNER',
    companyId: 10,
    companyName: '테스트(주)',
  }
  const passwordInput = {
    currentPassword: 'abc12345',
    newPassword: 'new12345',
    newPasswordConfirm: 'new12345',
  }

  // 실제 네트워크 없이 adapter를 가짜로 바꿔 요청 config를 붙잡고 공통 응답을 돌려준다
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
  // 호출이 거절되면 그 오류를, 거절되지 않으면 undefined를 돌려준다 (미구현이어도 테스트가 깨지지 않게)
  async function failureOf(call) {
    try {
      await call()
    } catch (e) {
      return e
    }
    return undefined
  }
  function errorBody(code) {
    return { success: false, data: null, error: { code, message: '서버 메시지' } }
  }

  const callers = {
    getMe: () => getMe(),
    updateName: () => updateName('홍길동'),
    changePassword: () => changePassword(passwordInput),
    withdraw: () => withdraw('pw'),
    getRejoinDate: () => getRejoinDate(),
  }
  const okData = {
    getMe: member,
    updateName: member,
    changePassword: null,
    withdraw: { rejoinableOn: '2027-01-02' },
    getRejoinDate: { rejoinableOn: '2027-01-02' },
  }

  beforeEach(() => {
    captured = undefined
    calls = 0
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('[1] getMe()는 본문 없이 GET /members/me를 한 번 보내고 결과는 member 그대로다', async () => {
    respondWith(200, { success: true, data: member })

    const result = await getMe()

    expect(calls).toBe(1)
    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/members/me')
    expect([null, undefined]).toContain(captured.data)
    expect(result).toEqual(member)
  })

  it('[2] updateName()은 PATCH /members/me에 이름을 가공 없이 { name }만 보내고 결과는 member다', async () => {
    respondWith(200, { success: true, data: member })

    const result = await updateName('  홍길동 ')

    expect(captured).toBeDefined()
    expect(captured.method).toBe('patch')
    expect(captured.url).toBe('/members/me')
    expect(JSON.parse(captured.data)).toEqual({ name: '  홍길동 ' })
    expect(result).toEqual(member)
  })

  it('[3] changePassword()는 PATCH /members/me/password에 currentPassword·newPassword 두 키만 보내고 결과는 null이다', async () => {
    respondWith(200, { success: true, data: null })

    const result = await changePassword(passwordInput)

    expect(captured).toBeDefined()
    expect(captured.method).toBe('patch')
    expect(captured.url).toBe('/members/me/password')
    expect(JSON.parse(captured.data)).toEqual({
      currentPassword: 'abc12345',
      newPassword: 'new12345',
    })
    expect(result).toBeNull()
  })

  it('[4] withdraw()는 DELETE /members/me에 { password }를 JSON 본문으로 싣고 결과는 data.rejoinableOn 문자열이다', async () => {
    respondWith(200, { success: true, data: { rejoinableOn: '2027-01-02' } })

    const result = await withdraw('pw 1234')

    expect(captured).toBeDefined()
    expect(captured.method).toBe('delete')
    expect(captured.url).toBe('/members/me')
    expect(JSON.parse(captured.data)).toEqual({ password: 'pw 1234' })
    expect(String(captured.headers.get('Content-Type')).toLowerCase()).toContain('application/json')
    expect(result).toBe('2027-01-02')
  })

  it('[4-1] getRejoinDate()는 본문 없이 GET /members/me/rejoin-date를 한 번 보내고 결과는 data.rejoinableOn 문자열 그대로다', async () => {
    respondWith(200, { success: true, data: { rejoinableOn: '2027-01-02' } })

    const result = await getRejoinDate()

    expect(calls).toBe(1)
    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/members/me/rejoin-date')
    expect([null, undefined]).toContain(captured.data)
    expect(result).toBe('2027-01-02')
  })

  it.each(['getRejoinDate', 'withdraw'])(
    '[4-2] %s: 형식은 검사하지 않고 문자열을 글자 그대로 돌려준다',
    async (name) => {
      respondWith(200, { success: true, data: { rejoinableOn: ' 2027-1-2 ' } })

      expect(await callers[name]()).toBe(' 2027-1-2 ')
    },
  )

  it.each([
    ['getRejoinDate', null],
    ['getRejoinDate', {}],
    ['getRejoinDate', { rejoinableOn: null }],
    ['withdraw', null],
    ['withdraw', {}],
    ['withdraw', { rejoinableOn: null }],
    ['getRejoinDate', undefined],
    ['withdraw', undefined],
  ])('[4-3] %s: data가 %j이면 결과는 null이다', async (name, data) => {
    respondWith(200, { success: true, data })

    expect(await callers[name]()).toBeNull()
  })

  it('[4-4] getRejoinDate({ signal })는 받은 signal을 요청 설정에 그대로 넘긴다 (FR-USER-09.7 취소용)', async () => {
    respondWith(200, { success: true, data: { rejoinableOn: '2027-01-02' } })
    const controller = new AbortController()

    const result = await getRejoinDate({ signal: controller.signal })

    expect(calls).toBe(1)
    expect(captured.signal).toBe(controller.signal)
    expect(result).toBe('2027-01-02')
  })

  it('[4-5] getRejoinDate: 취소된 signal이면 요청을 보내지 않고 status 없는 ApiError(NETWORK_ERROR)로 던진다', async () => {
    respondWith(200, { success: true, data: { rejoinableOn: '2027-01-02' } })
    const controller = new AbortController()
    controller.abort()

    const error = await failureOf(() => getRejoinDate({ signal: controller.signal }))

    expect(calls).toBe(0)
    expect(error).toBeInstanceOf(ApiError)
    expect(error.code).toBe('NETWORK_ERROR')
    expect(error.status).toBeUndefined()
  })

  it.each([
    ['getMe', '/members/me'],
    ['updateName', '/members/me'],
    ['changePassword', '/members/me/password'],
    ['withdraw', '/members/me'],
    ['getRejoinDate', '/members/me/rejoin-date'],
  ])(
    '[5] %s: 경로는 /api 없이 %s이고 baseURL이 /api이며 timeout을 정하지 않는다',
    async (name, url) => {
      respondWith(200, { success: true, data: okData[name] })

      await callers[name]()

      expect(captured).toBeDefined()
      expect(captured.url).toBe(url)
      expect(captured.baseURL).toBe('/api')
      expect(captured.timeout).toBe(0)
    },
  )

  it.each(['changePassword', 'withdraw'])(
    '[6] %s: 400 INVALID_CURRENT_PASSWORD는 code 그대로 status 400인 ApiError로 던진다',
    async (name) => {
      respondWith(400, errorBody('INVALID_CURRENT_PASSWORD'))

      const failure = await failureOf(callers[name])

      expect(failure).toBeInstanceOf(ApiError)
      expect(failure.code).toBe('INVALID_CURRENT_PASSWORD')
      expect(failure.status).toBe(400)
    },
  )

  it("[7] updateName('')는 400 INVALID_INPUT을 status 400인 ApiError로 던진다", async () => {
    respondWith(400, errorBody('INVALID_INPUT'))

    const failure = await failureOf(() => updateName(''))

    expect(failure).toBeInstanceOf(ApiError)
    expect(failure.code).toBe('INVALID_INPUT')
    expect(failure.status).toBe(400)
  })

  it('[8] getMe()는 401 UNAUTHORIZED를 status 401인 ApiError로 던진다', async () => {
    respondWith(401, errorBody('UNAUTHORIZED'))

    const failure = await failureOf(getMe)

    expect(failure).toBeInstanceOf(ApiError)
    expect(failure.code).toBe('UNAUTHORIZED')
    expect(failure.status).toBe(401)
  })

  it.each(['getMe', 'updateName', 'changePassword', 'withdraw', 'getRejoinDate'])(
    '[9] %s: 500 응답은 삼키지 않고 status 500인 ApiError로 거절한다',
    async (name) => {
      respondWith(500, errorBody('INTERNAL_ERROR'))

      const failure = await failureOf(callers[name])

      expect(failure).toBeInstanceOf(ApiError)
      expect(failure.code).toBe('INTERNAL_ERROR')
      expect(failure.status).toBe(500)
    },
  )

  it.each(['updateName', 'withdraw', 'getRejoinDate'])(
    '[10] %s: 응답이 없으면(네트워크) NETWORK_ERROR인 ApiError로 던진다',
    async (name) => {
      http.defaults.adapter = () => Promise.reject(new Error('Network Error'))

      const failure = await failureOf(callers[name])

      expect(failure).toBeInstanceOf(ApiError)
      expect(failure.code).toBe('NETWORK_ERROR')
    },
  )
})
