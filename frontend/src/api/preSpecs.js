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

// FR-BID-02.37 사전규격 검색 한 쪽 (GET /pre-specs, 정한 것 37번). 로그인 선택 (로그인하면 watched가 채워진다).
// 인자: 공고 검색과 같은 키에서 category·negotiation·agencyCode만 뺀 파라미터 (keyword·agency·minPrice·maxPrice·closeFrom·closeTo·includeClosed·sort·page·size).
// 받은 값을 고치거나 거르지 않는다. 값이 undefined인 파라미터는 axios가 쿼리에서 뺀다.
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「사전규격 검색」 items·page·size·totalCount·collectedAt), 오류는 ApiError.
export function getPreSpecs(params) {
  return http.get('/pre-specs', { params })
}
