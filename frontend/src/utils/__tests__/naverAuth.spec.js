import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { NAVER_AUTH_STORAGE_KEY, naverClientId, startNaverLogin } from '@/utils/naverAuth'

// FR-USER-10.17 체크리스트 1 · 4 · 5 · 6. 클라이언트 ID는 테스트용 가짜 값이다 (실제 값은 레포에 넣지 않는다).
const CLIENT_ID = 'test-naver-client-id'

function stored() {
  return JSON.parse(sessionStorage.getItem(NAVER_AUTH_STORAGE_KEY))
}

describe('FR-USER-10.17 naverAuth', () => {
  beforeEach(() => {
    sessionStorage.clear()
    vi.stubEnv('VITE_NAVER_CLIENT_ID', CLIENT_ID)
  })
  afterEach(() => {
    vi.unstubAllEnvs()
    sessionStorage.clear()
  })

  it.each([[''], ['   ']])('[1] 클라이언트 ID가 %j이면 null이고 시작하지 않는다', (value) => {
    vi.stubEnv('VITE_NAVER_CLIENT_ID', value)
    expect(naverClientId()).toBeNull()
    expect(startNaverLogin()).toBeNull()
    expect(sessionStorage.getItem(NAVER_AUTH_STORAGE_KEY)).toBeNull()
  })

  it('[4] 네이버 주소의 쿼리는 다섯 개뿐이고 state가 저장 값과 같다', () => {
    const url = new URL(startNaverLogin({ redirect: '/bids/R26BK01736987' }))
    expect(`${url.origin}${url.pathname}`).toBe('https://nid.naver.com/oauth2.0/authorize')
    expect([...url.searchParams.keys()].sort()).toEqual([
      'client_id',
      'locale',
      'redirect_uri',
      'response_type',
      'state',
    ])
    const q = url.searchParams
    expect(q.get('response_type')).toBe('code')
    expect(q.get('client_id')).toBe(CLIENT_ID)
    expect(q.get('redirect_uri')).toBe(`${window.location.origin}/auth/naver/callback`)
    expect(q.get('state')).toBe(stored().state)
  })

  it('[5] state는 base64url 43자이고 누를 때마다 새 값이다', () => {
    startNaverLogin()
    const first = stored()
    startNaverLogin()
    const second = stored()
    expect(first.state).toMatch(/^[A-Za-z0-9_-]{43}$/)
    expect(second.state).toMatch(/^[A-Za-z0-9_-]{43}$/)
    expect(second.state).not.toBe(first.state)
  })

  it.each([
    ['/bids/R26BK01736987', '/bids/R26BK01736987'],
    ['//evil.com', null],
  ])('[6] redirect %j는 %j로 저장한다', (redirect, expected) => {
    startNaverLogin({ redirect })
    expect(stored().redirect).toBe(expected)
  })

  it('[7] BUG-1444 네이버 주소의 locale은 ko_KR이고 ui_locales는 없다', () => {
    const url = new URL(startNaverLogin())
    expect(url.searchParams.get('locale')).toBe('ko_KR')
    expect(url.searchParams.has('ui_locales')).toBe(false)
  })
})
