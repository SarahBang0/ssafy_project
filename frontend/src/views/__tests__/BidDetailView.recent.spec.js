import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getBidDetail } from '@/api/bids'
import http from '@/api/http'
import { BID_DETAIL_MOCK } from '@/api/mocks/bidDetail'
import BidDetailHeader from '@/components/BidDetailHeader.vue'
import { loginAs, stubVisualViewport } from '@/components/watch/__tests__/watchTestHelpers'
import WatchMemoLine from '@/components/watch/WatchMemoLine.vue'
import BidDetailView from '@/views/BidDetailView.vue'

// FR-BID-08.3 공고 상세를 열면 「최근 본 공고」 기록
const record = vi.hoisted(() => ({ calls: vi.fn(), respond: null }))

vi.mock('@/api/bids')
// vi.fn이 돌려준 Promise는 vitest가 대신 받아 버려 처리되지 않은 거부가 안 잡힌다. 그래서 호출 기록만 vi.fn에 남긴다.
vi.mock('@/api/recentBids', () => ({
  recordRecentBid: (bidNo) => {
    record.calls(bidNo)
    return record.respond()
  },
}))

const NO = 'R26BK01736987'
const OTHER_NO = 'R26BK01736988'
const originalAdapter = http.defaults.adapter

let router
let wrapper

beforeEach(() => {
  vi.resetAllMocks()
  stubVisualViewport()
  // 상세 안의 다른 구역이 부르는 API는 응답하지 않게 둔다 (실제 네트워크 없음)
  http.defaults.adapter = () => new Promise(() => {})
  record.respond = () => Promise.resolve(null)
  vi.mocked(getBidDetail).mockImplementation((bidNo) =>
    Promise.resolve({ ...BID_DETAIL_MOCK, bidNoticeNo: bidNo, watched: true }),
  )
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  http.defaults.adapter = originalAdapter
  vi.unstubAllGlobals()
})

async function mountDetail() {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/bids/:bidNo', component: BidDetailView }],
  })
  await router.push(`/bids/${NO}`)
  await router.isReady()
  wrapper = mount(BidDetailView, { global: { plugins: [router] } })
  await flushPromises()
  return wrapper
}

describe('FR-BID-08.3 BidDetailView 최근 본 공고 기록', () => {
  it('[2] 로그인 상태면 상세를 받은 뒤 한 번 부르고, 같은 공고를 다시 받아도 늘지 않는다', async () => {
    loginAs()
    const w = await mountDetail()
    expect(record.calls).toHaveBeenCalledTimes(1)
    expect(record.calls).toHaveBeenCalledWith(NO)

    w.findComponent(WatchMemoLine).vm.$emit('unwatched')
    await flushPromises()

    expect(getBidDetail).toHaveBeenCalledTimes(2)
    expect(record.calls).toHaveBeenCalledTimes(1)
  })

  it('[2] 주소가 다른 공고로 바뀌면 그 공고를 한 번 기록한다', async () => {
    loginAs()
    await mountDetail()

    await router.push(`/bids/${OTHER_NO}`)
    await flushPromises()

    expect(record.calls.mock.calls).toEqual([[NO], [OTHER_NO]])
  })

  it('[2][3] 비로그인이면 부르지 않고, 로그인되어 상세를 다시 받으면 그때 한 번 부른다', async () => {
    await mountDetail()
    expect(record.calls).not.toHaveBeenCalled()

    loginAs()
    await flushPromises()

    expect(record.calls.mock.calls).toEqual([[NO]])
  })

  it.each([
    [404, 'BID_NOT_FOUND'],
    [500, 'INTERNAL_ERROR'],
  ])('[4] 상세가 %s면 부르지 않는다', async (status, code) => {
    loginAs()
    vi.mocked(getBidDetail).mockRejectedValue(new ApiError({ code, message: '', status }))

    await mountDetail()

    expect(record.calls).not.toHaveBeenCalled()
  })

  it.each([
    [401, 'UNAUTHORIZED'],
    [404, 'BID_NOT_FOUND'],
    [500, 'INTERNAL_ERROR'],
    [undefined, 'NETWORK_ERROR'],
  ])('[5] 기록이 %s %s로 실패해도 화면은 그대로다', async (status, code) => {
    loginAs()
    let fail
    record.respond = () => new Promise((_resolve, reject) => (fail = reject))
    const w = await mountDetail()
    const before = w.html()

    fail(new ApiError({ code, message: '서버 메시지', status }))
    await flushPromises()

    expect(w.findComponent(BidDetailHeader).exists()).toBe(true)
    expect(w.html()).toBe(before)
  })
})
