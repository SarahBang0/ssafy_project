import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { AxiosError } from 'axios'

import ApiError from '../ApiError'
import http from '../http'
import {
  countRecommendedBids,
  countRecommendedPreSpecs,
  getRecommendedBids,
  getRecommendedPreSpecs,
} from '../recommended'

// FR-MATCH-01.10 맞춤 API 모듈 (docs/tdd/FR-MATCH-01/FR-MATCH-01.10.md 케이스 1~7)
// FR-MYPAGE-01.3 수용 기준 1번: size 인자 (사전규격은 page·size만 보내고 sort는 계속 안 보낸다)
const originalAdapter = http.defaults.adapter

// 07 「맞춤 목록」·「맞춤 사전규격」 응답 모양 (5키). 공고 항목에는 score가 있고 사전규격 항목에는 없다.
const BIDS_DATA = {
  items: [
    {
      bidNoticeNo: 'R26BK01736987',
      bidNoticeOrd: '001',
      title: '국세청 AI 시스템 구축 ISMP 수립',
      demandAgencyName: '국세청',
      estimatedPrice: 1401818182,
      budgetAmount: 1553562760,
      closeAt: '2026-12-11T10:00:00+09:00',
      noticeKind: '변경공고',
      isNegotiation: true,
      watched: false,
      score: 3,
    },
  ],
  page: 2,
  size: 20,
  totalCount: 21,
  collectedAt: '2026-12-03T10:00:00+09:00',
}
const PRE_SPECS_DATA = {
  items: [
    {
      preSpecNo: 'R26BD00271700',
      title: '통합 관제 시스템 구축',
      demandAgencyName: '조달청',
      budgetAmount: 300000000,
      opinionCloseAt: '2026-12-08T18:00:00+09:00',
      registeredAt: '2026-12-01T09:00:00+09:00',
      attachmentUrl: null,
      watched: true,
    },
  ],
  page: 3,
  size: 20,
  totalCount: 41,
  collectedAt: '2026-12-03T10:00:00+09:00',
}

// 실제 네트워크 없이 adapter를 가짜로 바꿔 요청 config를 붙잡고 응답을 돌려준다 (watches.spec.js 방식).
// 이 spec은 인증 인터셉터를 붙이지 않는다 (main.js가 붙인다). 401은 재발급 없이 http.js가 ApiError로 바꾼다.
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

function fakeSuccess(data) {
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

// 붙잡은 요청의 실제 주소에서 쿼리 이름·값 목록을 읽는다 (순서와 상관없이 비교하려고 정렬).
function queryOf(config) {
  const uri = http.getUri(config)
  return [...new URL(uri, 'http://x').searchParams].sort(([a], [b]) => a.localeCompare(b))
}

describe('api/recommended (FR-MATCH-01.10)', () => {
  beforeEach(() => {
    captured = undefined
    callCount = 0
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('[1] getRecommendedBids({ sort, page })는 GET /bids/recommended(baseURL /api)를 params { sort, page }로 보내고 data를 그대로 돌려준다', async () => {
    fakeSuccess(BIDS_DATA)

    const result = await getRecommendedBids({ sort: 'closeAt', page: 2 })

    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe('/bids/recommended')
    expect(captured.params).toEqual({ sort: 'closeAt', page: 2 })
    expect(result).toStrictEqual(BIDS_DATA)
  })

  it('[2] getRecommendedPreSpecs({ page })는 GET /pre-specs/recommended(baseURL /api)를 params { page }로 보내고 data를 그대로 돌려준다', async () => {
    fakeSuccess(PRE_SPECS_DATA)

    const result = await getRecommendedPreSpecs({ page: 3 })

    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe('/pre-specs/recommended')
    expect(captured.params).toEqual({ page: 3 })
    expect(result).toStrictEqual(PRE_SPECS_DATA)
  })

  // FR-BID-01.66 15번(요구사항 변경): 사전규격에도 정렬이 생겨 sort를 보낸다
  it('[3] getRecommendedPreSpecs는 받은 sort·page·size를 보낸다', async () => {
    fakeSuccess(PRE_SPECS_DATA)

    await getRecommendedPreSpecs({ page: 2, sort: 'closeAt', size: 50 })

    expect(captured).toBeDefined()
    expect(captured.params).toEqual({ sort: 'closeAt', page: 2, size: 50 })
    expect(queryOf(captured)).toEqual([
      ['page', '2'],
      ['size', '50'],
      ['sort', 'closeAt'],
    ])
  })

  it('[4] getRecommendedBids({ sort })는 page가 undefined이면 실제 주소 쿼리에서 page를 뺀다', async () => {
    fakeSuccess(BIDS_DATA)

    await getRecommendedBids({ sort: 'score' })

    expect(captured).toBeDefined()
    expect(pathOf(captured)).toBe('/api/bids/recommended')
    expect(queryOf(captured)).toEqual([['sort', 'score']])
  })

  it('[5] getRecommendedBids는 규칙에 맞지 않는 sort·page도 고치거나 거르지 않고 그대로 보낸다', async () => {
    fakeSuccess(BIDS_DATA)

    await getRecommendedBids({ sort: 'CLOSEAT', page: 0 })

    expect(captured).toBeDefined()
    expect(captured.params).toEqual({ sort: 'CLOSEAT', page: 0 })
    expect(queryOf(captured)).toEqual([
      ['page', '0'],
      ['sort', 'CLOSEAT'],
    ])
  })

  it('[8] getRecommendedBids({ sort, page, size })는 params { sort, page, size }를 보낸다', async () => {
    fakeSuccess(BIDS_DATA)

    await getRecommendedBids({ sort: 'closeAt', page: 1, size: 3 })

    expect(captured).toBeDefined()
    expect(captured.params).toEqual({ sort: 'closeAt', page: 1, size: 3 })
    expect(queryOf(captured)).toEqual([
      ['page', '1'],
      ['size', '3'],
      ['sort', 'closeAt'],
    ])
  })

  it('[8] getRecommendedPreSpecs({ page, size })는 params { page, size }를 보내고 경로에 /api는 baseURL뿐이다', async () => {
    fakeSuccess(PRE_SPECS_DATA)

    await getRecommendedPreSpecs({ page: 1, size: 3 })

    expect(captured).toBeDefined()
    expect(captured.params).toEqual({ page: 1, size: 3 })
    expect(pathOf(captured)).toBe('/api/pre-specs/recommended')
    expect(queryOf(captured)).toEqual([
      ['page', '1'],
      ['size', '3'],
    ])
  })

  // FR-MATCH-02.9: 탭 건수용 두 함수는 같은 주소를 page 1 · size 1로 부르고 data를 그대로 돌려준다
  it('[02.9] countRecommendedBids()는 GET /bids/recommended를 params { page: 1, size: 1 }로 보낸다', async () => {
    fakeSuccess(BIDS_DATA)

    const result = await countRecommendedBids()

    expect(pathOf(captured)).toBe('/api/bids/recommended')
    expect(captured.params).toEqual({ page: 1, size: 1 })
    expect(result).toStrictEqual(BIDS_DATA)
  })

  it('[02.9] countRecommendedPreSpecs()는 GET /pre-specs/recommended를 params { page: 1, size: 1 }로 보낸다', async () => {
    fakeSuccess(PRE_SPECS_DATA)

    const result = await countRecommendedPreSpecs()

    expect(pathOf(captured)).toBe('/api/pre-specs/recommended')
    expect(captured.params).toEqual({ page: 1, size: 1 })
    expect(result).toStrictEqual(PRE_SPECS_DATA)
  })

  it('[8] size가 undefined이면 쿼리에서 빠져 기존 호출과 같다', async () => {
    fakeSuccess(BIDS_DATA)
    await getRecommendedBids({ sort: 'score', page: 2 })
    expect(queryOf(captured)).toEqual([
      ['page', '2'],
      ['sort', 'score'],
    ])

    fakeSuccess(PRE_SPECS_DATA)
    await getRecommendedPreSpecs({ page: 2 })
    expect(queryOf(captured)).toEqual([['page', '2']])
  })

  it('[8] size도 고치거나 거르지 않고 그대로 보낸다', async () => {
    fakeSuccess(BIDS_DATA)

    await getRecommendedBids({ size: 0 })

    expect(queryOf(captured)).toEqual([['size', '0']])
  })

  it.each([
    ['getRecommendedBids', getRecommendedBids, '/api/bids/recommended'],
    ['getRecommendedPreSpecs', getRecommendedPreSpecs, '/api/pre-specs/recommended'],
  ])('[6] %s를 인자 없이 부르면 오류 없이 쿼리 없는 GET을 보낸다', async (_name, call, path) => {
    fakeSuccess({ items: [], page: 1, size: 20, totalCount: 0, collectedAt: null })

    await call()

    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(pathOf(captured)).toBe(path)
    expect(queryOf(captured)).toEqual([])
  })

  describe('[7] 오류', () => {
    const calls = [
      ['getRecommendedBids', () => getRecommendedBids({ sort: 'score', page: 1 })],
      ['getRecommendedPreSpecs', () => getRecommendedPreSpecs({ page: 1 })],
    ]

    describe.each(calls)('%s', (_name, call) => {
      it.each([
        ['400 INVALID_INPUT', 400, 'INVALID_INPUT'],
        ['401 UNAUTHORIZED', 401, 'UNAUTHORIZED'],
        ['500 INTERNAL_ERROR', 500, 'INTERNAL_ERROR'],
      ])(
        '서버가 %s를 주면 같은 code·status·message의 ApiError로 reject하고 요청은 한 번뿐이다',
        async (_label, status, code) => {
          fakeFailure(status, code)

          const error = await catchError(call)

          expect(error).toBeInstanceOf(ApiError)
          expect(error.code).toBe(code)
          expect(error.status).toBe(status)
          expect(error.message).toBe('서버 메시지')
          expect(callCount).toBe(1)
        },
      )

      it('응답이 없으면(네트워크 실패) NETWORK_ERROR ApiError로 reject하고 요청은 한 번뿐이다', async () => {
        fakeNoResponse()

        const error = await catchError(call)

        expect(error).toBeInstanceOf(ApiError)
        expect(error.code).toBe('NETWORK_ERROR')
        expect(callCount).toBe(1)
      })
    })
  })
})
