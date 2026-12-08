import http from './http'

// 회사 화면 API (FR-FOLLOW-01.5, 서버 FR-FOLLOW-01.9~01.12 · 이슈 #948~#951). 로그인 없이 부른다.
// 관심 기업 API (FR-FOLLOW-01.6, 서버 01.13~01.15 · 이슈 #952~#954). 로그인이 필요하다.
// 내 회사의 조건·프로필 API는 api/companies.js다.
// 목록은 07 공통 모양 { items, page, size, totalCount }, page는 1부터, size 기본 20 (07 「공통」).
// 회사 카드 GET /companies/{companyId} (#948).
// { companyId, companyName, industry, regionName, scale, directProduction, licenses[], joinedAt, followerCount, followingCount, following }
// 404 COMPANY_NOT_FOUND (없는 회사 · ACTIVE 회원이 없는 회사) · 400 · 401은 ApiError로 던진다.
export function getCompanyCard(companyId) {
  return http.get(`/companies/${companyId}`)
}

// 회사 작성 글 GET /companies/{companyId}/posts (#949). 줄 { postId, category, title, createdAt, commentCount }, 최신순.
export function getCompanyPosts(companyId, { page = 1, size = 20 } = {}) {
  return http.get(`/companies/${companyId}/posts`, { params: { page, size } })
}

// 회사 작성 리뷰 GET /companies/{companyId}/reviews (#950).
// 줄 { reviewId, agencyCode, agencyName, ratingChange, ratingPayment, ratingCommunication, summaryLine, createdAt }, 최신순.
export function getCompanyReviews(companyId, { page = 1, size = 20 } = {}) {
  return http.get(`/companies/${companyId}/reviews`, { params: { page, size } })
}

// 회사 팔로워 GET /companies/{companyId}/followers (#951). 줄 { companyId, companyName, industry, regionName, following, followedAt, latestPostTitle }.
// sort는 보내지 않는다 (서버 기본 recent = 팔로우한 시각 최근순, 07 「회사 팔로워 목록」).
export function getFollowers(companyId, { page = 1, size = 20 } = {}) {
  return http.get(`/companies/${companyId}/followers`, { params: { page, size } })
}

// 관심 기업 목록의 정렬. 최근순은 sort를 보내지 않는다 (서버 기본). 값 이름은 서버 정한 것 8번이 레포에 없어
// 이슈 #949(oldest)·#951(name)에 나온 이름을 쓴다 (지은에게 확인할 것, FOLLOW.md 01.6).
export const FOLLOW_SORTS = { recent: null, oldest: 'oldest', name: 'name' }

function listParams({ page = 1, size = 20, sort = 'recent' } = {}) {
  const value = FOLLOW_SORTS[sort] ?? null
  return value === null ? { page, size } : { page, size, sort: value }
}

// 내 팔로잉 GET /me/following (#952). 줄 { companyId, companyName, industry, regionName, following: true, followedAt, latestPostTitle }.
// ACTIVE 회원이 없는 회사는 companyName 「탈퇴한 회사」, industry · regionName null로 남는다.
export function getMyFollowing(options) {
  return http.get('/me/following', { params: listParams(options) })
}

// 내 회사 팔로워 GET /me/followers (#953). 줄 모양은 회사 팔로워(#951)와 같다.
export function getMyFollowers(options) {
  return http.get('/me/followers', { params: listParams(options) })
}
