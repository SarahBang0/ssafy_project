import { afterEach, beforeEach, describe, it, expect } from 'vitest'

import http from '../http'
import { refresh } from '../auth'

const originalAdapter = http.defaults.adapter

describe('api/auth refresh', () => {
  let captured
  const member = {
    id: 1,
    name: '홍길동',
    email: 'a@b.com',
    role: 'USER',
    companyId: 10,
    companyName: '테스트(주)',
  }

  beforeEach(() => {
    captured = undefined
    // 실제 네트워크 없이 adapter를 가짜로 바꿔 요청 config를 붙잡고 공통 응답을 돌려준다
    http.defaults.adapter = (config) => {
      captured = config
      return Promise.resolve({
        data: { success: true, data: { accessToken: 'new-token', member } },
        status: 200,
        statusText: '',
        headers: {},
        config,
        request: {},
      })
    }
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('[7] refresh()는 본문 없이 POST /auth/refresh를 timeout 5000으로 보내고 결과는 data다', async () => {
    const result = await refresh()

    expect(captured).toBeDefined()
    expect(captured.method).toBe('post')
    expect(captured.url).toBe('/auth/refresh')
    expect([null, undefined]).toContain(captured.data)
    expect(captured.timeout).toBe(5000)
    expect(result).toEqual({ accessToken: 'new-token', member })
  })
})
