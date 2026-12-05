import { afterEach, describe, expect, it } from 'vitest'

import http from '../http'
import { deletePost } from '../posts'

// FR-BOARD-01.11 글 지우기 API 모듈: DELETE /api/posts/{postId}, 성공하면 data(null)를 돌려준다.
const originalAdapter = http.defaults.adapter

describe('FR-BOARD-01.11 deletePost', () => {
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('DELETE /posts/7을 몸 없이 보내고 응답의 data(null)를 돌려준다', async () => {
    let captured
    http.defaults.adapter = (config) => {
      captured = config
      return Promise.resolve({
        data: { success: true, data: null, error: null },
        status: 200,
        statusText: '',
        headers: {},
        config,
        request: {},
      })
    }

    const result = await deletePost(7)

    expect(captured.method).toBe('delete')
    expect(captured.baseURL + captured.url).toBe('/api/posts/7')
    expect(captured.data).toBeUndefined()
    expect(result).toBeNull()
  })

  it('403 FORBIDDEN은 status가 403인 ApiError로 던진다', async () => {
    http.defaults.adapter = (config) =>
      Promise.reject(
        Object.assign(new Error('Request failed'), {
          isAxiosError: true,
          config,
          response: {
            status: 403,
            data: {
              success: false,
              data: null,
              error: { code: 'FORBIDDEN', message: '내가 쓴 글만 지울 수 있어요' },
            },
          },
        }),
      )

    await expect(deletePost(7)).rejects.toMatchObject({ status: 403, code: 'FORBIDDEN' })
  })
})
