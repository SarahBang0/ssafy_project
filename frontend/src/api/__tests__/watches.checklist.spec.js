import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { AxiosError } from 'axios'

import ApiError from '../ApiError'
import http from '../http'
import { addBidChecklist, addPreSpecChecklist } from '../watches'

// FR-PLAN-06.4 체크리스트에 담기 API 함수 (서버 FR-PLAN-06.3, 07 621행). 응답은 07 모양의 가짜 값이다.
const originalAdapter = http.defaults.adapter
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
const fakeFailure = (status, code) =>
  fakeResponse(status, { success: false, data: null, error: { code, message: '서버 메시지' } })

const BODY = {
  added: 1,
  skipped: 1,
  items: [{ itemId: 9, title: '직접생산확인 준비', done: false, sortOrder: 4 }],
}

beforeEach(() => {
  captured = undefined
  callCount = 0
})
afterEach(() => {
  http.defaults.adapter = originalAdapter
})

describe.each([
  ['addBidChecklist', addBidChecklist, 'R26BK01774700', '/watches/R26BK01774700/checklist'],
  [
    'addPreSpecChecklist',
    addPreSpecChecklist,
    'R26BD00271700',
    '/watches/pre-specs/R26BD00271700/checklist',
  ],
])('%s (FR-PLAN-06.4)', (_name, call, no, path) => {
  it('POST 본문 { titles }로 부르고 data { added, skipped, items }를 그대로 돌려준다', async () => {
    fakeResponse(200, { success: true, data: BODY, error: null })
    await expect(call(no, ['직접생산확인 준비', '기업 규모 확인'])).resolves.toEqual(BODY)
    expect(captured.method).toBe('post')
    expect(captured.url).toBe(path)
    expect(JSON.parse(captured.data)).toEqual({ titles: ['직접생산확인 준비', '기업 규모 확인'] })
  })

  it('번호는 경로용으로 인코딩만 한다', async () => {
    fakeResponse(200, { success: true, data: BODY, error: null })
    await call('A/B 1', ['x'])
    expect(captured.url).toBe(path.replace(no, 'A%2FB%201'))
  })

  it.each([
    [400, 'INVALID_INPUT'],
    [401, 'UNAUTHORIZED'],
    [404, 'WATCH_NOT_FOUND'],
  ])('%i %s는 status · code가 있는 ApiError로 reject한다', async (status, code) => {
    fakeFailure(status, code)
    const error = await call(no, ['x']).catch((e) => e)
    expect(error).toBeInstanceOf(ApiError)
    expect(error.status).toBe(status)
    expect(error.code).toBe(code)
  })

  it('응답이 없으면 NETWORK_ERROR ApiError다', async () => {
    http.defaults.adapter = (config) => {
      callCount += 1
      return Promise.reject(new AxiosError('Network Error', 'ERR_NETWORK', config))
    }
    const error = await call(no, ['x']).catch((e) => e)
    expect(error).toBeInstanceOf(ApiError)
    expect(error.code).toBe('NETWORK_ERROR')
  })

  it('번호가 비면 요청 없이 400 INVALID_INPUT', async () => {
    fakeResponse(200, { success: true, data: BODY, error: null })
    for (const value of ['', null, undefined]) {
      const error = await call(value, ['x']).catch((e) => e)
      expect(error.code).toBe('INVALID_INPUT')
    }
    expect(callCount).toBe(0)
  })
})
