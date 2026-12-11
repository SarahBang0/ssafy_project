// FR-USER-07.12 체크리스트 9: 가입 본문에 memberType·inviteCode를 더해도 없을 때는 지금처럼 네 키 그대로다
import { afterEach, describe, expect, it } from 'vitest'

import http from '../http'
import { signup } from '../auth'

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

describe('api/auth signup 초대 코드 (FR-USER-07.12)', () => {
  it('[9] memberType·inviteCode를 주면 본문은 email·password·name·memberType·inviteCode 다섯 키뿐이다 (companyName 없음)', async () => {
    respondCreated()

    await signup({
      email: 'a@b.com',
      password: 'pw1234567',
      name: '홍길동',
      memberType: 'COMPANY',
      inviteCode: 'K7MX4QPA',
    })

    expect(captured.url).toBe('/auth/signup')
    expect(JSON.parse(captured.data)).toEqual({
      email: 'a@b.com',
      password: 'pw1234567',
      name: '홍길동',
      memberType: 'COMPANY',
      inviteCode: 'K7MX4QPA',
    })
    expect(Object.keys(JSON.parse(captured.data))).not.toContain('companyName')
  })

  it('[9] memberType·inviteCode 없이 부르면 본문에 그 키가 없다 (기존 네 키)', async () => {
    respondCreated()

    await signup({ email: 'a@b.com', password: 'pw1234567', name: '홍길동', companyName: '가나다' })

    expect(Object.keys(JSON.parse(captured.data)).sort()).toEqual([
      'companyName',
      'email',
      'name',
      'password',
    ])
  })
})
