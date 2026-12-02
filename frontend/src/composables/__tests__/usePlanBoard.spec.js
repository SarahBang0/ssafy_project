import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises } from '@vue/test-utils'
import ApiError from '@/api/ApiError'
import { getBoard } from '@/api/plans'
import { usePlanBoard } from '../usePlanBoard.js'

// FR-PLAN-01.9 보드 상태 (체크리스트 1번). useWatchList와 같은 모양이다.
// getBoard(FR-PLAN-01.6)는 목이다. 호출마다 손에 쥔 deferred를 돌려주고, 테스트가 원하는 순서로 푼다.
vi.mock('@/api/plans', () => ({ getBoard: vi.fn() }))

let pending // getBoard 호출 순서대로 쌓이는 { resolve, reject }

beforeEach(() => {
  pending = []
  getBoard.mockReset()
  getBoard.mockImplementation(
    () =>
      new Promise((resolve, reject) => {
        pending.push({ resolve, reject })
      }),
  )
})

afterEach(() => {
  vi.useRealTimers()
})

const card = (id) => ({ watchId: id, stage: 'PREP', title: `카드 ${id}` })
const response = (fields = {}) => ({
  items: [card(1), card(2)],
  collectedAt: '2026-12-03T10:00:00+09:00',
  ...fields,
})
const apiError = (code, status = 500) => new ApiError({ code, message: `${code} 메시지`, status })

async function settle(index, how, value) {
  expect(pending[index], `getBoard ${index + 1}번째 호출이 없다`).toBeDefined()
  pending[index][how](value)
  await flushPromises()
}

describe('usePlanBoard (FR-PLAN-01.9)', () => {
  it('[1] load()는 getBoard를 인자 없이 한 번 부르고 응답 전 loading은 true다', () => {
    const state = usePlanBoard()

    state.load()

    expect(getBoard).toHaveBeenCalledTimes(1)
    expect(getBoard).toHaveBeenCalledWith()
    expect(state.loading.value).toBe(true)
  })

  it('[1] 성공하면 items·collectedAt을 담고 loading을 끈다', async () => {
    const state = usePlanBoard()
    state.load()

    await settle(0, 'resolve', response())

    expect(state.items.value.map((c) => c.watchId)).toEqual([1, 2])
    expect(state.collectedAt.value).toBe('2026-12-03T10:00:00+09:00')
    expect(state.loading.value).toBe(false)
    expect(state.error.value).toBeNull()
  })

  it('[1] collectedAt이 null이면 그대로 null이다', async () => {
    const state = usePlanBoard()
    state.load()

    await settle(0, 'resolve', response({ collectedAt: null }))

    expect(state.collectedAt.value).toBeNull()
  })

  it('[1] 실패하면 error에 code·message를 담고 loading을 끈다', async () => {
    const state = usePlanBoard()
    state.load()

    await settle(0, 'reject', apiError('INTERNAL_ERROR'))

    expect(state.error.value).toEqual({ code: 'INTERNAL_ERROR', message: 'INTERNAL_ERROR 메시지' })
    expect(state.loading.value).toBe(false)
  })

  it('[1] 실패 뒤 retry()는 getBoard를 한 번 더 부르고 error를 비운다', async () => {
    const state = usePlanBoard()
    state.load()
    await settle(0, 'reject', apiError('INTERNAL_ERROR'))

    state.retry()

    expect(getBoard).toHaveBeenCalledTimes(2)
    expect(state.error.value).toBeNull()
    expect(state.loading.value).toBe(true)
    await settle(1, 'resolve', response())
    expect(state.items.value).toHaveLength(2)
  })

  it('[1] 불러오는 중이거나 load를 부른 적이 없으면 retry()는 아무것도 안 한다', () => {
    const state = usePlanBoard()

    state.retry()
    expect(getBoard).not.toHaveBeenCalled()

    state.load()
    state.retry()
    expect(getBoard).toHaveBeenCalledTimes(1)
  })

  it('[1] 새로 부르기 시작하면 error만 비우고 이전 items는 그대로 둔다', async () => {
    const state = usePlanBoard()
    state.load()
    await settle(0, 'resolve', response())
    state.load()
    await settle(1, 'reject', apiError('INTERNAL_ERROR'))
    expect(state.error.value).not.toBeNull()

    state.load()

    expect(state.error.value).toBeNull()
    expect(state.items.value.map((c) => c.watchId)).toEqual([1, 2])
    expect(state.collectedAt.value).toBe('2026-12-03T10:00:00+09:00')
  })

  it('[1] 요청이 겹치면 마지막 요청의 응답만 반영한다 (앞 응답이 늦게 와도 덮지 않는다)', async () => {
    const state = usePlanBoard()
    state.load()
    state.load()

    await settle(1, 'resolve', response({ items: [card(9)] }))
    await settle(0, 'resolve', response({ items: [card(1), card(2)] }))

    expect(state.items.value.map((c) => c.watchId)).toEqual([9])
    expect(state.loading.value).toBe(false)
  })

  it('[1] 앞 요청의 늦은 실패는 버린다', async () => {
    const state = usePlanBoard()
    state.load()
    state.load()

    await settle(1, 'resolve', response())
    await settle(0, 'reject', apiError('INTERNAL_ERROR'))

    expect(state.error.value).toBeNull()
    expect(state.items.value).toHaveLength(2)
  })

  it('[1] now는 부르기 시작할 때 한 번 만든 Date이고 응답이 와도 바뀌지 않는다', async () => {
    vi.useFakeTimers()
    vi.setSystemTime(new Date('2026-12-03T10:00:00+09:00'))
    const state = usePlanBoard()

    state.load()
    const first = state.now.value
    vi.setSystemTime(new Date('2026-12-03T10:05:00+09:00'))
    await settle(0, 'resolve', response())

    expect(first).toBeInstanceOf(Date)
    expect(state.now.value).toBe(first)
    expect(state.now.value.getTime()).toBe(new Date('2026-12-03T10:00:00+09:00').getTime())

    state.load()
    expect(state.now.value.getTime()).toBe(new Date('2026-12-03T10:05:00+09:00').getTime())
  })
})
