import { afterEach, beforeEach, describe, expect, it } from 'vitest'

import http from '../http'
import { naverLink, naverLogin, naverSignup } from '../auth'

// FR-USER-10.18 체크리스트 8: 세 함수는 경로 · 본문 그대로 보내고 결과는 data다
const originalAdapter = http.defaults.adapter

describe('api/auth 네이버 (FR-USER-10.18)', () => {
  let captured
  const result = { status: 'LOGGED_IN', accessToken: 'tok' }

  beforeEach(() => {
    captured = undefined
    http.defaults.adapter = (config) => {
      captured = config
      return Promise.resolve({
        data: { success: true, data: result },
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

  it.each([
    [
      'naverLogin',
      () => naverLogin({ code: 'C1', state: 'S-1_x' }),
      '/auth/naver',
      { code: 'C1', state: 'S-1_x' },
    ],
    [
      'naverSignup',
      () => naverSignup({ ticket: 'T1', name: '김네이버', companyName: ' 한빛(주) ' }),
      '/auth/naver/signup',
      { ticket: 'T1', name: '김네이버', companyName: ' 한빛(주) ' },
    ],
    [
      'naverLink',
      () => naverLink({ ticket: 'T1', password: ' pw ' }),
      '/auth/naver/link',
      { ticket: 'T1', password: ' pw ' },
    ],
  ])('[8] %s는 POST %s로 본문을 그대로 보내고 결과는 data다', async (_name, call, url, body) => {
    expect(await call()).toEqual(result)
    expect(captured.method).toBe('post')
    expect(captured.url).toBe(url)
    expect(JSON.parse(captured.data)).toEqual(body)
    expect(captured.timeout).toBe(0)
  })
})
