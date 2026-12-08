import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { AxiosError } from 'axios'

import http from '../http'
import {
  getQualification,
  getQualificationQuestion,
  requestQualificationExplain,
} from '../qualification'

// FR-BID-06.10 자격 검사 API 모듈 (BID.md 06.10 수용 기준 1·2). adapter를 가짜로 바꿔 요청을 붙잡는다.
const originalAdapter = http.defaults.adapter
let captured

function fakeResponse(status, body) {
  http.defaults.adapter = (config) => {
    captured = config
    const response = { data: body, status, statusText: '', headers: {}, config, request: {} }
    if (config.validateStatus(status)) return Promise.resolve(response)
    return Promise.reject(new AxiosError('fail', 'ERR_BAD_RESPONSE', config, {}, response))
  }
}

describe('FR-BID-06.10 api/qualification', () => {
  beforeEach(() => {
    captured = null
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('판정은 GET /api/bids/{bidNo}/qualification이고 data만 돌려준다', async () => {
    fakeResponse(200, { success: true, data: { status: 'MET' }, error: null })

    await expect(getQualification('R26BK0/1')).resolves.toEqual({ status: 'MET' })
    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/bids/R26BK0%2F1/qualification')
  })

  it('설명 접수는 본문 없이 POST …/qualification/explain이고 202 data를 돌려준다', async () => {
    fakeResponse(202, { success: true, data: { questionId: 12, status: 'PENDING' }, error: null })

    await expect(requestQualificationExplain('R1')).resolves.toEqual({
      questionId: 12,
      status: 'PENDING',
    })
    expect(captured.method).toBe('post')
    expect(captured.url).toBe('/bids/R1/qualification/explain')
    expect(captured.data).toBeUndefined()
  })

  it('다른 질문이 진행 중이면(429) AI_QUESTION_IN_PROGRESS 오류를 던진다', async () => {
    fakeResponse(429, {
      success: false,
      data: null,
      error: { code: 'AI_QUESTION_IN_PROGRESS', message: '진행 중', details: { questionId: 5 } },
    })

    await expect(requestQualificationExplain('R1')).rejects.toMatchObject({
      code: 'AI_QUESTION_IN_PROGRESS',
      status: 429,
    })
  })

  it('설명 조회는 내 질문 조회 GET /api/ai/questions/{id}다', async () => {
    fakeResponse(200, { success: true, data: { questionId: 12, status: 'DONE' }, error: null })

    await expect(getQualificationQuestion(12)).resolves.toEqual({ questionId: 12, status: 'DONE' })
    expect(captured.url).toBe('/ai/questions/12')
  })
})
