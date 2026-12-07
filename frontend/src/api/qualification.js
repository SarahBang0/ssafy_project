// TODO(API): 아직 서버에 없다 (#830). 생기면 아래 목을 http 호출로 바꾸고 화면의 mock 표시를 지운다.
//   GET  /api/bids/{bidNo}/qualification          서버 판정 (지역·면허)
//   POST /api/bids/{bidNo}/qualification/explain  AI 근거 (202 → /api/ai/questions 폴링)
import { MOCK_QUALIFICATION, MOCK_QUALIFICATION_EXPLAIN } from './mocks/qualification'

export async function getQualification(bidNo) {
  return { ...structuredClone(MOCK_QUALIFICATION), bidNoticeNo: bidNo }
}

export async function getQualificationExplain() {
  return structuredClone(MOCK_QUALIFICATION_EXPLAIN)
}
