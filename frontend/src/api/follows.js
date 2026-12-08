import http from './http'

// 회사 팔로우 API (FR-FOLLOW-01). 두 요청 모두 몇 번을 보내도 200이다.
// 오류는 ApiError (400 CANNOT_FOLLOW_OWN_COMPANY, 404 COMPANY_NOT_FOUND, 401)

// data: { following: true, alreadyFollowing, followerCount }
export function followCompany(companyId) {
  return http.post(`/companies/${companyId}/follow`)
}

// data: { following: false, followerCount }
export function unfollowCompany(companyId) {
  return http.delete(`/companies/${companyId}/follow`)
}
