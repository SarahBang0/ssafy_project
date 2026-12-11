import { afterEach, beforeEach, describe, expect, it } from 'vitest'

import http from '../http'
import { confirmParticipation, getParticipationCandidates } from '../agencies'

const originalAdapter = http.defaults.adapter

// FR-REVIEW-04.8 참가 확인 API 모듈 (D-106)
describe('api/agencies 참가 확인 (FR-REVIEW-04.8)', () => {
  let captured

  function respondWith(data) {
    http.defaults.adapter = (config) => {
      captured = config
      return Promise.resolve({
        data: { success: true, data, error: null },
        status: 200,
        statusText: '',
        headers: {},
        config,
        request: {},
      })
    }
  }

  beforeEach(() => {
    captured = undefined
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('getParticipationCandidates는 GET /agencies/{code}/participation-candidates를 보내고 data를 돌려준다', async () => {
    const body = {
      items: [
        {
          bidNo: 'B1',
          bidTitle: '청사 보수',
          openAt: '2026-12-01T10:00:00+09:00',
          verified: false,
        },
      ],
    }
    respondWith(body)

    const result = await getParticipationCandidates('A 1')

    expect(captured.method).toBe('get')
    expect(captured.url).toBe('/agencies/A%201/participation-candidates')
    expect(result).toEqual(body)
  })

  it('confirmParticipation은 POST /agencies/{code}/participations에 { bidNo }를 보내고 data를 돌려준다', async () => {
    respondWith({ verified: true })

    const result = await confirmParticipation('7010000', 'B1')

    expect(captured.method).toBe('post')
    expect(captured.url).toBe('/agencies/7010000/participations')
    expect(JSON.parse(captured.data)).toEqual({ bidNo: 'B1' })
    expect(result).toEqual({ verified: true })
  })
})
