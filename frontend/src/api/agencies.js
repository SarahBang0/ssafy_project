import http from './http'

// 기관 API (FR-REVIEW-01)
// 기관 상세를 받는다. 로그인하지 않아도 되고, 로그인했으면 공고 카드의 watched가 맞게 온다.
// 코드는 서버가 받은 글자 그대로 비교하므로 정리하지 않고 인코딩만 한다.
// 돌려주는 값: 07 「기관 상세」 agencyCode·agencyName·reviewSummary·openBids·recentBids·collectedAt(공고 수집 마지막 성공 시각, 없으면 null, FR-REVIEW-01.9), 오류는 ApiError (404 AGENCY_NOT_FOUND).
export function getAgency(agencyCode) {
  return http.get(`/agencies/${encodeURIComponent(agencyCode)}`)
}

// 기관 팔로우 (FR-FOLLOW-03.9). 로그인이 필요하다. 코드는 getAgency와 같이 인코딩만 한다.
// 돌려주는 값: 07 「기관 팔로우」 { following: true, alreadyFollowing }, 오류는 ApiError (401 UNAUTHORIZED, 404 AGENCY_NOT_FOUND).
export function followAgency(agencyCode) {
  return http.post(`/agencies/${encodeURIComponent(agencyCode)}/follow`)
}

// 기관 팔로우 취소 (FR-FOLLOW-03.9). 팔로우 안 한 기관도 200이다.
// 돌려주는 값: 07 「기관 팔로우 취소」 { following: false }, 오류는 ApiError (401 UNAUTHORIZED).
export function unfollowAgency(agencyCode) {
  return http.delete(`/agencies/${encodeURIComponent(agencyCode)}/follow`)
}

// 내가 팔로우한 기관 목록 (FR-FOLLOW-03.10). 로그인이 필요하고 팔로우한 최신순이라 정렬은 보내지 않는다.
// 돌려주는 값: 07 「내가 팔로우한 기관 목록」 { items: [{ agencyCode, agencyName, followedAt }], page, size, totalCount }, 오류는 ApiError (401 UNAUTHORIZED, 400 INVALID_INPUT).
export function getFollowingAgencies({ page, size }) {
  return http.get('/me/following-agencies', { params: { page, size } })
}

// 참가 확인 고를 공고 목록 (FR-REVIEW-04.8). 로그인이 필요하다. 이 기관의 개찰 끝난 공고, 최근 개찰순 최대 20개.
// 코드는 getAgency와 같이 인코딩만 한다.
// 돌려주는 값: { items: [{ bidNo, bidTitle, openAt, verified }] } (verified: 우리 회사가 이미 확인한 공고), 오류는 ApiError (401 UNAUTHORIZED, 404 AGENCY_NOT_FOUND).
export function getParticipationCandidates(agencyCode) {
  return http.get(`/agencies/${encodeURIComponent(agencyCode)}/participation-candidates`)
}

// 참가 확인 (FR-REVIEW-04.8, D-106). 고른 공고의 개찰결과에 우리 회사 사업자번호가 있는지 서버가 본다.
// 돌려주는 값: { verified: true }(찾음 또는 이미 확인) · { verified: false }(투찰 목록에 없음, 저장 안 함),
// 오류는 ApiError (401 UNAUTHORIZED, 409 BUSINESS_NO_REQUIRED, 400 INVALID_INPUT, 503 G2B_UNAVAILABLE).
export function confirmParticipation(agencyCode, bidNo) {
  return http.post(`/agencies/${encodeURIComponent(agencyCode)}/participations`, { bidNo })
}
