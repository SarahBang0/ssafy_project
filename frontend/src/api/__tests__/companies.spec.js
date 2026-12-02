import { afterEach, beforeEach, describe, it, expect } from 'vitest'

import http from '../http'
import ApiError from '../ApiError'
import { getConditions, saveConditions } from '../companies'

const originalAdapter = http.defaults.adapter

describe('api/companies (FR-USER-04.6)', () => {
  let captured
  let calls
  const conditionKeys = [
    'budgetMax',
    'budgetMin',
    'categories',
    'excludeKeywords',
    'includeKeywords',
    'negotiationOnly',
  ]
  const filled = {
    includeKeywords: ['AI', '플랫폼'],
    excludeKeywords: ['유지보수'],
    budgetMin: 10000000,
    budgetMax: 50000000,
    categories: ['소프트웨어개발'],
    negotiationOnly: true,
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
    getConditions: () => getConditions(),
    saveConditions: () => saveConditions(filled),
  }

  beforeEach(() => {
    captured = undefined
    calls = 0
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('[1] getConditions()는 본문 없이 GET /companies/me/conditions를 한 번 보내고 결과는 응답 6키 그대로다', async () => {
    respondWith(200, { success: true, data: filled })

    const result = await getConditions()

    expect(calls).toBe(1)
    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/companies/me/conditions')
    expect([null, undefined]).toContain(captured.data)
    expect(result).toEqual(filled)
  })

  it('[2] saveConditions()는 PUT /companies/me/conditions에 입력을 가공 없이 보내고 결과는 입력이 아니라 응답 6키다', async () => {
    const input = {
      includeKeywords: ['  AI ', 'ai'],
      excludeKeywords: [],
      budgetMin: 0,
      budgetMax: null,
      categories: [],
      negotiationOnly: false,
    }
    const saved = { ...input, includeKeywords: ['AI'] }
    respondWith(200, { success: true, data: saved })

    const result = await saveConditions(input)

    expect(calls).toBe(1)
    expect(captured).toBeDefined()
    expect(captured.method).toBe('put')
    expect(captured.url).toBe('/companies/me/conditions')
    expect(JSON.parse(captured.data)).toEqual(input)
    expect(result).toEqual(saved)
  })

  it('[3] saveConditions()는 companyId·updatedAt이 섞인 객체에서도 본문에 6키만 보낸다', async () => {
    const input = { ...filled, companyId: 10, updatedAt: '2026-12-02T10:00:00+09:00' }
    respondWith(200, { success: true, data: filled })

    await saveConditions(input)

    expect(captured).toBeDefined()
    expect(Object.keys(JSON.parse(captured.data)).sort()).toEqual(conditionKeys)
  })

  it.each([
    ['getConditions', '/companies/me/conditions'],
    ['saveConditions', '/companies/me/conditions'],
  ])(
    '[4] %s: 경로는 /api 없이 %s이고 baseURL이 /api이며 timeout을 정하지 않는다',
    async (name, url) => {
      respondWith(200, { success: true, data: filled })

      await callers[name]()

      expect(captured).toBeDefined()
      expect(captured.url).toBe(url)
      expect(captured.baseURL).toBe('/api')
      expect(captured.timeout).toBe(0)
    },
  )

  const failureCases = ['getConditions', 'saveConditions'].flatMap((name) => [
    [name, 400, 'INVALID_INPUT'],
    [name, 401, 'UNAUTHORIZED'],
    [name, 403, 'FORBIDDEN'],
    [name, 500, 'INTERNAL_ERROR'],
  ])

  it.each(failureCases)(
    '[5] %s: %i %s 응답은 삼키지 않고 code·status 그대로 서버 메시지를 담은 ApiError로 거절한다',
    async (name, status, code) => {
      respondWith(status, errorBody(code))

      const failure = await failureOf(callers[name])

      expect(failure).toBeInstanceOf(ApiError)
      expect(failure.code).toBe(code)
      expect(failure.status).toBe(status)
      expect(failure.message).toBe('서버 메시지')
    },
  )

  it.each(['getConditions', 'saveConditions'])(
    '[6] %s: 응답이 없으면(네트워크) NETWORK_ERROR인 ApiError로 던진다',
    async (name) => {
      http.defaults.adapter = () => Promise.reject(new Error('Network Error'))

      const failure = await failureOf(callers[name])

      expect(failure).toBeInstanceOf(ApiError)
      expect(failure.code).toBe('NETWORK_ERROR')
    },
  )
})
