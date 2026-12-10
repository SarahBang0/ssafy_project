// 자격 검사 테스트용 응답 (서버 06.4 BidQualificationController 예시 · 06.7·06.8 내 질문 조회 모양).
// 예전 api/mocks/qualification.js의 값을 테스트로 옮겼다 (06.10에서 가짜 데이터 파일을 걷어 냄).
const reason = (code, values = {}) => ({
  code,
  groupNo: null,
  required: null,
  missing: null,
  limits: null,
  companyRegion: null,
  ...values,
})

export const QUALIFICATION = {
  bidNoticeNo: 'R26BK01773383',
  bidNoticeOrd: '000',
  canceled: false,
  status: 'UNKNOWN',
  region: {
    status: 'UNKNOWN',
    limits: ['경상남도 밀양시'],
    reasons: [
      reason('REGION_DETAIL_UNKNOWN', { limits: ['경상남도 밀양시'], companyRegion: '경상남도' }),
    ],
  },
  license: {
    status: 'UNKNOWN',
    groups: [{ groupNo: 1, licenses: [{ code: '1468', name: '소프트웨어사업자' }] }],
    reasons: [reason('COMPANY_LICENSE_EMPTY')],
  },
  collectedAt: '2026-12-07T10:00:00+09:00',
}

export const EXPLAIN_ACCEPTED = { questionId: 9001, status: 'PENDING' }

export const EXPLAIN_DONE = {
  questionId: 9001,
  task: 'QUALIFICATION',
  status: 'DONE',
  items: [
    {
      name: '기업 규모',
      requirement: '중소기업자 간 경쟁',
      companyValue: '프로필에 없음',
      status: 'UNKNOWN',
      citations: [1],
    },
    {
      name: '직접생산확인증명서',
      requirement: '소프트웨어사업 직접생산확인증명서 보유',
      companyValue: '없음',
      status: 'NOT_MET',
      citations: [2],
    },
  ],
  citations: [
    { n: 1, title: '입찰공고문.hwp', location: '5쪽', url: null },
    { n: 2, title: '입찰공고문.hwp', location: '6쪽', url: null },
  ],
  notice: null,
  docNotice: null,
  canceled: false,
  errorCode: null,
  errorMessage: null,
}
