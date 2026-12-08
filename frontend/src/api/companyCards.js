// TODO(API): 아래는 서버에 아직 없는 API라 목 데이터를 돌려준다. 생기면 http 호출로 바꾸고 mock 표시를 지운다.
//   GET /api/companies/{companyId}            회사 카드 (회사명·업종·지역·규모·면허·직접생산·가입·팔로워 수·팔로잉 수·following)
//   GET /api/companies/{companyId}/followers  팔로워 목록
//   GET /api/companies/{companyId}/posts      그 회사의 글
//   GET /api/companies/{companyId}/reviews    그 회사의 리뷰
//   GET /api/me/following · /api/me/followers 우리 회사 › 관심 기업
// 내 회사의 조건·프로필 API는 api/companies.js다.
import {
  MOCK_COMPANIES,
  MOCK_COMPANY_CARD,
  MOCK_COMPANY_POSTS,
  MOCK_COMPANY_REVIEWS,
} from './mocks/companyCards'

const copy = (value) => structuredClone(value)

// companyName: 눌러 들어온 곳에서 알고 있던 회사명 (목 카드의 이름을 대신한다)
export async function getCompanyCard(companyId, { companyName } = {}) {
  return {
    ...copy(MOCK_COMPANY_CARD),
    companyId,
    companyName: companyName || MOCK_COMPANY_CARD.companyName,
  }
}

export async function getFollowers() {
  return { items: copy(MOCK_COMPANIES) }
}

export async function getMyFollowing() {
  return { items: copy(MOCK_COMPANIES.filter((company) => company.following)) }
}

export async function getMyFollowers() {
  return { items: copy(MOCK_COMPANIES) }
}

export async function getCompanyPosts() {
  return { items: copy(MOCK_COMPANY_POSTS) }
}

export async function getCompanyReviews() {
  return { items: copy(MOCK_COMPANY_REVIEWS) }
}
