// FR-USER-07.22 회사 구성원 목록 API (서버 07.19)
import { afterEach, describe, expect, it } from 'vitest'

import http from '../http'
import { getCompanyMembers } from '../companies'

const originalAdapter = http.defaults.adapter

afterEach(() => {
  http.defaults.adapter = originalAdapter
})

describe('api/companies getCompanyMembers (FR-USER-07.22)', () => {
  it('[1] GET /companies/me/members를 부르고 결과 배열을 그대로 돌려준다', async () => {
    const rows = [
      { id: 1, name: '홍길동', role: 'OWNER', joinedAt: '2026-12-01T09:00:00+09:00' },
      { id: 2, name: '김철수', role: 'MEMBER', joinedAt: '2026-12-02T09:00:00+09:00' },
    ]
    let captured
    http.defaults.adapter = (config) => {
      captured = config
      const body = { success: true, data: rows, error: null }
      return Promise.resolve({ data: body, status: 200, statusText: '', headers: {}, config })
    }

    const result = await getCompanyMembers()

    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/companies/me/members')
    expect(result).toEqual(rows)
  })
})
