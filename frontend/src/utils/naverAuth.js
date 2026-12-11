import { internalPath } from '@/utils/redirectPath'

// 네이버 로그인 시작 (USER.md FR-USER-10.17). 구글(googleAuth.js)과 같은 방식이고, 네이버 쪽은 nonce · scope가 없다.
// state는 남이 만든 로그인 요청을 막는다.
const AUTHORIZE_URL = 'https://nid.naver.com/oauth2.0/authorize'
export const NAVER_AUTH_STORAGE_KEY = 'naverAuth'
export const NAVER_CALLBACK_PATH = '/auth/naver/callback'

// 빌드할 때 넣는 클라이언트 ID. 비었거나 공백뿐이면 null (버튼을 그리지 않는다)
export function naverClientId() {
  const value = import.meta.env.VITE_NAVER_CLIENT_ID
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

// state · redirect를 sessionStorage에 두고, 이동할 네이버 주소를 돌려준다. 클라이언트 ID가 없으면 null
export function startNaverLogin({ redirect = null } = {}) {
  const clientId = naverClientId()
  if (clientId === null) return null
  const state = randomToken()
  sessionStorage.setItem(
    NAVER_AUTH_STORAGE_KEY,
    JSON.stringify({ state, redirect: internalPath(redirect) }),
  )
  // 네이버 로그인 창이 브라우저 Accept-Language를 따라 영어로 뜨는 것을 막는다. 비공식 값, 지은 12/11 실측 (BUG-1444)
  const params = new URLSearchParams({
    response_type: 'code',
    client_id: clientId,
    redirect_uri: `${window.location.origin}${NAVER_CALLBACK_PATH}`,
    state,
    locale: 'ko_KR',
  })
  return `${AUTHORIZE_URL}?${params.toString()}`
}

// 돌아오는 화면이 저장 값을 한 번만 꺼낸다 (읽자마자 지운다, FR-USER-10.18). 없거나 깨졌으면 null
export function takeNaverAuth() {
  const raw = sessionStorage.getItem(NAVER_AUTH_STORAGE_KEY)
  sessionStorage.removeItem(NAVER_AUTH_STORAGE_KEY)
  if (raw === null) return null
  try {
    const value = JSON.parse(raw)
    if (typeof value?.state !== 'string') return null
    return { state: value.state, redirect: internalPath(value.redirect) }
  } catch {
    return null
  }
}
