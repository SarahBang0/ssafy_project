import { afterEach, expect, it } from 'vitest'

import http from '../http'
import { getPreSpecs } from '../preSpecs'

// FR-BID-02.37 사전규격 검색 API 모듈 (정한 것 37번). 실제 네트워크 없이 adapter를 가짜로 바꾼다 (recommended.spec.js 방식).
const originalAdapter = http.defaults.adapter

afterEach(() => {
  http.defaults.adapter = originalAdapter
})

it('GET /pre-specs를 params 그대로 부르고 data를 그대로 돌려준다', async () => {
  const data = {
    items: [{ preSpecNo: 'R26BD00271700', title: '통합 관제 시스템 구축', watched: false }],
    page: 2,
    size: 8,
    totalCount: 9,
    collectedAt: '2026-12-03T10:00:00+09:00',
  }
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

  const result = await getPreSpecs({ keyword: '서버', sort: 'closeAt', page: 2, size: 8 })

  expect(captured.method).toBe('get')
  expect(captured.url).toBe('/pre-specs')
  expect(captured.params).toEqual({ keyword: '서버', sort: 'closeAt', page: 2, size: 8 })
  expect(result).toEqual(data)
})
