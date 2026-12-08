import http from './http'

// 사전규격 API (FR-PRESPEC-01). 번호는 서버가 정리하므로 받은 글자를 인코딩만 해 보낸다.

// 상세. 로그인 선택 (로그인했으면 watched·memo가 맞게 온다). 오류는 ApiError (404 PRE_SPEC_NOT_FOUND)
export function getPreSpec(preSpecNo) {
  return http.get(`/pre-specs/${encodeURIComponent(preSpecNo)}`)
}

// FR-PRESPEC-02 저장된 「준비할 것」. data: { preSpecNo, checklist: null | { sections, citations, notice, madeAt } }
export function getPreSpecChecklist(preSpecNo) {
  return http.get(`/pre-specs/${encodeURIComponent(preSpecNo)}/checklist`)
}

// 만들기 (로그인 필요). 저장본이 있으면 조회와 같은 data, 새로 접수하면 { questionId, status }
export function makePreSpecChecklist(preSpecNo) {
  return http.post(`/pre-specs/${encodeURIComponent(preSpecNo)}/checklist`)
}
