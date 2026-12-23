import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { AxiosError } from 'axios'

import ApiError from '../ApiError'
import http from '../http'
import {
  getWatchCounts,
  getWatches,
  saveBidMemo,
  savePreSpecMemo,
  unwatchBid,
  unwatchPreSpec,
  watchBid,
  watchPreSpec,
} from '../watches'

// FR-WATCH-01.5 찜 API 모듈 (docs/tdd/FR-WATCH-01/FR-WATCH-01.5.md 케이스 1~6)
const originalAdapter = http.defaults.adapter

const BID_NO = 'R26BK01736987'
const PRE_SPEC_NO = 'R26BD00271700'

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

function fakeSuccess(data = null) {
  fakeResponse(200, { success: true, data, error: null })
}

function fakeFailure(status, code) {
  fakeResponse(status, { success: false, data: null, error: { code, message: '서버 메시지' } })
}

function fakeNoResponse() {
  http.defaults.adapter = (config) => {
    captured = config
    callCount += 1
    return Promise.reject(new AxiosError('Network Error', 'ERR_NETWORK', config))
  }
}

async function catchError(call) {
  try {
    await call()
  } catch (e) {
    return e
  }
  throw new Error('오류가 던져지지 않았다')
}

function pathOf(config) {
  return new URL(http.getUri(config), 'http://x').pathname
}

function queryOf(config) {
  const uri = http.getUri(config)
  return [...new URL(uri, 'http://x').searchParams].sort(([a], [b]) => a.localeCompare(b))
}

describe('api/watches (FR-WATCH-01.5)', () => {
  beforeEach(() => {
    captured = undefined
    callCount = 0
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it.each([
    ['watchBid', 'post', '/watches/R26BK01736987', watchBid, BID_NO],
    ['unwatchBid', 'delete', '/watches/R26BK01736987', unwatchBid, BID_NO],
    ['watchPreSpec', 'post', '/watches/pre-specs/R26BD00271700', watchPreSpec, PRE_SPEC_NO],
    ['unwatchPreSpec', 'delete', '/watches/pre-specs/R26BD00271700', unwatchPreSpec, PRE_SPEC_NO],
  ])('[1] %s는 %s %s(baseURL /api)를 보낸다', async (_name, method, url, call, no) => {
    fakeSuccess(null)

    await call(no)

    expect(captured).toBeDefined()
    expect(captured.method).toBe(method)
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe(url)
    expect(callCount).toBe(1)
  })

  it('[1] 인터셉터가 꺼낸 data를 그대로 돌려준다', async () => {
    fakeSuccess({ watchId: 7, stage: 'NOTICE' })

    const result = await watchBid(BID_NO)

    expect(result).toEqual({ watchId: 7, stage: 'NOTICE' })
  })

  it.each([
    ['watchBid', watchBid, '/watches/A%2FB%20C'],
    ['unwatchBid', unwatchBid, '/watches/A%2FB%20C'],
    ['watchPreSpec', watchPreSpec, '/watches/pre-specs/A%2FB%20C'],
    ['unwatchPreSpec', unwatchPreSpec, '/watches/pre-specs/A%2FB%20C'],
    ['saveBidMemo', (no) => saveBidMemo(no, '메모'), '/watches/A%2FB%20C/memo'],
    ['savePreSpecMemo', (no) => savePreSpecMemo(no, '메모'), '/watches/pre-specs/A%2FB%20C/memo'],
  ])("[2] %s는 번호 'A/B C'를 encodeURIComponent로 인코딩한다", async (_name, call, url) => {
    fakeSuccess(null)

    await call('A/B C')

    expect(captured).toBeDefined()
    expect(captured.url).toBe(url)
  })

  it.each([
    ['saveBidMemo', saveBidMemo, BID_NO, '/watches/R26BK01736987/memo'],
    ['savePreSpecMemo', savePreSpecMemo, PRE_SPEC_NO, '/watches/pre-specs/R26BD00271700/memo'],
  ])(
    '[3] %s는 앞뒤 공백이 있는 메모를 고치지 않고 PATCH 본문 { memo }로 보낸다',
    async (_name, call, no, url) => {
      fakeSuccess({ watchId: 7, memo: '메모' })

      await call(no, '  메모 ')

      expect(captured).toBeDefined()
      expect(captured.method).toBe('patch')
      expect(captured.url).toBe(url)
      expect(JSON.parse(captured.data)).toEqual({ memo: '  메모 ' })
    },
  )

  it.each([
    ['saveBidMemo', saveBidMemo, BID_NO],
    ['savePreSpecMemo', savePreSpecMemo, PRE_SPEC_NO],
  ])('[3] %s는 memo가 null이면 본문 { memo: null }을 보낸다', async (_name, call, no) => {
    fakeSuccess({ watchId: 7, memo: null })

    await call(no, null)

    expect(captured).toBeDefined()
    expect(JSON.parse(captured.data)).toEqual({ memo: null })
  })

  it('[4] getWatches({ page, size, sort })는 GET /watches에 세 값을 쿼리로 보낸다', async () => {
    const data = { items: [], page: 2, size: 20, totalCount: 0, collectedAt: null }
    fakeSuccess(data)

    const result = await getWatches({ page: 2, size: 20, sort: 'closeAt' })

    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(captured.baseURL).toBe('/api')
    expect(pathOf(captured)).toBe('/api/watches')
    expect(queryOf(captured)).toEqual([
      ['page', '2'],
      ['size', '20'],
      ['sort', 'closeAt'],
    ])
    expect(result).toEqual(data)
  })

  // FR-WATCH-03.10: 서버 거르기 status · type (서버 FR-WATCH-03.9 #1150 실제 쿼리와 같음, 2026-12-09 확인)
  it('[FR-WATCH-03.10] status · type도 쿼리로 보낸다', async () => {
    fakeSuccess({ items: [], page: 1, size: 20, totalCount: 0, collectedAt: null })

    await getWatches({ page: 1, sort: 'closeAt', status: 'STOPPED', type: 'PRE_SPEC' })

    expect(queryOf(captured)).toEqual([
      ['page', '1'],
      ['sort', 'closeAt'],
      ['status', 'STOPPED'],
      ['type', 'PRE_SPEC'],
    ])
  })

  it('getWatchCounts({ type })는 size=1로 건수만 묻는다 (FR-MYPAGE-01.35)', async () => {
    fakeSuccess({ items: [], page: 1, size: 1, totalCount: 3, collectedAt: null })

    await getWatchCounts({ type: 'PRE_SPEC' })

    expect(queryOf(captured)).toEqual([
      ['page', '1'],
      ['size', '1'],
      ['sort', 'closeAt'],
      ['type', 'PRE_SPEC'],
    ])
  })

  it('[4] 값이 undefined인 조건은 쿼리에서 빠진다', async () => {
    fakeSuccess({ items: [], page: 1, size: 20, totalCount: 0, collectedAt: null })

    await getWatches({ page: 3, size: undefined, sort: undefined })

    expect(captured).toBeDefined()
    expect(queryOf(captured)).toEqual([['page', '3']])
  })

  it('[4] 인자가 없으면 쿼리 없이 GET /watches를 보낸다', async () => {
    fakeSuccess({ items: [], page: 1, size: 20, totalCount: 0, collectedAt: null })

    await getWatches()

    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(pathOf(captured)).toBe('/api/watches')
    expect(queryOf(captured)).toEqual([])
  })

  it.each([
    ['watchBid', watchBid],
    ['unwatchBid', unwatchBid],
    ['watchPreSpec', watchPreSpec],
    ['unwatchPreSpec', unwatchPreSpec],
    ['saveBidMemo', (no) => saveBidMemo(no, '메모')],
    ['savePreSpecMemo', (no) => savePreSpecMemo(no, '메모')],
  ])(
    '[5] %s는 번호가 비어 있으면 요청 없이 400 INVALID_INPUT ApiError로 reject한다',
    async (_name, call) => {
      fakeSuccess(null)

      const errors = [
        await catchError(() => call('')),
        await catchError(() => call(null)),
        await catchError(() => call(undefined)),
      ]

      expect(callCount).toBe(0)
      for (const error of errors) {
        expect(error).toBeInstanceOf(ApiError)
        expect(error.code).toBe('INVALID_INPUT')
        expect(error.status).toBe(400)
      }
    },
  )

  it.each([
    ['404 BID_NOT_FOUND', () => watchBid(BID_NO), 404, 'BID_NOT_FOUND'],
    ['404 PRE_SPEC_NOT_FOUND', () => watchPreSpec(PRE_SPEC_NO), 404, 'PRE_SPEC_NOT_FOUND'],
    ['404 WATCH_NOT_FOUND', () => saveBidMemo(BID_NO, '메모'), 404, 'WATCH_NOT_FOUND'],
    ['401 UNAUTHORIZED', () => unwatchBid(BID_NO), 401, 'UNAUTHORIZED'],
  ])(
    '[6] 서버가 %s를 주면 같은 code·status의 ApiError로 reject하고 요청은 한 번뿐이다',
    async (_label, call, status, code) => {
      fakeFailure(status, code)

      const error = await catchError(call)

      expect(error).toBeInstanceOf(ApiError)
      expect(error.code).toBe(code)
      expect(error.status).toBe(status)
      expect(callCount).toBe(1)
    },
  )

  it('[6] 응답이 없으면(네트워크 실패) NETWORK_ERROR ApiError로 reject하고 요청은 한 번뿐이다', async () => {
    fakeNoResponse()

    const error = await catchError(() => watchBid(BID_NO))

    expect(error).toBeInstanceOf(ApiError)
    expect(error.code).toBe('NETWORK_ERROR')
    expect(callCount).toBe(1)
  })
})
