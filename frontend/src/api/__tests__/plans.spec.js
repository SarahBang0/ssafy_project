import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { AxiosError } from 'axios'

import ApiError from '../ApiError'
import http from '../http'
import { getBoard, giveUp, moveStage, undoGiveUp } from '../plans'

// FR-PLAN-01.6 보드 API 모듈 (docs/requirements/PLAN.md 수용 기준 1~4)
const originalAdapter = http.defaults.adapter

// 실제 네트워크 없이 adapter를 가짜로 바꿔 요청 config를 붙잡고 응답을 돌려준다 (watches.spec.js 방식).
let captured
let callCount

function fakeResponse(status, data) {
  http.defaults.adapter = (config) => {
    captured = config
    callCount += 1
    const response = { data, status, statusText: '', headers: {}, config, request: {} }
    if (config.validateStatus(status)) return Promise.resolve(response)
    return Promise.reject(
      new AxiosError(
        `Request failed with status code ${status}`,
        'ERR_BAD_RESPONSE',
        config,
        {},
        response,
      ),
    )
  }
}

function fakeSuccess(data = null) {
  fakeResponse(200, { success: true, data, error: null })
}

function fakeFailure(status, code) {
  fakeResponse(status, { success: false, data: null, error: { code, message: '서버 메시지' } })
}

function fakeNoResponse() {
  http.defaults.adapter = (config) => {
    captured = config
    callCount += 1
    return Promise.reject(new AxiosError('Network Error', 'ERR_NETWORK', config))
  }
}

async function catchError(call) {
  try {
    await call()
  } catch (e) {
    return e
  }
  throw new Error('오류가 던져지지 않았다')
}

// 07 보드 응답 모양 (API 연결 전 목). 공고 찜 카드와 사전규격 찜 카드 하나씩.
const BOARD = {
  items: [
    {
      watchId: 12,
      stage: 'NOTICE',
      targetType: 'BID',
      bidNoticeNo: 'R26BK01736987',
      preSpecNo: null,
      title: '2026년 통합 관제 시스템 구축',
      demandAgencyName: '한국정보화진흥원',
      closeAt: '2026-12-10T10:00:00+09:00',
      closed: false,
      canceled: false,
      checklistDone: 1,
      checklistTotal: 4,
    },
    {
      watchId: 13,
      stage: 'PRE_SPEC',
      targetType: 'PRE_SPEC',
      bidNoticeNo: null,
      preSpecNo: 'R26BD00271700',
      title: '차세대 민원 시스템 사전규격',
      demandAgencyName: null,
      closeAt: null,
      closed: false,
      canceled: false,
      checklistDone: 0,
      checklistTotal: 4,
    },
  ],
  collectedAt: '2026-12-02T09:30:00+09:00',
}

const CALLS = [
  ['getBoard', () => getBoard()],
  ['moveStage', () => moveStage(12, 'PREP')],
  ['giveUp', () => giveUp(12)],
  ['undoGiveUp', () => undoGiveUp(12)],
]

describe('api/plans (FR-PLAN-01.6)', () => {
  beforeEach(() => {
    captured = undefined
    callCount = 0
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('[1] getBoard()는 GET /plans(baseURL /api, 쿼리·본문 없음)를 보내고 07 모양 data를 그대로 돌려준다', async () => {
    fakeSuccess(BOARD)

    const result = await getBoard()

    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe('/plans')
    expect(captured.params).toBeUndefined()
    expect(captured.data).toBeUndefined()
    expect(result).toEqual(BOARD)
  })

  it('[2] 빈 보드 { items: [], collectedAt: null }도 그대로 돌려준다', async () => {
    const empty = { items: [], collectedAt: null }
    fakeSuccess(empty)

    const result = await getBoard()

    expect(result).toEqual(empty)
  })

  it("[3] moveStage(12, 'PREP')는 PATCH /plans/12/stage에 본문 { stage }만 보내고 data를 돌려준다", async () => {
    fakeSuccess({ watchId: 12, stage: 'PREP' })

    const result = await moveStage(12, 'PREP')

    expect(captured).toBeDefined()
    expect(captured.method).toBe('patch')
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe('/plans/12/stage')
    expect(JSON.parse(captured.data)).toEqual({ stage: 'PREP' })
    expect(result).toEqual({ watchId: 12, stage: 'PREP' })
  })

  it("[4] moveStage(12, 'prep')는 stage를 고치지 않고 'prep' 그대로 보낸다", async () => {
    fakeSuccess({ watchId: 12, stage: 'PREP' })

    await moveStage(12, 'prep')

    expect(captured).toBeDefined()
    expect(JSON.parse(captured.data)).toEqual({ stage: 'prep' })
  })

  it('[5] giveUp(12)는 POST /plans/12/give-up을 본문 없이 보내고 data를 돌려준다', async () => {
    const data = { watchId: 12, gaveUpAt: '2026-12-02T10:15:00+09:00' }
    fakeSuccess(data)

    const result = await giveUp(12)

    expect(captured).toBeDefined()
    expect(captured.method).toBe('post')
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe('/plans/12/give-up')
    expect(captured.data).toBeUndefined()
    expect(result).toEqual(data)
  })

  it('[6] undoGiveUp(12)는 DELETE /plans/12/give-up을 본문 없이 보내고 data를 돌려준다', async () => {
    const data = { watchId: 12, stage: 'PREP', gaveUpAt: null }
    fakeSuccess(data)

    const result = await undoGiveUp(12)

    expect(captured).toBeDefined()
    expect(captured.method).toBe('delete')
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe('/plans/12/give-up')
    expect(captured.data).toBeUndefined()
    expect(result).toEqual(data)
  })

  describe.each([
    [404, 'WATCH_NOT_FOUND'],
    [409, 'WATCH_GAVE_UP'],
    [400, 'INVALID_INPUT'],
  ])('[7] 서버가 %i %s를 주면', (status, code) => {
    it.each(CALLS)('%s는 같은 code·status의 ApiError로 reject한다', async (_name, call) => {
      fakeFailure(status, code)

      const error = await catchError(call)

      expect(error).toBeInstanceOf(ApiError)
      expect(error.code).toBe(code)
      expect(error.status).toBe(status)
    })
  })

  it.each(CALLS)(
    '[8] %s는 응답이 없으면(네트워크 실패) NETWORK_ERROR ApiError로 reject한다',
    async (_name, call) => {
      fakeNoResponse()

      const error = await catchError(call)

      expect(error).toBeInstanceOf(ApiError)
      expect(error.code).toBe('NETWORK_ERROR')
    },
  )

  it.each(CALLS)(
    '[8] %s는 500인데 error 본문이 없으면 UNKNOWN_ERROR ApiError로 reject한다',
    async (_name, call) => {
      fakeResponse(500, null)

      const error = await catchError(call)

      expect(error).toBeInstanceOf(ApiError)
      expect(error.code).toBe('UNKNOWN_ERROR')
      expect(error.status).toBe(500)
    },
  )

  it.each(CALLS)('[9] %s는 성공해도 실패해도 요청을 한 번만 보낸다', async (_name, call) => {
    fakeSuccess({})
    await call()
    expect(callCount).toBe(1)

    callCount = 0
    fakeFailure(500, 'INTERNAL_ERROR')
    await catchError(call)
    expect(callCount).toBe(1)
  })
})
