import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { AxiosError } from 'axios'

import ApiError from '../ApiError'
import http from '../http'
import { addChecklistItem, deleteChecklistItem, getChecklist, updateChecklistItem } from '../plans'

// FR-PLAN-02.6 체크리스트 API 모듈 (docs/requirements/PLAN.md 수용 기준 1~3)
const originalAdapter = http.defaults.adapter

// 실제 네트워크 없이 adapter를 가짜로 바꿔 요청 config를 붙잡고 응답을 돌려준다 (plans.spec.js 방식).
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

// 추가(POST)는 201을 주므로 상태 코드를 고를 수 있게 한다.
function fakeSuccess(data = null, status = 200) {
  fakeResponse(status, { success: true, data, error: null })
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

// 07 체크리스트 응답 모양 (API 연결 전 목). sortOrder 순.
const CHECKLIST = {
  items: [
    { itemId: 31, title: '서류 확인', done: true, sortOrder: 1 },
    { itemId: 32, title: '제안서', done: false, sortOrder: 2 },
    { itemId: 33, title: '가격 결정', done: false, sortOrder: 3 },
    { itemId: 34, title: '투찰', done: false, sortOrder: 4 },
  ],
}

const CALLS = [
  ['getChecklist', () => getChecklist(12)],
  ['addChecklistItem', () => addChecklistItem(12, '현장 설명회 참석')],
  ['updateChecklistItem', () => updateChecklistItem(31, { done: true })],
  ['deleteChecklistItem', () => deleteChecklistItem(31)],
]

describe('api/plans 체크리스트 (FR-PLAN-02.6)', () => {
  beforeEach(() => {
    captured = undefined
    callCount = 0
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('[1] getChecklist(12)는 GET /plans/12/checklist(baseURL /api, 쿼리·본문 없음)를 보내고 07 모양 data를 순서까지 그대로 돌려준다', async () => {
    fakeSuccess(CHECKLIST)

    const result = await getChecklist(12)

    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe('/plans/12/checklist')
    expect(captured.params).toBeUndefined()
    expect(captured.data).toBeUndefined()
    expect(result).toEqual(CHECKLIST)
    expect(result.items.map((item) => item.itemId)).toEqual([31, 32, 33, 34])
  })

  it('[2] 빈 목록 { items: [] }도 그대로 돌려준다', async () => {
    fakeSuccess({ items: [] })

    const result = await getChecklist(12)

    expect(result).toEqual({ items: [] })
  })

  it("[3] addChecklistItem(12, '현장 설명회 참석')은 POST /plans/12/checklist에 본문 { title }만 보내고 201 응답의 항목을 돌려준다", async () => {
    const item = { itemId: 35, title: '현장 설명회 참석', done: false, sortOrder: 5 }
    fakeSuccess(item, 201)

    const result = await addChecklistItem(12, '현장 설명회 참석')

    expect(captured).toBeDefined()
    expect(captured.method).toBe('post')
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe('/plans/12/checklist')
    expect(JSON.parse(captured.data)).toEqual({ title: '현장 설명회 참석' })
    expect(result).toEqual(item)
  })

  it.each([
    ['앞뒤 공백', '  제안서 검토  '],
    ['빈 문자열', ''],
    ['100자 넘는 제목', 'ㄱ'.repeat(101)],
  ])('[4] addChecklistItem은 %s 제목을 고치지 않고 그대로 보낸다', async (_name, title) => {
    fakeSuccess({ itemId: 35, title, done: false, sortOrder: 5 }, 201)

    await addChecklistItem(12, title)

    expect(captured).toBeDefined()
    expect(JSON.parse(captured.data)).toEqual({ title })
    expect(JSON.parse(captured.data).title).toBe(title)
  })

  it.each([
    ['done만', { done: true }],
    ['title만', { title: '서류 재확인' }],
    ['title과 done 둘 다', { title: '서류 재확인', done: false }],
  ])(
    '[5] updateChecklistItem(31, patch)는 PATCH /checklist-items/31에 %s 든 patch를 그대로 보내고 data를 돌려준다',
    async (_name, patch) => {
      const item = { itemId: 31, title: '서류 확인', done: true, sortOrder: 1, ...patch }
      fakeSuccess(item)

      const result = await updateChecklistItem(31, patch)

      expect(captured).toBeDefined()
      expect(captured.method).toBe('patch')
      expect(captured.baseURL).toBe('/api')
      expect(captured.url).toBe('/checklist-items/31')
      const body = JSON.parse(captured.data)
      expect(body).toEqual(patch)
      expect(Object.keys(body)).toEqual(Object.keys(patch))
      expect(result).toEqual(item)
    },
  )

  it('[5] { done: true }를 보내면 본문에 title 키가 생기지 않는다', async () => {
    fakeSuccess({ itemId: 31, title: '서류 확인', done: true, sortOrder: 1 })

    await updateChecklistItem(31, { done: true })

    expect(JSON.parse(captured.data)).not.toHaveProperty('title')
  })

  it('[6] deleteChecklistItem(31)은 DELETE /checklist-items/31을 본문 없이 보내고 null을 돌려준다', async () => {
    fakeSuccess(null)

    const result = await deleteChecklistItem(31)

    expect(captured).toBeDefined()
    expect(captured.method).toBe('delete')
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe('/checklist-items/31')
    expect(captured.data).toBeUndefined()
    expect(result).toBeNull()
  })

  describe.each([
    [404, 'WATCH_NOT_FOUND'],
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

  it('[10] 체크리스트 함수 4개는 plans.js에서 가져온다 (01.6 함수와 같은 모듈)', async () => {
    const plans = await import('../plans')

    expect(Object.keys(plans)).toEqual(
      expect.arrayContaining([
        'getBoard',
        'moveStage',
        'giveUp',
        'undoGiveUp',
        'getChecklist',
        'addChecklistItem',
        'updateChecklistItem',
        'deleteChecklistItem',
      ]),
    )
  })
})
