import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { AxiosError } from 'axios'

import ApiError from '../ApiError'
import http from '../http'
import { getCategories } from '../categories.js'

// 목 데이터를 실제 API로 바꿈 (FR-BID-02.21): 02.12의 상수 목 테스트 [4] 2개는 지우고 아래 [1]·[2]로 바꿨다.

const originalAdapter = http.defaults.adapter

// 실제 네트워크 없이 adapter를 가짜로 바꿔 요청 config를 붙잡고 응답을 돌려준다 (bids.spec.js 방식).
let captured
let callCount

function fakeResponse(status, data) {
  http.defaults.adapter = (config) => {
    captured = config
    callCount += 1
    const response = { data, status, statusText: '', headers: {}, config, request: {} }
    if (config.validateStatus(status)) return Promise.resolve(response)
    return Promise.reject(
      new AxiosError(
        `Request failed with status code ${status}`,
        'ERR_BAD_RESPONSE',
        config,
        {},
        response,
      ),
    )
  }
}

async function catchError(promise) {
  try {
    await promise
  } catch (e) {
    return e
  }
  throw new Error('오류가 던져지지 않았다')
}

describe('getCategories (FR-BID-02.21)', () => {
  beforeEach(() => {
    captured = undefined
    callCount = 0
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('[1] GET /bids/categories를 파라미터 없이 한 번 부르고 받은 { groups, collectedAt }을 그대로 돌려준다', async () => {
    const data = {
      groups: [
        {
          largeName: '용역',
          count: 3,
          categories: [
            { name: 'SW 및 시스템 개발', count: 2 },
            { name: '교육서비스', count: 1 },
          ],
        },
        { largeName: null, count: 0, categories: [{ name: '임대', count: 0 }] },
      ],
      collectedAt: '2026-12-01T10:00:00+09:00',
    }
    fakeResponse(200, { success: true, data, error: null })

    const result = await getCategories()

    expect(callCount).toBe(1)
    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe('/bids/categories')
    expect(captured.params).toBeUndefined()
    expect(result).toStrictEqual(data)
  })

  it('[BUG-1394] 조건을 주면 그 객체를 params로 GET /bids/categories를 부른다', async () => {
    fakeResponse(200, { success: true, data: { groups: [], collectedAt: null }, error: null })
    const params = { keyword: '청소', includeClosed: true }

    await getCategories(params)

    expect(callCount).toBe(1)
    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/bids/categories')
    expect(captured.params).toStrictEqual(params)
  })

  it('[2] 서버가 500이면 같은 code·status의 ApiError로 거절한다', async () => {
    fakeResponse(500, {
      success: false,
      data: null,
      error: { code: 'INTERNAL_ERROR', message: '서버 오류가 발생했습니다.' },
    })

    const error = await catchError(getCategories())

    expect(error).toBeInstanceOf(ApiError)
    expect(error.code).toBe('INTERNAL_ERROR')
    expect(error.status).toBe(500)
  })
})
