import { afterEach, beforeEach, describe, expect, it } from 'vitest'

import http from '../http'
import { followAgency, getFollowingAgencies, unfollowAgency } from '../agencies'

const originalAdapter = http.defaults.adapter

// FR-FOLLOW-03.9 기관 팔로우 API 모듈 (07 「기관 팔로우」·「기관 팔로우 취소」)
describe('api/agencies 팔로우 (FR-FOLLOW-03.9)', () => {
  let captured

  // 실제 네트워크 없이 adapter를 가짜로 바꿔 요청 config를 붙잡고 공통 응답을 돌려준다
  function respondWith(data) {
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
  }

  beforeEach(() => {
    captured = undefined
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('followAgency는 본문 없이 POST /agencies/{code}/follow를 보내고 data를 돌려준다', async () => {
    respondWith({ following: true, alreadyFollowing: false })

    const result = await followAgency('7010000')

    expect(captured.method).toBe('post')
    expect(captured.url).toBe('/agencies/7010000/follow')
    expect([null, undefined]).toContain(captured.data)
    expect(result).toEqual({ following: true, alreadyFollowing: false })
  })

  it('unfollowAgency는 DELETE /agencies/{code}/follow를 보내고 data를 돌려준다', async () => {
    respondWith({ following: false })

    const result = await unfollowAgency('7010000')

    expect(captured.method).toBe('delete')
    expect(captured.url).toBe('/agencies/7010000/follow')
    expect(result).toEqual({ following: false })
  })

  it.each([
    ['followAgency', followAgency],
    ['unfollowAgency', unfollowAgency],
  ])('%s는 공백이 든 코드를 encodeURIComponent로 넣는다 (A 1 → A%%201)', async (_, call) => {
    respondWith({ following: true })

    await call('A 1')

    expect(captured.url).toBe('/agencies/A%201/follow')
  })

  it('getFollowingAgencies는 GET /me/following-agencies에 page·size만 보내고 data를 돌려준다 (FR-FOLLOW-03.10)', async () => {
    const body = { items: [], page: 2, size: 20, totalCount: 0 }
    respondWith(body)

    const result = await getFollowingAgencies({ page: 2, size: 20 })

    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/me/following-agencies')
    expect(captured.params).toEqual({ page: 2, size: 20 })
    expect(result).toEqual(body)
  })
})
