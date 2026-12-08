import { afterEach, beforeEach, describe, expect, it } from 'vitest'

import ApiError from '../ApiError'
import http from '../http'
import {
  getCompanyCard,
  getCompanyPosts,
  getCompanyReviews,
  getFollowers,
  getMyFollowers,
  getMyFollowing,
} from '../companyCards'

const originalAdapter = http.defaults.adapter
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

const page = { items: [], page: 1, size: 20, totalCount: 0 }

describe('api/companyCards 회사 화면 (FR-FOLLOW-01.5)', () => {
  beforeEach(() => {
    captured = undefined
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('getCompanyCard(7)은 GET /companies/7을 보내고 data를 그대로 돌려준다', async () => {
    // 07 「회사 카드」 응답 모양 (키 11개, 서버 01.9)
    const card = {
      companyId: 7,
      companyName: '다온',
      industry: null,
      regionName: '부산광역시',
      scale: 'SME',
      directProduction: null,
      licenses: [],
      joinedAt: '2026-11-03T10:00:00+09:00',
      followerCount: 1,
      followingCount: 0,
      following: false,
    }
    respondWith(200, { success: true, data: card, error: null })

    const result = await getCompanyCard(7)

    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/companies/7')
    expect(captured.params).toBeUndefined()
    expect(result).toEqual(card)
  })

  it.each([
    ['getCompanyPosts', getCompanyPosts, '/companies/7/posts'],
    ['getCompanyReviews', getCompanyReviews, '/companies/7/reviews'],
    ['getFollowers', getFollowers, '/companies/7/followers'],
  ])('%s는 GET %s에 page · size만 싣는다 (기본 1 · 20, sort 없음)', async (_, fn, url) => {
    respondWith(200, { success: true, data: page, error: null })

    expect(await fn(7)).toEqual(page)
    expect(captured.method).toBe('get')
    expect(captured.url).toBe(url)
    expect(captured.params).toEqual({ page: 1, size: 20 })

    await fn(7, { page: 3, size: 10 })
    expect(captured.params).toEqual({ page: 3, size: 10 })
  })

  it('404 COMPANY_NOT_FOUND는 code · status가 그대로인 ApiError', async () => {
    respondWith(404, {
      success: false,
      data: null,
      error: { code: 'COMPANY_NOT_FOUND', message: '회사를 찾을 수 없어요' },
    })

    const failure = await getCompanyCard(9).catch((e) => e)

    expect(failure).toBeInstanceOf(ApiError)
    expect(failure.code).toBe('COMPANY_NOT_FOUND')
    expect(failure.status).toBe(404)
  })
})

describe('api/companyCards 관심 기업 (FR-FOLLOW-01.6)', () => {
  beforeEach(() => {
    captured = undefined
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it.each([
    ['getMyFollowing', getMyFollowing, '/me/following'],
    ['getMyFollowers', getMyFollowers, '/me/followers'],
  ])(
    '%s는 GET %s를 부르고 data를 그대로 돌려준다 (기본 1쪽 · 20개, 최근순은 sort 없음)',
    async (_, fn, url) => {
      respondWith(200, { success: true, data: page, error: null })

      expect(await fn()).toEqual(page)
      expect(captured.method).toBe('get')
      expect(captured.url).toBe(url)
      expect(captured.params).toEqual({ page: 1, size: 20 })

      await fn({ page: 2, size: 20, sort: 'recent' })
      expect(captured.params).toEqual({ page: 2, size: 20 })
    },
  )

  it.each([
    ['oldest', 'oldest'],
    ['name', 'name'],
  ])('정렬 %s → sort=%s', async (sort, value) => {
    respondWith(200, { success: true, data: page, error: null })

    await getMyFollowing({ page: 1, size: 20, sort })
    expect(captured.params).toEqual({ page: 1, size: 20, sort: value })
    await getMyFollowers({ page: 1, size: 20, sort })
    expect(captured.params).toEqual({ page: 1, size: 20, sort: value })
  })

  it('401은 ApiError로 던진다', async () => {
    respondWith(401, { success: false, data: null, error: { code: 'UNAUTHORIZED', message: 'x' } })

    const failure = await getMyFollowing().catch((e) => e)

    expect(failure).toBeInstanceOf(ApiError)
    expect(failure.status).toBe(401)
  })
})
