import { afterEach, describe, expect, it } from 'vitest'

import http from '../http'
import { createComment, getComments } from '../comments'

// FR-BOARD-04.8 댓글 목록 API 모듈: GET /api/posts/{postId}/comments (page 없이), 성공하면 data를 돌려준다.
const originalAdapter = http.defaults.adapter

describe('FR-BOARD-04.8 getComments', () => {
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('GET /posts/7/comments를 쿼리 없이 보내고 응답의 data를 돌려준다', async () => {
    let captured
    const data = { items: [], page: 1, size: 20, totalCount: 0, commentCount: 0 }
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

    const result = await getComments(7)

    expect(captured.method).toBe('get')
    expect(captured.baseURL + captured.url).toBe('/api/posts/7/comments')
    expect(captured.params).toBeUndefined()
    expect(result).toEqual(data)
  })
})

describe('FR-BOARD-04.9 getComments', () => {
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('쪽 번호를 주면 GET /posts/7/comments를 params { page: 3 }으로 보낸다', async () => {
    let captured
    const data = { items: [], page: 3, size: 20, totalCount: 41, commentCount: 41 }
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

    const result = await getComments(7, 3)

    expect(captured.baseURL + captured.url).toBe('/api/posts/7/comments')
    expect(captured.params).toEqual({ page: 3 })
    expect(result).toEqual(data)
  })
})

describe('FR-BOARD-04.10 createComment', () => {
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('POST /posts/7/comments에 { content }만 보내고 응답의 data를 돌려준다', async () => {
    let captured
    const data = {
      commentId: 99,
      parentId: null,
      content: '안녕하세요',
      mine: true,
      deleted: false,
    }
    http.defaults.adapter = (config) => {
      captured = config
      return Promise.resolve({
        data: { success: true, data, error: null },
        status: 201,
        statusText: '',
        headers: {},
        config,
        request: {},
      })
    }

    const result = await createComment(7, { content: '안녕하세요' })

    expect(captured.method).toBe('post')
    expect(captured.baseURL + captured.url).toBe('/api/posts/7/comments')
    expect(JSON.parse(captured.data)).toEqual({ content: '안녕하세요' })
    expect(result).toEqual(data)
  })
})

describe('FR-BOARD-04.11 createComment 답글', () => {
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('parentId를 주면 POST /posts/7/comments에 { content, parentId }를 숫자로 보낸다', async () => {
    let captured
    const data = { commentId: 100, parentId: 5, content: '답글이에요', mine: true, deleted: false }
    http.defaults.adapter = (config) => {
      captured = config
      return Promise.resolve({
        data: { success: true, data, error: null },
        status: 201,
        statusText: '',
        headers: {},
        config,
        request: {},
      })
    }

    const result = await createComment(7, { content: '답글이에요', parentId: 5 })

    expect(captured.baseURL + captured.url).toBe('/api/posts/7/comments')
    expect(JSON.parse(captured.data)).toEqual({ content: '답글이에요', parentId: 5 })
    expect(result).toEqual(data)
  })
})
