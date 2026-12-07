// 자격 검사 목 데이터 (api/qualification.js). 모양은 BID.md FR-BID-06.4와 AI 근거 응답을 따른다. 실제 판정이 아니다.
export const MOCK_QUALIFICATION = {
  bidNoticeOrd: '000',
  canceled: false,
  status: 'UNKNOWN',
  region: { status: 'MET', limits: ['서울특별시'], reasons: [] },
  license: {
    status: 'UNKNOWN',
    groups: [{ groupNo: 1, licenses: [{ code: '1468', name: '소프트웨어사업자' }] }],
    reasons: [{ code: 'COMPANY_LICENSE_EMPTY', groupNo: 1 }],
  },
  collectedAt: '2026-12-04T09:00:00+09:00',
}

export const MOCK_QUALIFICATION_EXPLAIN = {
  items: [
    {
      name: '기업 규모',
      requirement: '중소기업 제한',
      companyValue: '프로필에 없음',
      status: 'UNKNOWN',
      citations: [{ n: 1, title: '공고문', location: '5쪽' }],
    },
    {
      name: '직접생산확인',
      requirement: '필요',
      companyValue: '없음',
      status: 'NOT_MET',
      citations: [{ n: 2, title: '공고문', location: '6쪽' }],
    },
  ],
}
