import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { AxiosError } from 'axios'

import ApiError from '../ApiError'
import http from '../http'
import { getBidPosts } from '../bids'

// FR-BID-04.2 공고별 관련 글 GET /api/bids/{bidNo}/posts?size=5 (서버 FR-BID-04.1 #1087 모양, BID.md FR-BID-04 정한 것 1번).
// 응답은 서버(FR-BID-04.1)와 같은 07 「글 목록」 모양의 가짜 값이다.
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
  items: [
    {
      postId: 12,
      category: 'QUESTION',
      title: '협상 계약 제안서, 몇 쪽이 적당할까요',
      author: { companyId: 3, companyName: '세움테크', withdrawn: false },
      createdAt: '2026-12-08T10:00:00+09:00',
      commentCount: 2,
    },
  ],
  page: 1,
  size: 5,
  totalCount: 1,
}

beforeEach(() => {
  captured = undefined
  callCount = 0
})
afterEach(() => {
  http.defaults.adapter = originalAdapter
})

describe('getBidPosts (FR-BID-04.2)', () => {
  it('GET /bids/{공고번호}/posts?size=5를 부르고 data를 그대로 돌려준다', async () => {
    fakeResponse(200, { success: true, data: BODY, error: null })

    await expect(getBidPosts('R26BK01774700')).resolves.toEqual(BODY)
    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/bids/R26BK01774700/posts')
    expect(captured.params).toEqual({ size: 5 })
  })

  it('size를 주면 그 값으로 부른다', async () => {
    fakeResponse(200, { success: true, data: BODY, error: null })
    await getBidPosts('R26BK01774700', { size: 3 })
    expect(captured.params).toEqual({ size: 3 })
  })

  it('공고번호는 경로용으로 인코딩만 한다', async () => {
    fakeResponse(200, { success: true, data: BODY, error: null })
    await getBidPosts('A/B 1')
    expect(captured.url).toBe('/bids/A%2FB%201/posts')
  })

  it('404 BID_NOT_FOUND는 ApiError로 reject한다', async () => {
    fakeResponse(404, {
      success: false,
      data: null,
      error: { code: 'BID_NOT_FOUND', message: '공고 없음' },
    })
    const error = await getBidPosts('R26BK01774700').catch((e) => e)
    expect(error).toBeInstanceOf(ApiError)
    expect(error.code).toBe('BID_NOT_FOUND')
    expect(error.status).toBe(404)
  })

  it('빈 공고번호는 요청 없이 400 INVALID_INPUT으로 reject한다', async () => {
    fakeResponse(200, { success: true, data: BODY, error: null })
    for (const value of ['', null, undefined]) {
      const error = await getBidPosts(value).catch((e) => e)
      expect(error).toBeInstanceOf(ApiError)
      expect(error.code).toBe('INVALID_INPUT')
    }
    expect(callCount).toBe(0)
  })
})
