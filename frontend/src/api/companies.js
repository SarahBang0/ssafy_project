import http from './http'

// 회사 조건 API (FR-USER-04.6)
// 내 회사 조건 조회. GET /companies/me/conditions. 결과는 6키 객체
// { includeKeywords, excludeKeywords, budgetMin, budgetMax, categories, negotiationOnly }.
// 401 UNAUTHORIZED · 500 · 네트워크 오류는 ApiError로 던진다. timeout은 정하지 않는다.
export function getConditions() {
  return http.get('/companies/me/conditions')
}

// 내 회사 조건 저장. PUT /companies/me/conditions. 본문은 6키
// { includeKeywords, excludeKeywords, budgetMin, budgetMax, categories, negotiationOnly }만 보낸다(값을 가공하지 않는다).
// 결과는 저장 뒤 값(6키 객체).
// 400 INVALID_INPUT · 401 UNAUTHORIZED · 403 FORBIDDEN · 500 · 네트워크 오류는 ApiError로 던진다.
// timeout은 정하지 않는다: 서버는 저장했는데 화면만 실패로 보이는 일을 막기 위해서다.
export function saveConditions({
  includeKeywords,
  excludeKeywords,
  budgetMin,
  budgetMax,
  categories,
  negotiationOnly,
}) {
  return http.put('/companies/me/conditions', {
    includeKeywords,
    excludeKeywords,
    budgetMin,
    budgetMax,
    categories,
    negotiationOnly,
  })
}

// 회사 프로필 API (FR-USER-03.9)
// 내 회사 프로필 조회. GET /companies/me. 결과는 6키 객체
// { id, name, businessNo, region, industry, licenses }를 그대로 돌려준다.
// 401 UNAUTHORIZED · 500 · 네트워크 오류는 ApiError로 던진다. timeout은 정하지 않는다.
export function getProfile() {
  return http.get('/companies/me')
}

// 내 회사 프로필 저장. PUT /companies/me. 본문은 4키 { name, businessNo, region, industry }만 보낸다(값을 가공하지 않는다).
// licenses는 FR-USER-03.14 전까지 보내지 않는다: 서버가 백엔드 03.8 전까지 무시하기 때문이다.
// 결과는 저장 뒤 값(6키 객체).
// 400 INVALID_INPUT · 401 UNAUTHORIZED · 403 FORBIDDEN · 500 · 네트워크 오류는 ApiError로 던진다.
// timeout은 정하지 않는다: 서버는 저장했는데 화면만 실패로 보이는 일을 막기 위해서다.
export function saveProfile({ name, businessNo, region, industry }) {
  return http.put('/companies/me', { name, businessNo, region, industry })
}
