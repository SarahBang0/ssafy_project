// AI 질문이 끝날 때까지 2초마다 상태를 조회한다 (07 「AI」).
import { getQuestion } from '@/api/ai'

export const AI_POLL_INTERVAL_MS = 2000
export const AI_POLL_MAX_TRIES = 90 // 3분

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

/**
 * @param {number} questionId
 * @param {{ isActive: () => boolean, fetchQuestion?: (id: number) => Promise<object> }} options
 *   isActive가 false면(화면을 떠남·중지) 그만둔다. fetchQuestion은 조회 함수(기본 getQuestion, 목을 쓰는 화면만 바꾼다).
 * @returns {Promise<object|null>} status가 DONE·FAILED인 응답, 그만뒀으면 null. 3분이 넘으면 'AI_TIMEOUT' 오류.
 */
export async function pollQuestion(questionId, { isActive, fetchQuestion = getQuestion }) {
  for (let tries = 0; tries < AI_POLL_MAX_TRIES; tries += 1) {
    await sleep(AI_POLL_INTERVAL_MS)
    if (!isActive()) return null
    const result = await fetchQuestion(questionId)
    if (!isActive()) return null
    if (result.status === 'DONE' || result.status === 'FAILED') return result
  }
  throw Object.assign(new Error('AI 응답이 늦습니다'), { code: 'AI_TIMEOUT' })
}
