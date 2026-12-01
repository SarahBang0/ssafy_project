import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { AxiosError } from 'axios'

import ApiError from '../ApiError'
import http from '../http'
import { getHome } from '../home'

const originalAdapter = http.defaults.adapter

// 07 「홈 GET /api/home」 응답 data 모양
const HOME_DATA = {
  collectedAt: '2026-12-03T10:00:00+09:00',
  closingSoon: {
    totalCount: 1,
    items: [
      {
        bidNoticeNo: 'R26BK01736987',
        bidNoticeOrd: '001',
        title: '국세청 AI 시스템 구축 ISMP 수립',
        demandAgencyName: '국세청',
        estimatedPrice: 1401818182,
        budgetAmount: 1553562760,
        closeAt: '2026-12-04T10:00:00+09:00',
        noticeKind: '변경공고',
        isNegotiation: true,
        watched: false,
      },
    ],
  },
  today: { totalCount: 0, items: [] },
}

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

describe('api/home getHome (FR-BID-01.11)', () => {
  beforeEach(() => {
    captured = undefined
    callCount = 0
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('[1] GET /home을 한 번 부르고(주소 /api/home) 공통 응답 처리가 꺼낸 data를 그대로 돌려준다', async () => {
    fakeResponse(200, { success: true, data: HOME_DATA, error: null })

    const result = await getHome()

    expect(callCount).toBe(1)
    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/home')
    expect(http.getUri(captured)).toBe('/api/home')
    expect(result).toStrictEqual(HOME_DATA)
  })

  it('[2] http가 ApiError로 실패하면 getHome도 같은 코드·상태의 ApiError로 실패한다', async () => {
    fakeResponse(500, {
      success: false,
      data: null,
      error: { code: 'INTERNAL_ERROR', message: '서버 오류' },
    })

    let error
    try {
      await getHome()
    } catch (e) {
      error = e
    }

    expect(callCount).toBe(1)
    expect(error).toBeInstanceOf(ApiError)
    expect(error.code).toBe('INTERNAL_ERROR')
    expect(error.status).toBe(500)
  })
})
