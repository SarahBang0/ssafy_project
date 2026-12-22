import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import {
  GOOGLE_AUTH_STORAGE_KEY,
  googleClientId,
  startGoogleLogin,
  takeGoogleAuth,
} from '@/utils/googleAuth'

// FR-USER-10.7 수용 기준 1 · 2 · 3 (USER.md FR-USER-10 프론트 정한 것 2 · 3 · 4 · 5번).
// 클라이언트 ID는 테스트용 가짜 값이다 (실제 값은 레포에 넣지 않는다).
const CLIENT_ID = 'test-client.apps.googleusercontent.com'

function stored() {
  return JSON.parse(sessionStorage.getItem(GOOGLE_AUTH_STORAGE_KEY))
}

describe('FR-USER-10.7 googleAuth', () => {
  beforeEach(() => {
    sessionStorage.clear()
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', CLIENT_ID)
  })
  afterEach(() => {
    vi.unstubAllEnvs()
    sessionStorage.clear()
  })

  it.each([[''], ['   ']])('[1] 클라이언트 ID가 %j이면 null이고 시작하지 않는다', (value) => {
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', value)
    expect(googleClientId()).toBeNull()
    expect(startGoogleLogin()).toBeNull()
    expect(sessionStorage.getItem(GOOGLE_AUTH_STORAGE_KEY)).toBeNull()
  })

  it('[2] 구글 주소의 쿼리 값과 sessionStorage의 state · nonce가 같다', () => {
    const url = new URL(startGoogleLogin({ redirect: '/bids/R26BK01736987' }))
    expect(`${url.origin}${url.pathname}`).toBe('https://accounts.google.com/o/oauth2/v2/auth')
    const q = url.searchParams
    expect(q.get('client_id')).toBe(CLIENT_ID)
    expect(q.get('redirect_uri')).toBe(`${window.location.origin}/auth/google/callback`)
    expect(q.get('response_type')).toBe('code')
    expect(q.get('scope')).toBe('openid email profile')
    expect(q.get('prompt')).toBe('select_account')
    const saved = stored()
    expect(q.get('state')).toBe(saved.state)
    expect(q.get('nonce')).toBe(saved.nonce)
    expect(saved.redirect).toBe('/bids/R26BK01736987')
  })

  it('[2] state와 nonce는 서로 다르고, 누를 때마다 새 값이며 base64url 43자다', () => {
    startGoogleLogin()
    const first = stored()
    startGoogleLogin()
    const second = stored()
    expect(first.state).not.toBe(first.nonce)
    expect(second.state).not.toBe(first.state)
    expect(second.nonce).not.toBe(first.nonce)
    for (const value of [first.state, first.nonce]) expect(value).toMatch(/^[A-Za-z0-9_-]{43}$/)
  })

  it.each([['//evil.com'], ['https://evil.com'], [null]])(
    '[3] redirect %j는 null로 둔다',
    (redirect) => {
      startGoogleLogin({ redirect })
      expect(stored().redirect).toBeNull()
    },
  )

  it('takeGoogleAuth는 한 번만 꺼내고 지운다', () => {
    startGoogleLogin({ redirect: '/me' })
    const saved = stored()
    expect(takeGoogleAuth()).toEqual(saved)
    expect(sessionStorage.getItem(GOOGLE_AUTH_STORAGE_KEY)).toBeNull()
    expect(takeGoogleAuth()).toBeNull()
  })

  it.each([['깨진 JSON'], ['{"state":1}'], ['null']])(
    'takeGoogleAuth: 저장 값이 %s이면 null이고 지운다',
    (raw) => {
      sessionStorage.setItem(GOOGLE_AUTH_STORAGE_KEY, raw)
      expect(takeGoogleAuth()).toBeNull()
      expect(sessionStorage.getItem(GOOGLE_AUTH_STORAGE_KEY)).toBeNull()
    },
  )
})
