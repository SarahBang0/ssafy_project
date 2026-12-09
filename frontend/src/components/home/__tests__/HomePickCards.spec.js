import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import HomePickCards from '@/components/home/HomePickCards.vue'
import { useChatStore } from '@/stores/chat'

// FR-BID-01.21 (C2 · C3): 추천 공고 카드 6초 넘김 · 멈춤 · 막대 · 말풍선

const NOW = new Date('2026-12-09T10:00:00+09:00')
const BIDS = [1, 2, 3].map((n) => ({
  bidNoticeNo: `R26BK0000000${n}`,
  title: `맞춤 공고 ${n}`,
  demandAgencyName: '서울특별시교육청',
  estimatedPrice: 120000000,
  budgetAmount: null,
  closeAt: '2026-12-12T18:00:00+09:00',
}))

// 6초 + 찰떡 뜀(360ms) + 앞 카드가 밀려 나감(400ms)
const ONE_STEP = 6000 + 360 + 400

let wrapper

function setMotion(reduce) {
  window.matchMedia = vi.fn(() => ({
    matches: reduce,
    addEventListener() {},
    removeEventListener() {},
  }))
}

function mountCards(bids = BIDS) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:pathMatch(.*)*', component: { template: '<div />' } }],
  })
  wrapper = mount(HomePickCards, { props: { bids, now: NOW }, global: { plugins: [router] } })
  return wrapper
}

const frontTitle = (w) => w.find('article:not([aria-hidden]) .pick__title').text()
const count = (w) => w.find('[data-testid="home-pick-count"]').text()

beforeEach(() => {
  vi.useFakeTimers()
  setMotion(false)
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.useRealTimers()
  delete window.matchMedia
})

describe('HomePickCards 넘김 (FR-BID-01.21)', () => {
  it('처음엔 첫 카드가 앞이고 「01 / 03」이며, 6초 뒤 다음 카드가 앞으로 온다 (마지막 다음은 처음)', async () => {
    const w = mountCards()
    expect(frontTitle(w)).toBe('맞춤 공고 1')
    expect(count(w)).toBe('01 / 03')

    await vi.advanceTimersByTimeAsync(5900)
    expect(frontTitle(w)).toBe('맞춤 공고 1')

    await vi.advanceTimersByTimeAsync(ONE_STEP - 5900)
    expect(frontTitle(w)).toBe('맞춤 공고 2')
    expect(count(w)).toBe('02 / 03')

    await vi.advanceTimersByTimeAsync(ONE_STEP * 2)
    expect(frontTitle(w)).toBe('맞춤 공고 1')
  })

  it('마우스를 올리면 멈추고 내리면 다시 센다', async () => {
    const w = mountCards()

    await w.find('[data-testid="home-pick"]').trigger('mouseenter')
    await vi.advanceTimersByTimeAsync(ONE_STEP * 2)
    expect(frontTitle(w)).toBe('맞춤 공고 1')

    await w.find('[data-testid="home-pick"]').trigger('mouseleave')
    await vi.advanceTimersByTimeAsync(ONE_STEP)
    expect(frontTitle(w)).toBe('맞춤 공고 2')
  })

  it('움직임 줄이기면 자동 넘김 없이 첫 카드만 보이고, 버튼은 「재생」이다', async () => {
    setMotion(true)
    const w = mountCards()

    await vi.advanceTimersByTimeAsync(ONE_STEP * 3)

    expect(frontTitle(w)).toBe('맞춤 공고 1')
    expect(w.find('[data-testid="home-pick-toggle"]').attributes('aria-label')).toBe(
      '자동 넘김 재생',
    )
  })

  it('앞 카드 제목은 공고 상세 링크다 (뒤 카드에는 링크가 없다)', () => {
    const w = mountCards()

    expect(w.findAll('article a')).toHaveLength(1)
    expect(w.find('article a').attributes('href')).toBe('/bids/R26BK00000001')
  })

  it('일시정지 버튼을 누르면 aria-label이 바뀌고 자동 넘김이 멈춘다', async () => {
    const w = mountCards()
    const toggle = w.find('[data-testid="home-pick-toggle"]')
    expect(toggle.attributes('aria-label')).toBe('자동 넘김 멈춤')

    await toggle.trigger('click')
    expect(toggle.attributes('aria-label')).toBe('자동 넘김 재생')
    await vi.advanceTimersByTimeAsync(ONE_STEP * 2)
    expect(frontTitle(w)).toBe('맞춤 공고 1')

    await toggle.trigger('click')
    expect(toggle.attributes('aria-label')).toBe('자동 넘김 멈춤')
  })

  it('막대에서 방향키로 카드를 직접 넘긴다', async () => {
    const w = mountCards()

    await w.find('[role="slider"]').trigger('keydown', { key: 'ArrowRight' })

    expect(frontTitle(w)).toBe('맞춤 공고 2')
    expect(count(w)).toBe('02 / 03')
  })

  it('말풍선에는 → 가 없고, 누르면 지금 앞 카드 공고로 챗봇이 열린다', async () => {
    const w = mountCards()
    await vi.advanceTimersByTimeAsync(ONE_STEP)
    const ask = w.find('[data-testid="home-pick-ask"]')
    expect(ask.text()).not.toContain('→')

    await ask.trigger('click')

    const chat = useChatStore()
    expect(chat.open).toBe(true)
    expect(chat.target).toMatchObject({ type: 'BID', no: 'R26BK00000002' })
  })
})
