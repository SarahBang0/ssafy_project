// 공통 응답 { success: false, error: { code, message } } 또는 네트워크 실패를 화면 쪽에 알리는 오류.
// cause에 원래 axios 오류(2xx인데 success: false면 응답)를 넣어 둔다. 둘 다 config가 있어
// 401 재발급 인터셉터가 cause.config로 요청을 다시 보낸다.
export default class ApiError extends Error {
  // details: 오류에 덧붙는 값 (예: REVIEW_ALREADY_EXISTS의 reviewId, D-88). 없으면 null
  constructor({ code, message, status, details, cause }) {
    super(message, { cause })
    this.name = 'ApiError'
    this.code = code
    this.status = status
    this.details = details ?? null
  }
}
