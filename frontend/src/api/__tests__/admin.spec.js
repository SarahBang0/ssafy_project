import { afterEach, describe, expect, it } from 'vitest'

import http from '../http'
import { getCollectLogs } from '../admin'

const originalAdapter = http.defaults.adapter

describe('api/admin getCollectLogs (FR-ADMIN-01.4)', () => {
  let captured

  function respondWith(status, body) {
    http.defaults.adapter = (config) => {
      captured = config
      const response = { data: body, status, statusText: '', headers: {}, config, request: {} }
      if (status >= 200 && status < 300) return Promise.resolve(response)
      const error = new Error(`Request failed with status code ${status}`)
      error.config = config
      error.response = response
      return Promise.reject(error)
    }
  }

  afterEach(() => {
    http.defaults.adapter = originalAdapter
    captured = undefined
  })

  it('GET /admin/collect-logs에 page · size만 보낸다 (거르기가 없으면 넣지 않는다)', async () => {
    const data = { items: [], page: 1, size: 20, totalCount: 0 }
    respondWith(200, { success: true, data, error: null })
    const result = await getCollectLogs({ page: 1, size: 20 })
    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/admin/collect-logs')
    expect(captured.params).toEqual({ page: 1, size: 20 })
    expect(result).toEqual(data)
  })

  it('종류 · 상태를 고르면 jobType · status를 그대로 담는다', async () => {
    respondWith(200, { success: true, data: { items: [] }, error: null })
    await getCollectLogs({ page: 2, size: 20, jobType: 'PRE_SPEC', status: 'FAILED' })
    expect(captured.params).toEqual({ page: 2, size: 20, jobType: 'PRE_SPEC', status: 'FAILED' })
  })

  it('403 FORBIDDEN은 status · code가 있는 ApiError로 던진다', async () => {
    respondWith(403, {
      success: false,
      data: null,
      error: { code: 'FORBIDDEN', message: '서버 메시지' },
    })
    await expect(getCollectLogs({ page: 1, size: 20 })).rejects.toMatchObject({
      status: 403,
      code: 'FORBIDDEN',
    })
  })
})
