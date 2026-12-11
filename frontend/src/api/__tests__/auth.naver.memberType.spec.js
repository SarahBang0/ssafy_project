// FR-USER-07.15: 네이버 가입 본문에 memberType·inviteCode를 더해도 없을 때는 지금처럼 세 키 그대로다
import { afterEach, describe, expect, it } from 'vitest'

import http from '../http'
import { naverSignup } from '../auth'

const originalAdapter = http.defaults.adapter
let captured

function respondCreated() {
  http.defaults.adapter = (config) => {
    captured = config
    return Promise.resolve({
      data: { success: true, data: { accessToken: 'tok', member: { id: 1 } } },
      status: 201,
      statusText: '',
      headers: {},
      config,
      request: {},
    })
  }
}

afterEach(() => {
  http.defaults.adapter = originalAdapter
  captured = undefined
})

describe('api/auth naverSignup 세 갈래 (FR-USER-07.15)', () => {
  it('memberType·inviteCode를 주면 본문은 ticket·name·memberType·inviteCode 네 키뿐이다 (companyName 없음)', async () => {
    respondCreated()

    await naverSignup({
      ticket: 'T1',
      name: '김네이버',
      memberType: 'COMPANY',
      inviteCode: 'K7MX4QPA',
    })

    expect(captured.url).toBe('/auth/naver/signup')
    expect(JSON.parse(captured.data)).toEqual({
      ticket: 'T1',
      name: '김네이버',
      memberType: 'COMPANY',
      inviteCode: 'K7MX4QPA',
    })
  })

  it('memberType·inviteCode 없이 부르면 본문은 ticket·name·companyName 세 키 그대로다', async () => {
    respondCreated()

    await naverSignup({ ticket: 'T1', name: '김네이버', companyName: '한빛' })

    expect(JSON.parse(captured.data)).toEqual({
      ticket: 'T1',
      name: '김네이버',
      companyName: '한빛',
    })
  })
})
