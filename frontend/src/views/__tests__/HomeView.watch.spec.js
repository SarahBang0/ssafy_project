import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { defineComponent, h } from 'vue'
import { createMemoryHistory, createRouter, RouterView } from 'vue-router'

import { getHome } from '@/api/home'
import { watchBid } from '@/api/watches'
import { deferred, heartOf, hold, loginAs } from '@/components/watch/__tests__/watchTestHelpers'
import { useAuthStore } from '@/stores/auth'
import HomeView from '@/views/HomeView.vue'

// FR-WATCH-01.7 홈: 로그인 상태가 바뀌면 다시 불러온다 (docs/tdd/FR-WATCH-01/FR-WATCH-01.7.md 케이스 12).
vi.mock('@/api/home')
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

// 응답마다 새 객체 (같은 객체를 다시 주면 화면이 바뀐 줄 모른다)
function homeData({ firstWatched = false } = {}) {
  const closing = [bid(1, { watched: firstWatched }), bid(2), bid(3)]
  const todayBids = [bid(101), bid(102)]
  return {
    collectedAt: '2026-12-03T10:00:00+09:00',
    closingSoon: { totalCount: closing.length, items: closing },
    today: { totalCount: todayBids.length, items: todayBids },
  }
}

let router
let wrapper

beforeEach(async () => {
  vi.resetAllMocks()
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: HomeView },
      { path: '/bids', component: { template: '<div />' } },
      { path: '/bids/:bidNo', component: { template: '<div />' } },
    ],
  })
  await router.push('/')
  await router.isReady()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

async function mountHome() {
  const Host = defineComponent({ render: () => h(RouterView) })
  wrapper = mount(Host, { global: { plugins: [router] }, attachTo: document.body })
  await flushPromises()
  return wrapper
}

const firstHeart = (w) => heartOf(w.find('.home-sections__closing .bid-card'))

describe('FR-WATCH-01.7 HomeView 로그인 상태 변화', () => {
  // 로그인 상태에서 시작하는지(startLoggedIn)와 상태를 바꾸는 동작
  it.each([
    ['로그인', false, () => loginAs(2)],
    ['로그아웃(auth.logout)', true, () => useAuthStore().logout()],
    ['세션 만료(auth.clear)', true, () => useAuthStore().clear()],
  ])('[12] %s 뒤에는 getHome을 한 번 더 부른다', async (_name, startLoggedIn, change) => {
    if (startLoggedIn) loginAs()
    vi.mocked(getHome).mockImplementation(() => Promise.resolve(homeData()))
    await mountHome()
    expect(getHome).toHaveBeenCalledTimes(1)

    await change()
    await flushPromises()

    expect(getHome).toHaveBeenCalledTimes(2)
  })

  it('[12] 로그인해서 다시 받은 홈의 watched가 하트에 그대로 반영된다', async () => {
    const second = deferred()
    vi.mocked(getHome).mockResolvedValueOnce(homeData()).mockReturnValueOnce(second.promise)
    const w = await mountHome()
    expect(firstHeart(w).attributes('aria-label')).toBe('찜하기')

    loginAs()
    await flushPromises()
    second.resolve(homeData({ firstWatched: true }))
    await flushPromises()

    expect(firstHeart(w).attributes('aria-label')).toBe('찜 해제')
  })

  it('[12] 로그아웃하면 이전 사용자가 누른 하트가 남지 않고 다시 받은 서버 값으로 보인다', async () => {
    loginAs()
    const second = deferred()
    vi.mocked(getHome).mockResolvedValueOnce(homeData()).mockReturnValueOnce(second.promise)
    const request = hold(watchBid)
    const w = await mountHome()
    await firstHeart(w).trigger('click')
    request.resolve({ watchId: 1, stage: 'NOTICE' })
    await flushPromises()
    expect(firstHeart(w).attributes('aria-label')).toBe('찜 해제')

    useAuthStore().clear()
    await flushPromises()
    second.resolve(homeData()) // 비로그인 응답: watched 모두 false
    await flushPromises()

    expect(firstHeart(w).attributes('aria-label')).toBe('찜하기')
  })
})
