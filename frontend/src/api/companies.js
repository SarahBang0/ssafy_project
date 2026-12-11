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
// 내 회사 프로필 조회. GET /companies/me. 결과는 9키 객체
// { id, name, businessNo, region, industry, scale, directProduction, directProductionItems, licenses }를 그대로 돌려준다
// (세 키는 FR-BID-06.5, 없으면 null).
// 401 UNAUTHORIZED · 500 · 네트워크 오류는 ApiError로 던진다. timeout은 정하지 않는다.
export function getProfile() {
  return http.get('/companies/me')
}

// 내 회사 프로필 저장. PUT /companies/me. 본문은 8키
// { name, businessNo, region, industry, licenses, scale, directProduction, directProductionItems }만 보낸다(값을 가공하지 않는다).
// licenses는 [{ code }]다(FR-USER-03.14). 서버는 전체 교체라서 안 보내면 저장된 면허·규모·직접생산·품목이 지워진다.
// 그래서 세 키(FR-BID-06.5)는 넘기지 않았으면 null로라도 늘 보낸다. 결과는 저장 뒤 값(9키 객체).
// 400 INVALID_INPUT · 401 UNAUTHORIZED · 403 FORBIDDEN · 409 BUSINESS_NO_DUPLICATED · 500 · 네트워크 오류는 ApiError로 던진다.
// timeout은 정하지 않는다: 서버는 저장했는데 화면만 실패로 보이는 일을 막기 위해서다.
export function saveProfile({
  name,
  businessNo,
  region,
  industry,
  licenses,
  scale = null,
  directProduction = null,
  directProductionItems = null,
}) {
  return http.put('/companies/me', {
    name,
    // FR-REVIEW-04.7 (D-106) 개인 회원도 businessNo를 보낸다. 넘기지 않은(undefined) 호출은 키를 빼 서버가 null로 저장한다
    ...(businessNo === undefined ? {} : { businessNo }),
    region,
    industry,
    licenses,
    scale,
    directProduction,
    directProductionItems,
  })
}

// 초대 코드 (FR-USER-07.10, 서버 07.2). 기업 대표(OWNER + COMPANY)만 쓸 수 있다.
// 조회 GET /companies/me/invite-code: 없으면 서버가 처음 부를 때 만든다. 결과는 { inviteCode }.
// 재발급 POST /companies/me/invite-code: 새 코드로 바꾸고 { inviteCode }를 준다. 옛 코드는 바로 못 쓴다.
// 401 UNAUTHORIZED · 403 FORBIDDEN(구성원 · 개인 회원) · 500 · 네트워크 오류는 ApiError로 던진다.
export function getInviteCode() {
  return http.get('/companies/me/invite-code')
}

export function reissueInviteCode() {
  return http.post('/companies/me/invite-code')
}

// 회사 구성원 목록 (FR-USER-07.22, 서버 07.19). GET /companies/me/members. 결과는 배열이고 한 줄은
// { id, name, role('OWNER'|'MEMBER'), joinedAt(ISO 8601 +09:00) }다. 순서는 서버가 정한다(대표 먼저 → 가입 시각 → id)
// 이메일은 없다. 401 UNAUTHORIZED · 403 FORBIDDEN(개인 회원) · 500 · 네트워크 오류는 ApiError로 던진다.
export function getCompanyMembers() {
  return http.get('/companies/me/members')
}
