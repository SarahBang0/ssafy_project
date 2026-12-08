// 자격 검사 목 데이터 (api/qualification.js). 실제 판정이 아니다.
// 판정은 BID.md FR-BID-06.4·서버 #938 응답 모양(이유의 required·missing은 면허 코드 글자 목록), AI 설명은 06.6~06.8(내 질문 조회에 task·items·citations·notice·docNotice) 모양이다.
const reason = (code, values = {}) => ({
  code,
  groupNo: null,
  required: null,
  missing: null,
  limits: null,
  companyRegion: null,
  ...values,
})

export const MOCK_QUALIFICATION = {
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

// POST /api/bids/{bidNo}/qualification/explain → 202
export const MOCK_EXPLAIN_ACCEPTED = { questionId: 9001, status: 'PENDING' }

// GET /api/ai/questions/{questionId} (task=QUALIFICATION, DONE)
export const MOCK_EXPLAIN_DONE = {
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
