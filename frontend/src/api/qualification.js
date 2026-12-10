import http from './http'
import { getQuestion } from './ai'

// FR-BID-06.10 우리 회사 자격 검사 (서버 06.4 판정, 06.7·06.8 AI 설명). 로그인 필요.
// 화면은 이 세 함수와 utils/aiPolling.js의 2초 조회만 쓴다.

// data: { bidNoticeNo, bidNoticeOrd, canceled, status, region{status, limits[], reasons[]},
//         license{status, groups[{groupNo, licenses[{code, name}]}], reasons[]}, collectedAt }
export function getQualification(bidNo) {
  return http.get(`/bids/${encodeURIComponent(bidNo)}/qualification`)
}

// 202 data: { questionId, status: 'PENDING' }. 누를 때마다 새로 접수한다.
// 429 AI_QUESTION_IN_PROGRESS면 다른 질문이 진행 중이다.
export function requestQualificationExplain(bidNo) {
  return http.post(`/bids/${encodeURIComponent(bidNo)}/qualification/explain`)
}

// 내 질문 조회 (FR-AI-01.9). data: { questionId, task, status, items[{name, requirement, companyValue,
// status, citations[n]}], citations[{n, title, location, url}], notice, docNotice, canceled, errorCode, … }
export const getQualificationQuestion = getQuestion
