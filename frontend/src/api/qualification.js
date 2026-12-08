// FR-BID-06.10 우리 회사 자격 검사.
// TODO(API): 서버가 아직 없다 (#830 판정, #833 설명 접수, #834 설명 조회). 생기면 이 파일만 아래처럼 바꾼다.
//   getQualification            → http.get(`/bids/${encodeURIComponent(bidNo)}/qualification`)
//   requestQualificationExplain → http.post(`/bids/${encodeURIComponent(bidNo)}/qualification/explain`)
//   getQualificationQuestion    → getQuestion (api/ai.js, 내 질문 조회 FR-AI-01.9)
// 화면은 이 세 함수와 utils/aiPolling.js의 2초 조회만 쓴다.
import { MOCK_EXPLAIN_ACCEPTED, MOCK_EXPLAIN_DONE, MOCK_QUALIFICATION } from './mocks/qualification'

// data: { bidNoticeNo, bidNoticeOrd, canceled, status, region{status, limits[], reasons[]},
//         license{status, groups[{groupNo, licenses[{code, name}]}], reasons[]}, collectedAt }
export async function getQualification(bidNo) {
  return { ...structuredClone(MOCK_QUALIFICATION), bidNoticeNo: bidNo }
}

// 202 data: { questionId, status: 'PENDING' }. 429 AI_QUESTION_IN_PROGRESS면 다른 질문이 진행 중이다.
export async function requestQualificationExplain() {
  return structuredClone(MOCK_EXPLAIN_ACCEPTED)
}

// data: { questionId, task, status, items[], citations[], notice, docNotice, canceled, errorCode, errorMessage }
export async function getQualificationQuestion(questionId) {
  return { ...structuredClone(MOCK_EXPLAIN_DONE), questionId }
}
