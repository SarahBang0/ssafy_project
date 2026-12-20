// FR-BID-01.63 (8차 지시 ② S29): 로그인 전 · 후 홈 둘 다 같은 숨김 규칙이 걸린다.
// 열 때 구역 위 끝이 화면 높이의 70%보다 위에 있는 구역만 숨기지 않는다. 그래서 화면 아래쪽에 걸친 둘째 구역
// (로그인 후 「우리 회사 맞춤 공고」, 로그인 전 「마감 임박」)도 숨겼다가 화면에 들어오면 떠오른다.
// jsdom은 레이아웃 · IntersectionObserver가 없어 구역 위치 · 관찰자를 흉내 낸다 (실제 모양은 1920 캡처로 본다)
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getHome } from '@/api/home'
import { useAuthStore } from '@/stores/auth'
import HomeView from '@/views/HomeView.vue'

vi.mock('@/api/plans', () => ({ getBoard: vi.fn(() => Promise.reject(new Error('mock'))) }))
vi.mock('@/api/recommended', () => ({
  getRecommendedBids: vi.fn(() => Promise.reject(new Error('mock'))),
}))
vi.mock('@/api/watches', async (importOriginal) => ({
  ...(await importOriginal()),
  getWatches: vi.fn(() => Promise.reject(new Error('mock'))),
}))
vi.mock('@/api/home')

const HOME = {
  collectedAt: '2026-12-08T10:00:00+09:00',
  closingSoon: { totalCount: 0, items: [] },
  today: { totalCount: 5, items: [] },
}
const VIEWPORT_H = 1000
// 첫 화면 아래 구역 (useHomeReveal이 보는 것)
const SECTIONS = '.home-matched, .home-sections__band, .home-intro'

const PERSONAS = [
  { name: '로그인 후', loggedIn: true, second: '.home-matched', label: '우리 회사 맞춤 공고' },
  { name: '로그인 전', loggedIn: false, second: '.home-sections__closing', label: '마감 임박' },
]

let wrapper
let observed
let callback
let secondTop
const realRect = Element.prototype.getBoundingClientRect

beforeEach(() => {
  vi.mocked(getHome).mockReset().mockResolvedValue(HOME)
  observed = []
  // 로그인 후 홈은 3D 그림(HomeHeroVisual)도 관찰자를 만든다. 떠오르기 관찰자(rootMargin이 있는 것)의 것만 잡는다
  window.IntersectionObserver = class {
    constructor(cb, opts) {
      this.reveal = Boolean(opts?.rootMargin)
      if (this.reveal) callback = cb
    }
    observe(el) {
      if (this.reveal) observed.push(el)
    }
    unobserve(el) {
      observed = observed.filter((x) => x !== el)
    }
    disconnect() {
      observed = []
    }
  }
  Object.defineProperty(window, 'innerHeight', { configurable: true, value: VIEWPORT_H })
  window.matchMedia = vi.fn((query) => ({ matches: !query.includes(': reduce'), media: query }))
  // 첫 화면 아래 구역은 문서 차례대로 secondTop, +700, +1400 … 에 있다
  Element.prototype.getBoundingClientRect = function () {
    const list = [...document.querySelectorAll(SECTIONS)]
    const i = list.indexOf(this)
    const top = i < 0 ? 0 : secondTop + i * 700
    return { top, bottom: top + 600, left: 0, right: 1920, width: 1920, height: 600 }
  }
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  Element.prototype.getBoundingClientRect = realRect
  delete window.IntersectionObserver
  document.body.innerHTML = ''
})

async function mountHome({ loggedIn }) {
  if (loggedIn) useAuthStore().setLogin({ accessToken: 'a', member: { id: 1, name: '홍길동' } })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:pathMatch(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/')
  wrapper = mount(HomeView, { global: { plugins: [router] }, attachTo: document.body })
  await flushPromises()
  await flushPromises()
}

describe.each(PERSONAS)(
  '$name 홈 둘째 구역 떠오르기 (FR-BID-01.63)',
  ({ loggedIn, second, label }) => {
    it(`[1] 둘째 구역(${label})이 열 때 화면 아래 30% 안(위 끝 82%)에 걸쳐 있으면 숨겼다가 들어오면 나타난다`, async () => {
      secondTop = 820
      await mountHome({ loggedIn })

      const el = document.querySelector(second)
      expect(el).not.toBeNull()
      expect([...document.querySelectorAll(SECTIONS)][0]).toBe(el)
      expect(el.classList.contains('home-reveal')).toBe(true)
      expect(observed).toContain(el)

      callback([{ target: el, isIntersecting: true }])
      expect(el.classList.contains('home-reveal--in')).toBe(true)
    })

    it(`[2] 위 끝이 화면 높이 70%보다 위(69%)면 ${label}은 숨기지 않는다`, async () => {
      secondTop = 690
      await mountHome({ loggedIn })

      const el = document.querySelector(second)
      expect(el.classList.contains('home-reveal')).toBe(false)
      expect(observed).not.toContain(el)
    })
  },
)
