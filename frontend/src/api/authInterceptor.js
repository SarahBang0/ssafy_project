import ApiError from './ApiError'
import { refresh } from './auth'

// 인증 API의 401은 재발급 대상이 아니다 (재발급 자체가 401이어도 반복하지 않는다).
// 구글 · 네이버 세 API도 Access 없이 부른다. 잇기의 401은 비밀번호가 틀린 것이지 로그인 만료가 아니다 (USER.md FR-USER-10 프론트 정한 것 10번).
const AUTH_API_PATHS = [
  '/auth/login',
  '/auth/refresh',
  '/auth/logout',
  '/auth/google',
  '/auth/google/signup',
  '/auth/google/link',
  '/auth/naver',
  '/auth/naver/signup',
  '/auth/naver/link',
]
// 이미 한 번 다시 보낸 요청에 다는 표시. 두 번째 재발급을 막는다.
const RETRIED = '__authRetried'

function isAuthApi(url) {
  return AUTH_API_PATHS.includes((url ?? '').split('?')[0])
}

// Access 헤더 붙이기 · 401이면 재발급 한 번 후 다시 보내기 (FR-USER-02.7).
// http.js·스토어·라우터가 서로 import하지 않도록 main.js가 실제 객체를 넘겨 한 번 부른다.
// 붙인 인터셉터를 떼는 함수를 돌려준다.
export function installAuthInterceptor({ http, auth, router }) {
  // 동시에 여러 요청이 401이어도 재발급은 하나만 부르고, 나머지는 그 결과를 기다린다.
  let refreshing = null

  // 재발급을 하고 결과를 'retry'(새 Access로 다시) · 'login'(로그인 화면으로 보냄) · 'guest'(공개 화면, 토큰 없이 다시)로 알린다.
  function refreshOnce() {
    if (!refreshing) {
      refreshing = refresh()
        .then(
          (result) => {
            auth.setLogin(result)
            return 'retry'
          },
          () => failRefresh(),
        )
        .finally(() => {
          refreshing = null
        })
    }
    return refreshing
  }

  async function failRefresh() {
    auth.clear()
    const route = router.currentRoute.value
    if (!route.meta.requiresAuth) return 'guest'
    auth.sessionExpired = true
    await router.replace({ path: '/login', query: { redirect: route.fullPath } }).catch(() => {})
    return 'login'
  }

  function resend(config) {
    return http.request({ ...config, [RETRIED]: true })
  }

  const requestId = http.interceptors.request.use((config) => {
    if (auth.accessToken) {
      config.headers.set('Authorization', `Bearer ${auth.accessToken}`)
    } else {
      config.headers.delete('Authorization')
    }
    return config
  })

  const responseId = http.interceptors.response.use(undefined, async (error) => {
    const config = error instanceof ApiError ? error.cause?.config : null
    if (error.status !== 401 || !config || config[RETRIED] || isAuthApi(config.url)) {
      throw error
    }
    const outcome = await refreshOnce()
    if (outcome === 'login') throw error
    // 'retry'면 요청 인터셉터가 새 Access를, 'guest'면 비운 스토어 덕에 헤더 없이 다시 보낸다
    return resend(config)
  })

  return () => {
    http.interceptors.request.eject(requestId)
    http.interceptors.response.eject(responseId)
  }
}
