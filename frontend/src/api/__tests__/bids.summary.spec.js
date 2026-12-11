import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { AxiosError } from 'axios'

import ApiError from '../ApiError'
import http from '../http'
import { getBidSummary, requestBidSummary } from '../bids'

// FR-BID-03.14 3줄 요약 조회 GET /api/bids/{bidNo}/summary (서버 FR-AI-02.5 #996 모양)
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

const BODY = {
  bidNoticeNo: 'R26BK01774700',
  bidNoticeOrd: '000',
  summary: {
    lines: ['민원 안내 챗봇을 만드는 사업입니다', '협상 계약입니다', '지역 제한은 서울입니다'],
    madeAt: '2026-12-08T09:00:00+09:00',
  },
}

beforeEach(() => {
  captured = undefined
  callCount = 0
})
afterEach(() => {
  http.defaults.adapter = originalAdapter
})

describe('getBidSummary (FR-BID-03.14)', () => {
  it('GET /bids/{공고번호}/summary를 부르고 data를 그대로 돌려준다', async () => {
    fakeResponse(200, { success: true, data: BODY, error: null })

    await expect(getBidSummary('R26BK01774700')).resolves.toEqual(BODY)
    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/bids/R26BK01774700/summary')
  })

  it('summary가 null인 응답도 성공으로 돌려준다', async () => {
    fakeResponse(200, { success: true, data: { ...BODY, summary: null }, error: null })

    await expect(getBidSummary('R26BK01774700')).resolves.toEqual({ ...BODY, summary: null })
  })

  it('공고번호는 경로용으로 인코딩만 한다', async () => {
    fakeResponse(200, { success: true, data: BODY, error: null })

    await getBidSummary('A/B 1')
    expect(captured.url).toBe('/bids/A%2FB%201/summary')
  })

  it('404 BID_NOT_FOUND는 ApiError로 reject한다', async () => {
    fakeResponse(404, {
      success: false,
      data: null,
      error: { code: 'BID_NOT_FOUND', message: '공고 없음' },
    })

    const error = await getBidSummary('R26BK01774700').catch((e) => e)
    expect(error).toBeInstanceOf(ApiError)
    expect(error.code).toBe('BID_NOT_FOUND')
    expect(error.status).toBe(404)
  })

  it.each([[''], [null], [undefined]])(
    '공고번호가 %s이면 요청 없이 INVALID_INPUT',
    async (bidNo) => {
      fakeResponse(200, { success: true, data: BODY, error: null })

      const error = await getBidSummary(bidNo).catch((e) => e)
      expect(error).toBeInstanceOf(ApiError)
      expect(error.code).toBe('INVALID_INPUT')
      expect(callCount).toBe(0)
    },
  )
})

// FR-AI-02.9 3줄 요약 만들기 요청 POST /api/bids/{bidNo}/summary (서버 FR-AI-02.7 머지 전, 07 명세·AI.md 계약)
describe('requestBidSummary (FR-AI-02.9)', () => {
  it.each([[200], [202]])(
    'POST /bids/{공고번호}/summary를 부르고 %s 응답을 {status, data}로 돌려준다',
    async (status) => {
      const data = status === 200 ? BODY : { ...BODY, summary: null }
      fakeResponse(status, { success: true, data, error: null })

      await expect(requestBidSummary('A/B 1')).resolves.toEqual({ status, data })
      expect(captured.method).toBe('post')
      expect(captured.url).toBe('/bids/A%2FB%201/summary')
    },
  )
})
