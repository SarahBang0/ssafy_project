import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises } from '@vue/test-utils'
import ApiError from '@/api/ApiError'
import { getWatches } from '@/api/watches'
import { useWatchList } from '../useWatchList.js'

// FR-WATCH-03.7 찜 목록 상태 (docs/tdd/FR-WATCH-03/FR-WATCH-03.7.md, useBidSearch와 같은 모양)
// getWatches(FR-WATCH-01.5)는 목이다. 호출마다 손에 쥔 deferred를 돌려주고, 테스트가 원하는 순서로 푼다.
vi.mock('@/api/watches', () => ({ getWatches: vi.fn() }))

let pending // getWatches 호출 순서대로 쌓이는 { resolve, reject }

beforeEach(() => {
  pending = []
  getWatches.mockReset()
  getWatches.mockImplementation(
    () =>
      new Promise((resolve, reject) => {
        pending.push({ resolve, reject })
      }),
  )
})

const item = (id) => ({ watchId: id, targetType: 'BID', memo: null })
const response = (fields = {}) => ({
  items: [item(1), item(2)],
  page: 1,
  size: 20,
  totalCount: 2,
  collectedAt: '2026-12-03T10:00:00+09:00',
  ...fields,
})
const apiError = (code, status = 500) => new ApiError({ code, message: `${code} 메시지`, status })

// 응답을 보내고 상태에 반영될 때까지 기다린다
async function settle(index, how, value) {
  expect(pending[index], `getWatches ${index + 1}번째 호출이 없다`).toBeDefined()
  pending[index][how](value)
  await flushPromises()
}

describe('useWatchList (FR-WATCH-03.7)', () => {
  // FR-BID-02.25: 목록 한 쪽 8개로 고정해 요청에 size=8이 붙는다 (12/09 예진 지시 13-2)
  it('[1] load(2)는 getWatches를 쪽·크기 8·마감순으로 한 번 부르고 응답 전 loading은 true다', () => {
    const state = useWatchList()

    state.load(2)

    expect(getWatches).toHaveBeenCalledTimes(1)
    expect(getWatches).toHaveBeenCalledWith({ page: 2, size: 8, sort: 'closeAt' })
    expect(getWatches.mock.calls[0][0].size).toBe(8)
    expect(state.loading.value).toBe(true)
  })

  it('[2] 성공 응답의 다섯 값이 그대로 상태에 들어가고 loading은 false, error는 null이다', async () => {
    const state = useWatchList()
    const body = response()

    state.load(1)
    await settle(0, 'resolve', body)

    expect(state.items.value).toStrictEqual(body.items)
    expect(state.page.value).toBe(1)
    expect(state.size.value).toBe(20)
    expect(state.totalCount.value).toBe(2)
    expect(state.collectedAt.value).toBe('2026-12-03T10:00:00+09:00')
    expect(state.loading.value).toBe(false)
    expect(state.error.value).toBeNull()
  })

  it('[3] 찜이 없는 응답(빈 items, totalCount 0, collectedAt null)도 그대로 들어가고 error는 null이다', async () => {
    const state = useWatchList()

    state.load(1)
    await settle(0, 'resolve', response({ items: [], totalCount: 0, collectedAt: null }))

    expect(state.items.value).toStrictEqual([])
    expect(state.page.value).toBe(1)
    expect(state.size.value).toBe(20)
    expect(state.totalCount.value).toBe(0)
    expect(state.collectedAt.value).toBeNull()
    expect(state.error.value).toBeNull()
  })

  it.each([
    ['500 INTERNAL_ERROR', 'INTERNAL_ERROR', 500],
    ['네트워크 실패 NETWORK_ERROR', 'NETWORK_ERROR', undefined],
  ])(
    '[4] %s로 실패하면 error에 code·message가 들어가고 loading은 false다',
    async (_label, code, status) => {
      const state = useWatchList()

      state.load(1)
      await settle(0, 'reject', apiError(code, status))

      expect(state.error.value).toMatchObject({ code, message: `${code} 메시지` })
      expect(state.loading.value).toBe(false)
    },
  )

  it('[5] 실패 뒤 새 load를 시작하면 응답 전에 error는 null이다', async () => {
    const state = useWatchList()
    state.load(1)
    await settle(0, 'reject', apiError('INTERNAL_ERROR'))
    expect(state.error.value).not.toBeNull()

    state.load(2)

    expect(getWatches).toHaveBeenCalledTimes(2)
    expect(state.error.value).toBeNull()
    expect(state.loading.value).toBe(true)
  })

  it('[6] 1쪽 뒤 2쪽을 불렀고 응답이 2쪽, 1쪽 순서로 와도 상태는 2쪽 응답이고 loading은 2쪽 응답 뒤 false다', async () => {
    const state = useWatchList()
    const bodyA = response({ items: [item('A')], page: 1, totalCount: 21 })
    const bodyB = response({ items: [item('B')], page: 2, totalCount: 21 })
    state.load(1)
    state.load(2)

    await settle(1, 'resolve', bodyB)
    expect(state.items.value).toStrictEqual(bodyB.items)
    expect(state.loading.value).toBe(false)

    await settle(0, 'resolve', bodyA)
    expect(state.items.value).toStrictEqual(bodyB.items)
    expect(state.page.value).toBe(2)
    expect(state.loading.value).toBe(false)
  })

  it('[7] 앞 요청의 응답이 먼저 와도 상태가 안 바뀌고 loading은 true, 뒤 요청 응답이 오면 그것이 들어간다', async () => {
    const state = useWatchList()
    const bodyA = response({ items: [item('A')], page: 1, totalCount: 21 })
    const bodyB = response({ items: [item('B')], page: 2, totalCount: 21 })
    state.load(1)
    state.load(2)
    expect(getWatches).toHaveBeenCalledTimes(2)

    await settle(0, 'resolve', bodyA)
    expect(state.items.value).toStrictEqual([])
    expect(state.totalCount.value).toBeNull()
    expect(state.loading.value).toBe(true)

    await settle(1, 'resolve', bodyB)
    expect(state.items.value).toStrictEqual(bodyB.items)
    expect(state.loading.value).toBe(false)
  })

  it('[8] 앞 요청이 실패해도 뒤 요청이 끝나기 전에는 error가 없고 loading은 true이며, 뒤가 성공하면 그것이 들어간다', async () => {
    const state = useWatchList()
    const bodyB = response({ items: [item('B')], page: 2, totalCount: 21 })
    state.load(1)
    state.load(2)
    expect(getWatches).toHaveBeenCalledTimes(2)

    await settle(0, 'reject', apiError('INTERNAL_ERROR'))
    expect(state.error.value).toBeNull()
    expect(state.loading.value).toBe(true)

    await settle(1, 'resolve', bodyB)
    expect(state.items.value).toStrictEqual(bodyB.items)
    expect(state.error.value).toBeNull()
    expect(state.loading.value).toBe(false)
  })

  // FR-BID-02.25: 목록 한 쪽 8개로 고정해 요청에 size=8이 붙는다 (12/09 예진 지시 13-2)
  it('[9] 3쪽 load가 실패한 뒤 retry하면 같은 3쪽으로 한 번 더 불리고 성공하면 결과가 들어가며 error는 null이다', async () => {
    const state = useWatchList()
    const body = response({ page: 3, totalCount: 45 })
    state.load(3)
    await settle(0, 'reject', apiError('INTERNAL_ERROR'))
    expect(state.error.value).not.toBeNull()

    state.retry()
    await settle(1, 'resolve', body)

    expect(getWatches).toHaveBeenCalledTimes(2)
    expect(getWatches).toHaveBeenNthCalledWith(1, { page: 3, size: 8, sort: 'closeAt' })
    expect(getWatches).toHaveBeenNthCalledWith(2, { page: 3, size: 8, sort: 'closeAt' })
    expect(state.items.value).toStrictEqual(body.items)
    expect(state.error.value).toBeNull()
    expect(state.loading.value).toBe(false)
  })

  it('[10] 다시 시도 요청이 진행 중일 때 retry를 두 번 더 불러도 추가 요청이 없다', async () => {
    const state = useWatchList()
    state.load(1)
    await settle(0, 'reject', apiError('INTERNAL_ERROR'))
    state.retry()
    expect(getWatches).toHaveBeenCalledTimes(2)

    state.retry()
    state.retry()

    expect(getWatches).toHaveBeenCalledTimes(2)
  })

  it('[11] load를 부른 적이 없으면 retry는 아무것도 부르지 않는다', () => {
    const state = useWatchList()

    state.retry()

    expect(getWatches).not.toHaveBeenCalled()
    expect(state.loading.value).toBe(false)
  })
})
