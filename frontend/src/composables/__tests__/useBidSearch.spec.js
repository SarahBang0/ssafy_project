import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises } from '@vue/test-utils'
import ApiError from '@/api/ApiError'
import { searchBids } from '@/api/bids'
import { useBidSearch } from '../useBidSearch.js'

// FR-BID-02.16 검색 상태 (docs/tdd/FR-BID-02/FR-BID-02.16.md 케이스 1~10)
// searchBids(02.10)는 목이다. 호출마다 손에 쥔 deferred를 돌려주고, 테스트가 원하는 순서로 푼다.
vi.mock('@/api/bids', () => ({ searchBids: vi.fn() }))

let pending // searchBids 호출 순서대로 쌓이는 { resolve, reject }

beforeEach(() => {
  pending = []
  searchBids.mockReset()
  searchBids.mockImplementation(
    () =>
      new Promise((resolve, reject) => {
        pending.push({ resolve, reject })
      }),
  )
})

const card = (bidNo) => ({ bidNo, title: `공고 ${bidNo}` })
const response = (fields = {}) => ({
  items: [card('R1'), card('R2')],
  page: 1,
  size: 20,
  totalCount: 2,
  collectedAt: '2026-12-03T10:00:00+09:00',
  ...fields,
})
const apiError = (code, status = 500) => new ApiError({ code, message: `${code} 메시지`, status })

const CONDITION = { keyword: '시스템', page: 1, sort: 'latest' }
// FR-BID-02.25: 목록 한 쪽 8개로 고정해 요청에 size=8이 붙는다 (12/09 예진 지시 13-2)
const PARAMS = { keyword: '시스템', sort: 'latest', page: 1, size: 8 }

// 응답을 보내고 상태에 반영될 때까지 기다린다
async function settle(index, how, value) {
  expect(pending[index], `searchBids ${index + 1}번째 호출이 없다`).toBeDefined()
  pending[index][how](value)
  await flushPromises()
}

describe('useBidSearch (FR-BID-02.16)', () => {
  it('[1] 조건으로 search하면 searchBids가 요청 파라미터로 한 번 불리고 응답 전 loading은 true다', () => {
    const state = useBidSearch()

    state.search(CONDITION)

    expect(searchBids).toHaveBeenCalledTimes(1)
    expect(searchBids).toHaveBeenCalledWith(PARAMS)
    expect(state.loading.value).toBe(true)
  })

  it('[2] 성공 응답의 다섯 값이 그대로 상태에 들어가고 loading은 false, error는 null이다', async () => {
    const state = useBidSearch()
    const body = response()

    state.search(CONDITION)
    await settle(0, 'resolve', body)

    expect(state.items.value).toStrictEqual(body.items)
    expect(state.page.value).toBe(1)
    expect(state.size.value).toBe(20)
    expect(state.totalCount.value).toBe(2)
    expect(state.collectedAt.value).toBe('2026-12-03T10:00:00+09:00')
    expect(state.loading.value).toBe(false)
    expect(state.error.value).toBeNull()
  })

  it('[3] 결과가 없는 응답(빈 items, totalCount 0, collectedAt null)도 그대로 들어가고 error는 null이다', async () => {
    const state = useBidSearch()

    state.search(CONDITION)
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
    async (_l, code, status) => {
      const state = useBidSearch()

      state.search(CONDITION)
      await settle(0, 'reject', apiError(code, status))

      expect(state.error.value).toMatchObject({ code, message: `${code} 메시지` })
      expect(state.loading.value).toBe(false)
    },
  )

  it('[5] 실패 뒤 새 search를 시작하면 응답 전에 error는 null이고 이전 성공 결과는 그대로다', async () => {
    const state = useBidSearch()
    const body = response()
    state.search(CONDITION)
    await settle(0, 'resolve', body)
    state.search({ ...CONDITION, page: 2 })
    await settle(1, 'reject', apiError('INTERNAL_ERROR'))
    expect(state.error.value).not.toBeNull()

    state.search({ ...CONDITION, page: 3 })

    expect(searchBids).toHaveBeenCalledTimes(3)
    expect(state.error.value).toBeNull()
    expect(state.items.value).toStrictEqual(body.items)
    expect(state.totalCount.value).toBe(2)
  })

  it('[6] A 뒤 B를 불렀고 응답이 B, A 순서로 와도 상태는 B이고 loading은 B 응답 뒤 false다', async () => {
    const state = useBidSearch()
    const bodyA = response({ items: [card('A')], totalCount: 1 })
    const bodyB = response({ items: [card('B')], totalCount: 1 })
    state.search({ ...CONDITION, keyword: 'A' })
    state.search({ ...CONDITION, keyword: 'B' })

    await settle(1, 'resolve', bodyB)
    expect(state.items.value).toStrictEqual(bodyB.items)
    expect(state.loading.value).toBe(false)

    await settle(0, 'resolve', bodyA)
    expect(state.items.value).toStrictEqual(bodyB.items)
    expect(state.loading.value).toBe(false)
  })

  it('[7] A 뒤 B를 불렀고 응답이 A, B 순서로 오면 A가 와도 상태가 안 바뀌고 loading은 true, B가 오면 B가 들어간다', async () => {
    const state = useBidSearch()
    const bodyA = response({ items: [card('A')], totalCount: 1 })
    const bodyB = response({ items: [card('B')], totalCount: 1 })
    state.search({ ...CONDITION, keyword: 'A' })
    state.search({ ...CONDITION, keyword: 'B' })
    expect(searchBids).toHaveBeenCalledTimes(2)

    await settle(0, 'resolve', bodyA)
    expect(state.items.value).toStrictEqual([])
    expect(state.totalCount.value).toBeNull()
    expect(state.loading.value).toBe(true)

    await settle(1, 'resolve', bodyB)
    expect(state.items.value).toStrictEqual(bodyB.items)
    expect(state.loading.value).toBe(false)
  })

  it('[8] A가 실패해도 B가 끝나기 전에는 error가 없고 loading은 true이며, B가 성공하면 B가 들어간다', async () => {
    const state = useBidSearch()
    const bodyB = response({ items: [card('B')], totalCount: 1 })
    state.search({ ...CONDITION, keyword: 'A' })
    state.search({ ...CONDITION, keyword: 'B' })
    expect(searchBids).toHaveBeenCalledTimes(2)

    await settle(0, 'reject', apiError('INTERNAL_ERROR'))
    expect(state.error.value).toBeNull()
    expect(state.loading.value).toBe(true)

    await settle(1, 'resolve', bodyB)
    expect(state.items.value).toStrictEqual(bodyB.items)
    expect(state.error.value).toBeNull()
    expect(state.loading.value).toBe(false)
  })

  it('[9] 검색이 실패한 뒤 retry하면 같은 파라미터로 한 번 더 불리고 성공하면 결과가 들어가며 error는 null이다', async () => {
    const state = useBidSearch()
    const body = response()
    state.search(CONDITION)
    await settle(0, 'reject', apiError('INTERNAL_ERROR'))
    expect(state.error.value).not.toBeNull()

    state.retry()
    await settle(1, 'resolve', body)

    expect(searchBids).toHaveBeenCalledTimes(2)
    expect(searchBids).toHaveBeenNthCalledWith(1, PARAMS)
    expect(searchBids).toHaveBeenNthCalledWith(2, PARAMS)
    expect(state.items.value).toStrictEqual(body.items)
    expect(state.error.value).toBeNull()
    expect(state.loading.value).toBe(false)
  })

  it('[10] 다시 시도 요청이 진행 중일 때 retry를 두 번 더 불러도 추가 요청이 없다', async () => {
    const state = useBidSearch()
    state.search(CONDITION)
    await settle(0, 'reject', apiError('INTERNAL_ERROR'))
    state.retry()
    expect(searchBids).toHaveBeenCalledTimes(2)

    state.retry()
    state.retry()

    expect(searchBids).toHaveBeenCalledTimes(2)
  })

  it('[10] 처음 search 전에 retry하면 요청이 없고, 이후 search는 한 번만 요청한다', () => {
    const state = useBidSearch()

    state.retry()
    expect(searchBids).not.toHaveBeenCalled()

    state.search(CONDITION)
    expect(searchBids).toHaveBeenCalledTimes(1)
  })

  it('[10] 첫 검색이 진행 중일 때 retry해도 추가 요청이 없다', () => {
    const state = useBidSearch()
    state.search(CONDITION)
    expect(searchBids).toHaveBeenCalledTimes(1)

    state.retry()

    expect(searchBids).toHaveBeenCalledTimes(1)
  })
})
