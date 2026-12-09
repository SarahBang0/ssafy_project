// FR-BOARD-03.4: 요청에 늘 bidNo(관련 공고, 없으면 null)를 담게 되어 기대 본문에 bidNo: null을 더함. 「다른 칸을 섞지 않는다」 확인은 그대로다.
import { afterEach, describe, expect, it } from 'vitest'

import http from '../http'
import { createPost } from '../posts'

// FR-BOARD-01.9 글 쓰기 API 모듈: POST /api/posts에 세 칸만 보내고, 성공하면 data를 돌려준다.
const originalAdapter = http.defaults.adapter

describe('FR-BOARD-01.9 createPost', () => {
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('POST /posts에 {category,title,content}만 보내고(제목은 그대로) 응답의 data를 돌려준다', async () => {
    let captured
    const created = { postId: 31, category: 'FREE', title: ' 제목 ', mine: true }
    http.defaults.adapter = (config) => {
      captured = config
      return Promise.resolve({
        data: { success: true, data: created, error: null },
        status: 201,
        statusText: '',
        headers: {},
        config,
        request: {},
      })
    }

    const result = await createPost({
      category: 'FREE',
      title: ' 제목 ',
      content: '본문',
      memberId: 9, // 섞여 들어와도 보내지 않는다
    })

    expect(captured.method).toBe('post')
    expect(captured.baseURL + captured.url).toBe('/api/posts')
    expect(JSON.parse(captured.data)).toEqual({
      category: 'FREE',
      title: ' 제목 ',
      content: '본문',
      bidNo: null,
    })
    expect(result).toEqual(created)
  })
})
