// 회사 화면·팔로우 목록의 목 데이터 (api/companyCards.js가 쓴다). 실제 회사가 아니다.
// companyId는 실제 회사와 겹치지 않게 큰 수를 쓴다.
export const MOCK_COMPANIES = [
  {
    companyId: 900001,
    companyName: '다온시스템',
    industry: 'SW 유지보수',
    regionName: '경기 성남시',
    following: true,
    followedAt: '2026-12-05T10:00:00+09:00',
    latestPostTitle: '이번 주 SW 유지보수 공고 많네요',
  },
  {
    companyId: 900002,
    companyName: '(주)누리정보',
    industry: '정보시스템 개발',
    regionName: '서울 마포구',
    following: true,
    followedAt: '2026-12-02T10:00:00+09:00',
    latestPostTitle: '첫 낙찰 후기 공유합니다',
  },
  {
    companyId: 900003,
    companyName: '세움테크',
    industry: '네트워크',
    regionName: '부산 해운대구',
    following: false,
    followedAt: '2026-11-28T10:00:00+09:00',
    latestPostTitle: '협상에 의한 계약 제안서 분량 질문',
  },
]

export const MOCK_COMPANY_CARD = {
  companyName: '예시 회사',
  sizeLabel: '중소기업',
  industry: '소프트웨어 개발',
  regionName: '서울 강남구',
  licenses: ['소프트웨어사업자', '정보통신공사업'],
  directProduction: '없음',
  joinedMonth: '2026.11',
  followerCount: 3,
  followingCount: 2,
  following: false,
}

export const MOCK_COMPANY_POSTS = [
  {
    postId: 900101,
    category: 'QUESTION',
    title: '적격심사 서류 중 실적증명은 어디서 떼나요?',
    createdAt: '2026-12-07T15:00:00+09:00',
    commentCount: 4,
  },
  {
    postId: 900102,
    category: 'FREE',
    title: '첫 입찰 준비하면서 정리한 체크리스트',
    createdAt: '2026-12-01T09:00:00+09:00',
    commentCount: 2,
  },
]

export const MOCK_COMPANY_REVIEWS = [
  {
    reviewId: 900201,
    agencyCode: '7010000',
    agencyName: '서울특별시교육청',
    ratingChange: 4,
    ratingPayment: 5,
    ratingCommunication: 4,
    summaryLine: '과업 범위가 처음과 거의 같았고, 대금도 제때 들어왔습니다',
    createdAt: '2026-12-03T10:00:00+09:00',
  },
]
