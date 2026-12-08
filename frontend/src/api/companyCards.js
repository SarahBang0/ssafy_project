import http from './http'

// 회사 화면 API (FR-FOLLOW-01.5, 서버 FR-FOLLOW-01.9~01.12 · 이슈 #948~#951). 로그인 없이 부른다.
// 내 회사의 조건·프로필 API는 api/companies.js다.
// 목록은 07 공통 모양 { items, page, size, totalCount }, page는 1부터, size 기본 20 (07 「공통」).
import { MOCK_COMPANIES } from './mocks/companyCards'

const copy = (value) => structuredClone(value)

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

// TODO(API, FR-FOLLOW-01.6): 관심 기업 GET /api/me/following · /api/me/followers는 01.6에서 바꾼다. 그때까지 목 데이터다.
export async function getMyFollowing() {
  return { items: copy(MOCK_COMPANIES.filter((company) => company.following)) }
}

export async function getMyFollowers() {
  return { items: copy(MOCK_COMPANIES) }
}
