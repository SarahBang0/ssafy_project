// FR-BID-01.71 로그인한 홈 첫 구역 장식 층: 언제 나오는지 · 점 개수 · 멈춤. 색 · 자리 · 움직임은 크롬 캡처로 본다
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { nextTick } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getRecommendedBids } from '@/api/recommended'
import HomeHeroDrift from '@/components/home/HomeHeroDrift.vue'
import HomeMain from '@/components/home/HomeMain.vue'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/plans', () => ({ getBoard: vi.fn(() => Promise.reject(new Error('mock'))) }))
vi.mock('@/api/recommended', () => ({ getRecommendedBids: vi.fn() }))
vi.mock('@/api/watches', async (importOriginal) => ({
  ...(await importOriginal()),
  getWatches: vi.fn(() => Promise.reject(new Error('mock'))),
}))

const BID = {
  bidNoticeNo: 'R26BK00000001',
  title: '맞춤 공고 1',
  demandAgencyName: '서울특별시교육청',
  estimatedPrice: 120000000,
  budgetAmount: null,
  closeAt: '2026-12-29T18:00:00+09:00',
}

let wrapper
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
})

describe('HomeMain 장식 층 (FR-BID-01.71)', () => {
  let router
  beforeEach(async () => {
    router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
    })
    await router.push('/')
    useAuthStore().setLogin({
      accessToken: 't',
      member: { id: 1, name: '홍길동', companyName: '(주)한빛소프트' },
    })
  })
  const drift = () => wrapper.find('[data-testid="home-drift"]')
  const mountMain = () => {
    wrapper = mount(HomeMain, { global: { plugins: [router] }, attachTo: document.body })
  }

  it('불러오는 동안에도, 공고 카드가 나온 뒤에도 같은 장식 층이 있고 읽기 프로그램에서 감춘다', async () => {
    let resolve
    vi.mocked(getRecommendedBids).mockReturnValue(new Promise((r) => (resolve = r)))
    mountMain()
    await nextTick()
    const before = drift().element
    expect(drift().attributes('aria-hidden')).toBe('true')

    resolve({ items: [BID], totalCount: 1 })
    await flushPromises()
    expect(wrapper.find('[data-testid="home-pick"]').exists()).toBe(true)
    expect(drift().element).toBe(before)
  })

  it.each([
    ['추천 없음', () => Promise.resolve({ items: [], totalCount: 0 })],
    ['불러오기 실패', () => Promise.reject(new Error('mock'))],
  ])('%s: 3D 찰떡이 빛과 점을 그리므로 장식 층이 없다', async (_name, answer) => {
    vi.mocked(getRecommendedBids).mockImplementation(answer)
    mountMain()
    await flushPromises()

    expect(wrapper.find('.home-main__visual').exists()).toBe(true)
    expect(drift().exists()).toBe(false)
  })
})

describe('HomeHeroDrift 점 (FR-BID-01.71)', () => {
  it.each([
    [599, 6],
    [600, 11],
  ])('폭 %i이면 점 %i개이고 빈 동그라미가 섞여 있다', async (width, count) => {
    const before = window.innerWidth
    window.innerWidth = width
    window.dispatchEvent(new Event('resize'))
    wrapper = mount(HomeHeroDrift)
    await nextTick()

    const rings = wrapper.findAll('.home-drift__dot--ring').length
    expect(wrapper.findAll('.home-drift__dot')).toHaveLength(count)
    expect(rings).toBeGreaterThan(0)
    expect(rings).toBeLessThan(count)

    window.innerWidth = before
    window.dispatchEvent(new Event('resize'))
  })

  it('화면 밖으로 나가거나 탭이 숨겨지면 멈추고, 돌아오면 다시 움직인다', async () => {
    let report
    vi.stubGlobal(
      'IntersectionObserver',
      class {
        constructor(callback) {
          report = (isIntersecting) => callback([{ isIntersecting }])
        }
        observe() {}
        unobserve() {}
      },
    )
    wrapper = mount(HomeHeroDrift)
    const still = async () => {
      await nextTick()
      return wrapper.classes().includes('home-drift--still')
    }
    expect(await still()).toBe(false)

    report(false)
    expect(await still()).toBe(true)
    report(true)
    expect(await still()).toBe(false)

    vi.spyOn(document, 'hidden', 'get').mockReturnValue(true)
    document.dispatchEvent(new Event('visibilitychange'))
    expect(await still()).toBe(true)
  })
})
