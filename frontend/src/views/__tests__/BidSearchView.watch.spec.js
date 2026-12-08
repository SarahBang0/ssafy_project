import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { h } from 'vue'
import { createMemoryHistory, createRouter, RouterView } from 'vue-router'

import { searchBids } from '@/api/bids'
import { getCategories } from '@/api/categories'
import { watchBid } from '@/api/watches'
import { deferred, heartOf, hold, loginAs } from '@/components/watch/__tests__/watchTestHelpers'
import { useAuthStore } from '@/stores/auth'
import BidSearchView from '@/views/BidSearchView.vue'

// FR-BID-02.22(12/08): 검색 결과가 카드에서 줄로 바뀌어 .bid-card → .bid-row (선택자만 고침)
// FR-WATCH-01.7 검색: 다시 불러오면 서버 값이 하트를 덮고(케이스 10), 로그인 상태가 바뀌면 다시 불러온다(케이스 12).
vi.mock('@/api/bids')
vi.mock('@/api/categories')
vi.mock('@/api/watches', () => ({
  watchBid: vi.fn(),
  unwatchBid: vi.fn(),
  watchPreSpec: vi.fn(),
  unwatchPreSpec: vi.fn(),
}))

function bid(n, overrides = {}) {
  return {
    bidNoticeNo: `R26BK${String(n).padStart(8, '0')}`,
    bidNoticeOrd: '000',
    title: `테스트 공고 ${n}`,
    demandAgencyName: '○○광역시 ○○구',
    estimatedPrice: 120000000,
    budgetAmount: null,
    closeAt: '2026-12-04T10:00:00+09:00',
    noticeKind: '등록공고',
    isNegotiation: false,
    watched: false,
    ...overrides,
  }
}

// 07 「공고 검색」 응답 (호출마다 새 객체)
const body = ({ items = [bid(1), bid(2)], page = 1 } = {}) => ({
  items,
  page,
  size: 20,
  totalCount: 40,
  collectedAt: '2026-12-03T10:00:00+09:00',
})

let requests
let router
let wrapper

beforeEach(() => {
  vi.resetAllMocks()
  requests = []
  vi.mocked(getCategories).mockImplementation(() => new Promise(() => {}))
  vi.mocked(searchBids).mockImplementation(() => {
    const pending = deferred()
    requests.push(pending)
    return pending.promise
  })
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

async function mountAt(path) {
  const blank = { render: () => null }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: blank },
      { path: '/bids', name: 'bids', component: BidSearchView },
      { path: '/bids/:bidNo', component: blank },
    ],
  })
  await router.push(path)
  await router.isReady()
  wrapper = mount({ render: () => h(RouterView) }, { global: { plugins: [router] } })
  await flushPromises()
}

// index번째 호출에 응답한다. 호출이 없으면 (기능 미구현) 여기서 실패한다.
async function answer(index, response = body()) {
  expect(requests.length, `${index + 1}번째 searchBids 호출이 있어야 한다`).toBeGreaterThan(index)
  requests[index].resolve(response)
  await flushPromises()
}

const params = () => vi.mocked(searchBids).mock.calls.map(([p]) => p)
const firstHeart = () => heartOf(wrapper.find('.bid-row'))

describe('FR-WATCH-01.7 BidSearchView 로그인 상태 변화', () => {
  // 로그인 상태에서 시작하는지(startLoggedIn)와 상태를 바꾸는 동작
  it.each([
    ['로그인', false, () => loginAs(2)],
    ['로그아웃(auth.logout)', true, () => useAuthStore().logout()],
    ['세션 만료(auth.clear)', true, () => useAuthStore().clear()],
  ])(
    '[12] %s 뒤에는 같은 조건으로 searchBids를 한 번 더 부른다',
    async (_name, startLoggedIn, change) => {
      if (startLoggedIn) loginAs()
      await mountAt('/bids?keyword=도로&page=2')
      await answer(0)
      expect(searchBids).toHaveBeenCalledTimes(1)

      await change()
      await flushPromises()

      expect(searchBids).toHaveBeenCalledTimes(2)
      expect(params()[1]).toEqual(params()[0])
    },
  )

  it('[12] 로그인해서 다시 받은 결과의 watched가 하트에 그대로 반영된다', async () => {
    await mountAt('/bids')
    await answer(0)
    expect(firstHeart().attributes('aria-label')).toBe('찜하기')

    loginAs()
    await flushPromises()
    await answer(1, body({ items: [bid(1, { watched: true }), bid(2)] }))

    expect(firstHeart().attributes('aria-label')).toBe('찜 해제')
  })

  it('[12] 로그아웃하면 이전 사용자가 누른 하트가 남지 않고 다시 받은 서버 값으로 보인다', async () => {
    loginAs()
    const request = hold(watchBid)
    await mountAt('/bids')
    await answer(0)
    await firstHeart().trigger('click')
    request.resolve({ watchId: 1, stage: 'NOTICE' })
    await flushPromises()
    expect(firstHeart().attributes('aria-label')).toBe('찜 해제')

    useAuthStore().clear()
    await flushPromises()
    await answer(1) // 비로그인 응답: watched 모두 false

    expect(firstHeart().attributes('aria-label')).toBe('찜하기')
  })
})

describe('FR-WATCH-01.7 BidSearchView 다시 불러오기', () => {
  it('[10] 하트를 바꾼 뒤 페이지를 바꿔 다시 불러오면 서버 값으로 덮인다', async () => {
    loginAs()
    const request = hold(watchBid)
    await mountAt('/bids')
    await answer(0)
    await firstHeart().trigger('click')
    request.resolve({ watchId: 1, stage: 'NOTICE' })
    await flushPromises()
    expect(firstHeart().attributes('aria-label')).toBe('찜 해제')

    await router.push({ name: 'bids', query: { page: '2' } })
    await flushPromises()
    await answer(1, body({ items: [bid(1), bid(2)], page: 2 })) // 서버는 watched=false

    expect(firstHeart().attributes('aria-label')).toBe('찜하기')
  })
})
