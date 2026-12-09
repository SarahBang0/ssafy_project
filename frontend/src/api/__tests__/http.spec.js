import { afterEach, beforeEach, describe, it, expect } from 'vitest'
import { AxiosError } from 'axios'

import ApiError from '../ApiError'
import http from '../http'

const originalAdapter = http.defaults.adapter

// 실제 네트워크 없이 axios 인스턴스의 adapter를 가짜로 바꾼다. 2xx 판정은 axios 기본 validateStatus가 한다.
function fakeResponse(status, data) {
  http.defaults.adapter = (config) => {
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

function fakeNoResponse() {
  http.defaults.adapter = (config) =>
    Promise.reject(new AxiosError('Network Error', 'ERR_NETWORK', config))
}

async function catchError(promise) {
  try {
    await promise
  } catch (e) {
    return e
  }
  throw new Error('오류가 던져지지 않았다')
}

describe('http 응답 인터셉터', () => {
  beforeEach(() => {
    http.defaults.adapter = originalAdapter
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('{ success: true, data }면 호출 결과가 data 자체다', async () => {
    fakeResponse(200, { success: true, data: { items: [1, 2], totalCount: 2 } })

    expect(await http.get('/bids')).toEqual({ items: [1, 2], totalCount: 2 })
  })

  it('{ success: true, data: null }도 성공이다 (null을 돌려준다)', async () => {
    fakeResponse(200, { success: true, data: null })

    expect(await http.delete('/watches/1')).toBeNull()
  })

  it('4xx 응답이면 본문 error의 code·message와 HTTP 상태를 담은 ApiError를 던진다', async () => {
    fakeResponse(404, {
      success: false,
      error: { code: 'BID_NOT_FOUND', message: '없는 공고예요' },
    })

    const error = await catchError(http.get('/bids/x'))

    expect(error).toBeInstanceOf(ApiError)
    expect(error).toBeInstanceOf(Error)
    expect(error.code).toBe('BID_NOT_FOUND')
    expect(error.message).toBe('없는 공고예요')
    expect(error.status).toBe(404)
    expect(error.cause).toBeInstanceOf(AxiosError)
    expect(error.cause.config.url).toBe('/bids/x')
  })

  it('5xx 응답도 ApiError를 던진다', async () => {
    fakeResponse(500, { success: false, error: { code: 'INTERNAL_ERROR', message: '서버 오류' } })

    const error = await catchError(http.get('/bids'))

    expect(error).toBeInstanceOf(ApiError)
    expect(error.code).toBe('INTERNAL_ERROR')
    expect(error.status).toBe(500)
  })

  it('2xx인데 success가 false면 ApiError를 던진다', async () => {
    fakeResponse(200, { success: false, error: { code: 'SOME_FAIL', message: '실패했어요' } })

    const error = await catchError(http.get('/bids'))

    expect(error).toBeInstanceOf(ApiError)
    expect(error.code).toBe('SOME_FAIL')
    expect(error.message).toBe('실패했어요')
    expect(error.status).toBe(200)
  })

  it('응답이 없으면(네트워크·타임아웃) code가 NETWORK_ERROR다', async () => {
    fakeNoResponse()

    const error = await catchError(http.get('/bids'))

    expect(error).toBeInstanceOf(ApiError)
    expect(error.code).toBe('NETWORK_ERROR')
    expect(error.status).toBeUndefined()
    expect(error.cause).toBeInstanceOf(AxiosError)
  })

  it('응답은 있는데 본문에 error가 없으면(프록시 502 HTML 등) code가 UNKNOWN_ERROR다', async () => {
    fakeResponse(502, '<html><body>Bad Gateway</body></html>')

    const error = await catchError(http.get('/bids'))

    expect(error).toBeInstanceOf(ApiError)
    expect(error.code).toBe('UNKNOWN_ERROR')
    expect(error.status).toBe(502)
  })

  // FR-MYPAGE-01.17: 서버가 message를 주지 않았을 때의 기본 글은 하십시오체 (문장 끝 온점 없음)
  it('본문에 error가 없으면 message는 「알 수 없는 오류가 발생했습니다」다', async () => {
    fakeResponse(502, '<html><body>Bad Gateway</body></html>')

    const error = await catchError(http.get('/bids'))

    expect(error.message).toBe('알 수 없는 오류가 발생했습니다')
  })
})
