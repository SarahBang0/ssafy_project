import { afterEach, describe, expect, it } from 'vitest'

import http from '../http'
import ApiError from '../ApiError'
import { withdrawWithEmail } from '../members'

// FR-USER-10.9 수용 기준 3 · 4: 비밀번호 없는 회원의 탈퇴 본문은 { email } 하나 (서버 10.5)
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

describe('api/members withdrawWithEmail (FR-USER-10.9)', () => {
  afterEach(() => {
    http.defaults.adapter = originalAdapter
    captured = undefined
  })

  it('DELETE /members/me에 { email }만 가공 없이 싣고 결과는 data.rejoinableOn', async () => {
    respondWith(200, { success: true, data: { rejoinableOn: '2027-01-08' } })
    const result = await withdrawWithEmail(' A@Gmail.com ')
    expect(captured.method).toBe('delete')
    expect(captured.url).toBe('/members/me')
    expect(JSON.parse(captured.data)).toEqual({ email: ' A@Gmail.com ' })
    expect(result).toBe('2027-01-08')
  })

  it('data가 없으면 null', async () => {
    respondWith(200, { success: true, data: null })
    expect(await withdrawWithEmail('a@b.com')).toBeNull()
  })

  it('400 EMAIL_MISMATCH는 ApiError로 던진다', async () => {
    respondWith(400, {
      success: false,
      error: { code: 'EMAIL_MISMATCH', message: '가입한 이메일과 달라요' },
    })
    const error = await withdrawWithEmail('x@y.com').catch((e) => e)
    expect(error).toBeInstanceOf(ApiError)
    expect(error.code).toBe('EMAIL_MISMATCH')
    expect(error.status).toBe(400)
  })
})
