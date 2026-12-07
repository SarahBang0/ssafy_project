import http from './http'

// AI API (FR-AI-01). 질문은 접수(202) 뒤 상태를 2초마다 조회한다 (utils/aiPolling.js).

// data: { questionId, status }. 429 AI_QUESTION_IN_PROGRESS면 details.questionId에 진행 중인 질문이 있다.
export function askQuestion({ targetType, targetNo, question }) {
  return http.post('/ai/questions', { targetType, targetNo, question })
}

// data: { status, answer, citations, notice, docNotice, canceled, errorCode, errorMessage, … }
export function getQuestion(questionId) {
  return http.get(`/ai/questions/${questionId}`)
}
