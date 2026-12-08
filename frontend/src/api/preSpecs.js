import http from './http'

// 사전규격 API (FR-PRESPEC-01). 번호는 서버가 정리하므로 받은 글자를 인코딩만 해 보낸다.

// 상세. 로그인 선택 (로그인했으면 watched·memo가 맞게 온다). 오류는 ApiError (404 PRE_SPEC_NOT_FOUND)
export function getPreSpec(preSpecNo) {
  return http.get(`/pre-specs/${encodeURIComponent(preSpecNo)}`)
}
