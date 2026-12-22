import { internalPath } from '@/utils/redirectPath'

// 구글 로그인 시작 · 돌아올 때 확인 (USER.md FR-USER-10 프론트 정한 것 2 · 3 · 4번, FR-USER-10.7 · 10.8).
// state는 남이 만든 로그인 요청을 막고, nonce는 서버가 ID 토큰 안의 값과 비교한다 (정한 것 13번).
const AUTHORIZE_URL = 'https://accounts.google.com/o/oauth2/v2/auth'
export const GOOGLE_AUTH_STORAGE_KEY = 'googleAuth'
export const GOOGLE_CALLBACK_PATH = '/auth/google/callback'

// 빌드할 때 넣는 클라이언트 ID. 비었거나 공백뿐이면 null (버튼을 그리지 않는다)
export function googleClientId() {
  const value = import.meta.env.VITE_GOOGLE_CLIENT_ID
  return typeof value === 'string' && value.trim() !== '' ? value.trim() : null
}

// 32바이트 무작위 값을 base64url로
function randomToken() {
  const bytes = new Uint8Array(32)
  crypto.getRandomValues(bytes)
  return btoa(String.fromCharCode(...bytes))
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/, '')
}

// state · nonce · redirect를 sessionStorage에 두고, 이동할 구글 주소를 돌려준다. 클라이언트 ID가 없으면 null
export function startGoogleLogin({ redirect = null } = {}) {
  const clientId = googleClientId()
  if (clientId === null) return null
  const state = randomToken()
  const nonce = randomToken()
  sessionStorage.setItem(
    GOOGLE_AUTH_STORAGE_KEY,
    JSON.stringify({ state, nonce, redirect: internalPath(redirect) }),
  )
  const params = new URLSearchParams({
    client_id: clientId,
    redirect_uri: `${window.location.origin}${GOOGLE_CALLBACK_PATH}`,
    response_type: 'code',
    scope: 'openid email profile',
    // 구글 계정이 하나뿐이어도 계정 선택 화면을 띄운다 (FR-USER-10.23)
    prompt: 'select_account',
    state,
    nonce,
  })
  return `${AUTHORIZE_URL}?${params.toString()}`
}

// 돌아오는 화면이 저장 값을 한 번만 꺼낸다 (읽자마자 지운다). 없거나 깨졌으면 null
export function takeGoogleAuth() {
  const raw = sessionStorage.getItem(GOOGLE_AUTH_STORAGE_KEY)
  sessionStorage.removeItem(GOOGLE_AUTH_STORAGE_KEY)
  if (raw === null) return null
  try {
    const value = JSON.parse(raw)
    if (typeof value?.state !== 'string' || typeof value?.nonce !== 'string') return null
    return { state: value.state, nonce: value.nonce, redirect: internalPath(value.redirect) }
  } catch {
    return null
  }
}
