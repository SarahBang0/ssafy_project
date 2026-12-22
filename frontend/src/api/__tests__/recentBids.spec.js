import { afterEach, describe, expect, it } from 'vitest'

import http from '../http'
import { getRecentBids, recordRecentBid } from '../recentBids'

// FR-BID-08.3 최근 본 공고 기록 API 모듈
const originalAdapter = http.defaults.adapter

describe('api/recentBids (FR-BID-08.3)', () => {
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('[1] 번호를 encodeURIComponent로 인코딩해 본문 없이 POST한다', async () => {
    let captured
    http.defaults.adapter = (config) => {
      captured = config
      const data = { success: true, data: null, error: null }
      return Promise.resolve({ data, status: 200, statusText: '', headers: {}, config })
    }

    const result = await recordRecentBid('A/B C')

    expect(captured.method).toBe('post')
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe('/members/me/recent-bids/A%2FB%20C')
    expect(captured.data).toBeUndefined()
    expect(result).toBeNull()
  })
})

// FR-BID-08.4 최근 본 공고 목록 API 모듈
describe('FR-BID-08.4 getRecentBids', () => {
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('파라미터 없이 GET /members/me/recent-bids를 부르고 data를 돌려준다', async () => {
    const data = { items: [], collectedAt: null }
    let captured
    http.defaults.adapter = (config) => {
      captured = config
      return Promise.resolve({
        data: { success: true, data, error: null },
        status: 200,
        statusText: '',
        headers: {},
        config,
        request: {},
      })
    }

    await expect(getRecentBids()).resolves.toEqual(data)

    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/members/me/recent-bids')
    expect(captured.params).toBeUndefined()
  })
})
