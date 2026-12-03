import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'

import ApiError from '@/api/ApiError'
import { useAuthStore } from '@/stores/auth'
import { useRecommendedList } from '../useRecommendedList.js'

// FR-MATCH-01.13 맞춤 목록 상태 컴포저블 (docs/tdd/FR-MATCH-01/FR-MATCH-01.13.md 케이스 1~10)
// 부를 함수는 가짜다. 호출마다 손에 쥔 deferred를 돌려주고 테스트가 원하는 때 성공·실패시킨다.
// 로그인 상태는 실제 Pinia 인증 스토어로 만든다.

let pending // 가짜 함수 호출 순서대로 쌓이는 { resolve, reject }
let fetcher

beforeEach(() => {
  setActivePinia(createPinia())
  useAuthStore().setLogin({ accessToken: 'access-token', member: { id: 1 } })
  pending = []
  fetcher = vi.fn(
    () =>
      new Promise((resolve, reject) => {
        pending.push({ resolve, reject })
      }),
  )
})

const item = (id) => ({ bidNoticeNo: `R26BK${id}`, score: 2 })
const response = (fields = {}) => ({
  items: [item(1), item(2)],
  page: 1,
  size: 20,
  totalCount: 2,
  collectedAt: '2026-12-03T10:00:00+09:00',
  ...fields,
})
const apiError = (code, status) => new ApiError({ code, message: `${code} 메시지`, status })

// 응답을 보내고 상태에 반영될 때까지 기다린다
async function settle(index, how, value) {
  expect(pending[index], `가짜 함수 ${index + 1}번째 호출이 없다`).toBeDefined()
  pending[index][how](value)
  await flushPromises()
}

// 상태를 만들고 첫 load를 성공시켜 값을 채운다
async function filledState(body = response()) {
  const state = useRecommendedList(fetcher)
  state.load({ sort: 'score', page: 1 })
  await settle(0, 'resolve', body)
  return state
}

describe('useRecommendedList (FR-MATCH-01.13)', () => {
  it('처음 값은 loading false, error null, items [], 나머지 null이다', () => {
    const state = useRecommendedList(fetcher)

    expect(state.loading.value).toBe(false)
    expect(state.error.value).toBeNull()
    expect(state.items.value).toEqual([])
    expect(state.page.value).toBeNull()
    expect(state.size.value).toBeNull()
    expect(state.totalCount.value).toBeNull()
    expect(state.collectedAt.value).toBeNull()
  })

  it('[1] 값이 있는 상태에서 load하면 응답 전에 loading true, 받은 값 그대로 함수를 부르고 이전 값은 그대로다', async () => {
    const body = response({ items: [item(7)], page: 3, totalCount: 45 })
    const state = await filledState(body)

    state.load({ sort: 'closeAt', page: 2 })

    expect(state.loading.value).toBe(true)
    expect(fetcher).toHaveBeenLastCalledWith({ sort: 'closeAt', page: 2 })
    expect(state.items.value).toEqual(body.items)
    expect(state.page.value).toBe(3)
    expect(state.size.value).toBe(20)
    expect(state.totalCount.value).toBe(45)
    expect(state.collectedAt.value).toBe('2026-12-03T10:00:00+09:00')
  })

  it('[2] 앞 요청이 실패해 error가 있어도 다시 load하면 error가 바로 null이다', async () => {
    const state = useRecommendedList(fetcher)
    state.load({ page: 1 })
    await settle(0, 'reject', apiError('INTERNAL_ERROR', 500))
    expect(state.error.value).not.toBeNull()

    state.load({ page: 1 })

    expect(state.error.value).toBeNull()
    expect(state.loading.value).toBe(true)
  })

  it('[3] 성공하면 다섯 값을 응답대로 채우고 loading은 false다', async () => {
    const body = response({ items: [item(1)], page: 2, size: 20, totalCount: 21 })
    const state = useRecommendedList(fetcher)

    state.load({ page: 2 })
    await settle(0, 'resolve', body)

    expect(state.items.value).toEqual(body.items)
    expect(state.page.value).toBe(2)
    expect(state.size.value).toBe(20)
    expect(state.totalCount.value).toBe(21)
    expect(state.collectedAt.value).toBe(body.collectedAt)
    expect(state.loading.value).toBe(false)
  })

  it.each([
    ['collectedAt 키가 없는 응답', () => ({ items: [], page: 1, size: 20, totalCount: 0 })],
    ['collectedAt이 null인 응답', () => response({ collectedAt: null })],
  ])('[4] %s이면 collectedAt은 null이다', async (_label, makeBody) => {
    const state = await filledState()
    expect(state.collectedAt.value).not.toBeNull()

    state.load({ page: 1 })
    await settle(1, 'resolve', makeBody())

    expect(state.collectedAt.value).toBeNull()
  })

  it('[5] 성공한 뒤 500으로 실패하면 error가 받은 그 ApiError이고 loading은 false, 이전 값은 그대로다', async () => {
    const body = response()
    const state = await filledState(body)
    const failure = apiError('INTERNAL_ERROR', 500)

    state.load({ page: 2 })
    await settle(1, 'reject', failure)

    expect(state.error.value).toBe(failure)
    expect(state.loading.value).toBe(false)
    expect(state.items.value).toEqual(body.items)
    expect(state.page.value).toBe(1)
    expect(state.totalCount.value).toBe(2)
  })

  describe('[6] 요청이 겹치면 마지막으로 시작한 요청의 결과만 남는다', () => {
    const bodyX = response({ items: [item('X')], page: 1, totalCount: 63 })
    const bodyA = response({ items: [item('A')], page: 2, totalCount: 63 })
    const bodyB = response({ items: [item('B')], page: 3, totalCount: 63 })
    const failureA = apiError('INTERNAL_ERROR', 500)
    const failureB = apiError('NETWORK_ERROR', undefined)

    it.each([
      ['B 성공 뒤 A 성공', ['resolve', bodyB], ['resolve', bodyA], bodyB, null],
      ['B 성공 뒤 A 실패', ['resolve', bodyB], ['reject', failureA], bodyB, null],
      ['B 실패 뒤 A 성공', ['reject', failureB], ['resolve', bodyA], bodyX, failureB],
    ])('%s', async (_label, [bHow, bValue], [aHow, aValue], expectedBody, expectedError) => {
      const state = await filledState(bodyX)
      state.load({ page: 2 }) // A
      state.load({ page: 3 }) // B

      await settle(2, bHow, bValue)
      expect(state.loading.value).toBe(false)
      expect(state.error.value).toBe(expectedError)
      expect(state.items.value).toEqual(expectedBody.items)

      await settle(1, aHow, aValue)
      expect(state.items.value).toEqual(expectedBody.items)
      expect(state.page.value).toBe(expectedBody.page)
      expect(state.error.value).toBe(expectedError)
      expect(state.loading.value).toBe(false)
    })
  })

  it('[7] load가 실패한 뒤 retry하면 같은 값으로 한 번 더 부르고 성공하면 채운다', async () => {
    const body = response({ items: [item(9)], page: 3, totalCount: 45 })
    const state = useRecommendedList(fetcher)
    state.load({ sort: 'price', page: 3 })
    await settle(0, 'reject', apiError('INTERNAL_ERROR', 500))

    state.retry()

    expect(fetcher).toHaveBeenCalledTimes(2)
    expect(fetcher).toHaveBeenNthCalledWith(2, { sort: 'price', page: 3 })

    await settle(1, 'resolve', body)

    expect(state.items.value).toEqual(body.items)
    expect(state.error.value).toBeNull()
    expect(state.loading.value).toBe(false)
  })

  it('[8] load를 부른 적이 없으면 retry는 함수를 부르지 않는다', () => {
    const state = useRecommendedList(fetcher)

    state.retry()

    expect(fetcher).not.toHaveBeenCalled()
    expect(state.loading.value).toBe(false)
  })

  it('[8] 부르는 중에 retry하면 함수 호출 수가 그대로다', () => {
    const state = useRecommendedList(fetcher)
    state.load({ page: 1 })
    expect(fetcher).toHaveBeenCalledTimes(1)

    state.retry()

    expect(fetcher).toHaveBeenCalledTimes(1)
  })

  it('[9] 401이고 로그인이 비었으면 error는 null이고 loading은 true 그대로다', async () => {
    useAuthStore().clear()
    const state = useRecommendedList(fetcher)
    state.load({ page: 1 })

    await settle(0, 'reject', apiError('UNAUTHORIZED', 401))

    expect(state.error.value).toBeNull()
    expect(state.loading.value).toBe(true)
  })

  it('[10] 401인데 로그인 상태가 그대로면 error가 그 ApiError이고 loading은 false다', async () => {
    const failure = apiError('UNAUTHORIZED', 401)
    const state = useRecommendedList(fetcher)
    state.load({ page: 1 })

    await settle(0, 'reject', failure)

    expect(state.error.value).toBe(failure)
    expect(state.loading.value).toBe(false)
  })
})
