// FR-USER-07.8 getMyMemberType: GET /members/me에서 memberType만 돌려준다.
import { afterEach, describe, expect, it } from 'vitest'

import http from '../http'
import { getMyMemberType } from '../members'

const originalAdapter = http.defaults.adapter

describe('api/members getMyMemberType (FR-USER-07.8)', () => {
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('GET /members/me를 부르고 응답의 memberType만 돌려준다', async () => {
    const data = { id: 1, name: '홍길동', memberType: 'PERSONAL' }
    const expected = 'PERSONAL'
    let captured
    http.defaults.adapter = (config) => {
      captured = config
      return Promise.resolve({
        data: { success: true, data, error: null },
        status: 200,
        statusText: 'OK',
        headers: {},
        config,
      })
    }

    await expect(getMyMemberType()).resolves.toBe(expected)
    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/members/me')
  })
})
