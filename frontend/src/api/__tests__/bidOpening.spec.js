import { afterEach, beforeEach, describe, expect, it } from 'vitest'

import http from '../http'
import { getBidOpeningResult } from '../bidOpening'

// FR-BID-07.6 GET /api/bids/{bidNo}/opening-result (BID.md FR-BID-07 「응답 모양」)
const originalAdapter = http.defaults.adapter
let captured

const BODY = {
  bidNo: 'R26BK01743600',
  status: 'EMPTY',
  fetchedAt: '2026-12-14T11:20:00+09:00',
  totalCount: 0,
  firstPlace: null,
  rows: [],
}

beforeEach(() => {
  captured = undefined
  http.defaults.adapter = (config) => {
    captured = config
    return Promise.resolve({
      data: { success: true, data: BODY, error: null },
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

describe('getBidOpeningResult (FR-BID-07.6)', () => {
  it('GET /bids/{공고번호}/opening-result를 부르고(공고번호는 경로용 인코딩만) data를 그대로 돌려준다', async () => {
    await expect(getBidOpeningResult('R26BK01743600')).resolves.toEqual(BODY)
    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/bids/R26BK01743600/opening-result')

    await getBidOpeningResult('A/B 1')
    expect(captured.url).toBe('/bids/A%2FB%201/opening-result')
  })
})
