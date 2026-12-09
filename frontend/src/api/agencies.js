import http from './http'

// 기관 API (FR-REVIEW-01)
// 기관 상세를 받는다. 로그인하지 않아도 되고, 로그인했으면 공고 카드의 watched가 맞게 온다.
// 코드는 서버가 받은 글자 그대로 비교하므로 정리하지 않고 인코딩만 한다.
// 돌려주는 값: 07 「기관 상세」 agencyCode·agencyName·reviewSummary·openBids·recentBids·collectedAt(공고 수집 마지막 성공 시각, 없으면 null, FR-REVIEW-01.9), 오류는 ApiError (404 AGENCY_NOT_FOUND).
export function getAgency(agencyCode) {
  return http.get(`/agencies/${encodeURIComponent(agencyCode)}`)
}
