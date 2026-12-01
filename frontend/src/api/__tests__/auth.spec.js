import { afterEach, beforeEach, describe, it, expect } from 'vitest'

import http from '../http'
import ApiError from '../ApiError'
import { login, refresh } from '../auth'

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
