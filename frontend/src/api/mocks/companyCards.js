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
