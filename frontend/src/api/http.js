import axios from 'axios'

import ApiError from './ApiError'

// API 호출은 api/ 모듈에서만 이 인스턴스로 한다 (frontend/CLAUDE.md).
// Access 헤더·401 재발급 인터셉터는 api/authInterceptor.js에 있고 main.js가 붙인다 (FR-USER-02.7).
const http = axios.create({
  baseURL: '/api',
  withCredentials: true,
})

// 응답 { success, data, error } 처리는 여기 한 곳에서 한다.
// 성공이면 호출 결과가 data 자체, 실패면 ApiError를 던진다. 화면 안내(토스트 등)는 호출한 쪽이 정한다.
http.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body?.success === true) {
      // FR-AI-02.9: 200과 202를 가려야 하는 요청만 config.withStatus로 상태 코드를 함께 받는다 (다른 요청은 data 그대로)
      if (response.config?.withStatus) return { status: response.status, data: body.data }
      return body.data
    }
    // 2xx인데 success가 false이거나 공통 응답 모양이 아닌 경우
    throw toApiError(response, body)
  },
  (error) => {
    if (!error.response) {
      throw new ApiError({
        code: 'NETWORK_ERROR',
        message: '네트워크 연결을 확인해 주세요.',
        cause: error,
      })
    }
    throw toApiError(error.response, error.response.data, error)
  },
)

function toApiError(response, body, cause) {
  const serverError = body?.error
  return new ApiError({
    code: serverError?.code ?? 'UNKNOWN_ERROR',
    message: serverError?.message ?? '알 수 없는 오류가 발생했습니다',
    status: response.status,
    details: serverError?.details,
    cause: cause ?? response,
  })
}

export default http
