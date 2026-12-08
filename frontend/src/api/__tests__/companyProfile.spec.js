import { afterEach, beforeEach, describe, it, expect } from 'vitest'

import http from '../http'
import ApiError from '../ApiError'
import { getProfile, saveProfile } from '../companies'
import { getRegions } from '../regions'
import { searchLicenses } from '../licenses'

const originalAdapter = http.defaults.adapter

describe('api/회사 프로필·지역·면허 (FR-USER-03.9)', () => {
  let captured
  let calls
  const profileKeys = [
    'businessNo',
    'directProduction',
    'directProductionItems',
    'industry',
    'licenses',
    'name',
    'region',
    'scale',
  ]
  const profile = {
    id: 10,
    name: '새이름',
    businessNo: null,
    region: null,
    industry: null,
    licenses: [],
  }
  const regions = [
    { name: '서울특별시', districts: ['강남구', '종로구'] },
    { name: '세종특별자치시', districts: [] },
  ]
  const licenses = [{ code: '0036', name: '정보통신공사업' }]

  // 실제 네트워크 없이 adapter를 가짜로 바꿔 요청 config를 붙잡고 공통 응답을 돌려준다
  function respondWith(status, body) {
    http.defaults.adapter = (config) => {
      captured = config
      calls += 1
      const response = { data: body, status, statusText: '', headers: {}, config, request: {} }
      if (status >= 200 && status < 300) return Promise.resolve(response)
      const error = new Error(`Request failed with status code ${status}`)
      error.config = config
      error.response = response
      return Promise.reject(error)
    }
  }
  // 호출이 거절되면 그 오류를, 거절되지 않으면 undefined를 돌려준다 (미구현이어도 테스트가 깨지지 않게)
  async function failureOf(call) {
    try {
      await call()
    } catch (e) {
      return e
    }
    return undefined
  }
  function errorBody(code) {
    return { success: false, data: null, error: { code, message: '서버 메시지' } }
  }

  const callers = {
    getProfile: () => getProfile(),
    saveProfile: () =>
      saveProfile({
        name: '새이름',
        businessNo: null,
        region: null,
        industry: null,
        licenses: [],
      }),
    getRegions: () => getRegions(),
    searchLicenses: () => searchLicenses('정보통신공사'),
  }
  const successBodies = {
    getProfile: profile,
    saveProfile: profile,
    getRegions: { regions },
    searchLicenses: { licenses },
  }

  beforeEach(() => {
    captured = undefined
    calls = 0
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('[1] getProfile()는 본문 없이 GET /companies/me를 한 번 보내고 결과는 응답 6키 그대로다', async () => {
    respondWith(200, { success: true, data: profile })

    const result = await getProfile()

    expect(calls).toBe(1)
    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/companies/me')
    expect([null, undefined]).toContain(captured.data)
    expect(result).toEqual(profile)
  })

  it('[2] saveProfile()는 PUT /companies/me에 입력(licenses 포함)을 가공 없이 보내고 결과는 입력이 아니라 응답 6키다', async () => {
    const input = {
      name: ' 새이름 ',
      businessNo: '123-45-67890',
      region: '경기도 수원시',
      industry: null,
      licenses: [{ code: '1468' }, { code: '0036' }],
      scale: 'SME',
      directProduction: true,
      directProductionItems: '소프트웨어 개발',
    }
    const saved = {
      id: 10,
      name: '새이름',
      businessNo: '1234567890',
      region: '경기도 수원시',
      industry: null,
      licenses: [
        { code: '1468', name: '소프트웨어사업자(컴퓨터관련서비스사업)' },
        { code: '0036', name: '정보통신공사업' },
      ],
    }
    respondWith(200, { success: true, data: saved })

    const result = await saveProfile(input)

    expect(calls).toBe(1)
    expect(captured).toBeDefined()
    expect(captured.method).toBe('put')
    expect(captured.url).toBe('/companies/me')
    expect(JSON.parse(captured.data)).toEqual(input)
    expect(result).toEqual(saved)
  })

  it('[3] saveProfile()는 id가 섞인 객체에서도 본문에 8키만 보내고, 넘기지 않은 scale·directProduction·directProductionItems는 null로 보낸다 (FR-BID-06.11 전체 교체)', async () => {
    const input = {
      id: 99,
      name: '새이름',
      businessNo: null,
      region: null,
      industry: null,
      licenses: [{ code: '0036' }],
    }
    respondWith(200, { success: true, data: profile })

    await saveProfile(input)

    expect(captured).toBeDefined()
    const body = JSON.parse(captured.data)
    expect(Object.keys(body).sort()).toEqual(profileKeys)
    expect(body.licenses).toEqual([{ code: '0036' }])
    expect(body).toMatchObject({ scale: null, directProduction: null, directProductionItems: null })
  })

  it('[3] saveProfile()는 licenses가 []이면 []를 그대로 보낸다 (칩이 없으면 서버가 면허를 모두 지운다)', async () => {
    respondWith(200, { success: true, data: profile })

    await saveProfile({
      name: '새이름',
      businessNo: null,
      region: null,
      industry: null,
      licenses: [],
    })

    expect(captured).toBeDefined()
    expect(JSON.parse(captured.data).licenses).toEqual([])
  })

  it('[4] getRegions()는 GET /regions를 한 번 보내고 결과는 regions 배열 그대로다', async () => {
    respondWith(200, { success: true, data: { regions } })

    const result = await getRegions()

    expect(calls).toBe(1)
    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/regions')
    expect(result).toEqual(regions)
  })

  it('[5] searchLicenses()는 GET /licenses를 한 번 보내고 params가 { keyword }이며 결과는 licenses 배열 그대로다', async () => {
    respondWith(200, { success: true, data: { licenses } })

    const result = await searchLicenses('정보통신공사')

    expect(calls).toBe(1)
    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/licenses')
    expect(captured.params).toEqual({ keyword: '정보통신공사' })
    expect(result).toEqual(licenses)
  })

  it.each([[' 정보 통신 '], ['']])(
    '[6] searchLicenses(%j)는 요청을 한 번 보내고 params.keyword가 넣은 값 그대로다',
    async (keyword) => {
      respondWith(200, { success: true, data: { licenses: [] } })

      await searchLicenses(keyword)

      expect(calls).toBe(1)
      expect(captured).toBeDefined()
      expect(captured.params).toEqual({ keyword })
    },
  )

  it.each([
    ['getProfile', '/companies/me'],
    ['saveProfile', '/companies/me'],
    ['getRegions', '/regions'],
    ['searchLicenses', '/licenses'],
  ])(
    '[7] %s: 경로는 /api 없이 %s이고 baseURL이 /api이며 timeout을 정하지 않는다',
    async (name, url) => {
      respondWith(200, { success: true, data: successBodies[name] })

      await callers[name]()

      expect(captured).toBeDefined()
      expect(captured.url).toBe(url)
      expect(captured.baseURL).toBe('/api')
      expect(captured.timeout).toBe(0)
    },
  )

  const failureCases = [
    ['saveProfile', 400, 'INVALID_INPUT'],
    ['saveProfile', 401, 'UNAUTHORIZED'],
    ['saveProfile', 403, 'FORBIDDEN'],
    ['saveProfile', 500, 'INTERNAL_ERROR'],
    ...['getProfile', 'getRegions', 'searchLicenses'].flatMap((name) => [
      [name, 401, 'UNAUTHORIZED'],
      [name, 500, 'INTERNAL_ERROR'],
    ]),
  ]

  it.each(failureCases)(
    '[8] %s: %i %s 응답은 삼키지 않고 code·status 그대로 서버 메시지를 담은 ApiError로 거절한다',
    async (name, status, code) => {
      respondWith(status, errorBody(code))

      const failure = await failureOf(callers[name])

      expect(failure).toBeInstanceOf(ApiError)
      expect(failure.code).toBe(code)
      expect(failure.status).toBe(status)
      expect(failure.message).toBe('서버 메시지')
    },
  )

  it.each(['getProfile', 'saveProfile', 'getRegions', 'searchLicenses'])(
    '[9] %s: 응답이 없으면(네트워크) NETWORK_ERROR인 ApiError로 던진다',
    async (name) => {
      http.defaults.adapter = () => Promise.reject(new Error('Network Error'))

      const failure = await failureOf(callers[name])

      expect(failure).toBeInstanceOf(ApiError)
      expect(failure.code).toBe('NETWORK_ERROR')
    },
  )
})
