import { afterEach, describe, expect, it } from 'vitest'

import http from '../http'
import { updatePost } from '../posts'

// FR-BOARD-01.10 글 고치기 API 모듈: PUT /api/posts/{postId}에 세 칸만 보내고, 성공하면 data를 돌려준다.
const originalAdapter = http.defaults.adapter

describe('FR-BOARD-01.10 updatePost', () => {
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('PUT /posts/7에 {category,title,content}만 보내고(제목은 그대로) 응답의 data를 돌려준다', async () => {
    let captured
    const updated = { postId: 7, category: 'QUESTION', title: ' 제목 ', mine: true }
    http.defaults.adapter = (config) => {
      captured = config
      return Promise.resolve({
        data: { success: true, data: updated, error: null },
        status: 200,
        statusText: '',
        headers: {},
        config,
        request: {},
      })
    }

    const result = await updatePost('7', {
      category: 'QUESTION',
      title: ' 제목 ',
      content: '본문',
      memberId: 9, // 섞여 들어와도 보내지 않는다
    })

    expect(captured.method).toBe('put')
    expect(captured.baseURL + captured.url).toBe('/api/posts/7')
    expect(JSON.parse(captured.data)).toEqual({
      category: 'QUESTION',
      title: ' 제목 ',
      content: '본문',
    })
    expect(result).toEqual(updated)
  })
})
