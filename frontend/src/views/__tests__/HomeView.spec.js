// FR-USER-02.11 (디자인 시안 v2): 빈 · 오류 안내 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { defineComponent, h } from 'vue'
import { createMemoryHistory, createRouter, RouterView } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getHome } from '@/api/home'
import HomeView from '@/views/HomeView.vue'
import homeViewSource from '@/views/HomeView.vue?raw'

vi.mock('@/api/home')

// FR-BID-01.11 홈 API 연결. 07 홈 응답 모양의 목 데이터. getHome은 목이고 응답 시점은 테스트가 정한다.

const ERROR_TEXT = '공고를 불러오지 못했습니다'
const RETRY_TEXT = '다시 시도'
const PILL_TEXT = '12월 3일 10:00 기준 · 오늘 올라온 공고 48건'

function bid(n) {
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
  }
}

const bids = (from, count) => Array.from({ length: count }, (_, i) => bid(from + i))

function homeData({ closing = bids(1, 6), today = bids(101, 6), totalCount = 48 } = {}) {
  return {
    collectedAt: '2026-12-03T10:00:00+09:00',
    closingSoon: { totalCount: closing.length, items: closing },
    today: { totalCount, items: today },
  }
}

const EMPTY_DATA = {
  collectedAt: null,
  closingSoon: { totalCount: 0, items: [] },
  today: { totalCount: 0, items: [] },
}

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

const apiError = (code, status) => new ApiError({ code, message: '서버 메시지', status })

let router
let wrapper

beforeEach(async () => {
  vi.mocked(getHome).mockReset()
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: HomeView },
      { path: '/bids', component: { template: '<div />' } },
      { path: '/recommended', component: { template: '<div />' } },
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

// 라우터 이동으로 홈이 다시 만들어지는 것까지 보려고 RouterView로 감싸 마운트한다.
async function mountHome() {
  const Host = defineComponent({ render: () => h(RouterView) })
  wrapper = mount(Host, { global: { plugins: [router] }, attachTo: document.body })
  await flushPromises()
  return wrapper
}

const closing = (w) => w.find('.home-sections__closing')
const today = (w) => w.find('.home-sections__today')
const titlesIn = (section) => section.findAll('h3').map((h) => h.text())
// FR-BID-01.14 (디자인 시안 v2 F1): 비로그인 홈 아래 서비스 소개 세 칸에 h3가 생겨, 공고 카드 제목은 두 구역 안에서 센다
const cardTitles = (w) => w.find('.home-sections').findAll('h3')
const rangeTitles = (from, to) =>
  Array.from({ length: to - from + 1 }, (_, i) => `테스트 공고 ${from + i}`)
const retryButtons = (w) => w.findAll('button').filter((b) => b.text() === RETRY_TEXT)
const pill = (w) => {
  const chip = w.find('.v-chip')
  return chip.exists() ? chip.text() : null
}

describe('HomeView (FR-BID-01.11)', () => {
  it('[3] 들어오면 getHome을 한 번 부르고, 응답 전에는 스켈레톤, 응답 뒤에는 두 구역 카드와 알약이 보인다', async () => {
    const pending = deferred()
    vi.mocked(getHome).mockReturnValue(pending.promise)

    const w = await mountHome()

    expect(getHome).toHaveBeenCalledTimes(1)
    expect(w.findAll('.bid-card-skeleton')).toHaveLength(6)
    expect(cardTitles(w)).toHaveLength(0)
    expect(pill(w)).toBeNull()

    pending.resolve(homeData())
    await flushPromises()

    expect(getHome).toHaveBeenCalledTimes(1)
    expect(w.find('.bid-card-skeleton').exists()).toBe(false)
    expect(titlesIn(closing(w))).toEqual(rangeTitles(1, 6))
    expect(titlesIn(today(w))).toEqual(rangeTitles(101, 103))
    expect(pill(w)).toBe(PILL_TEXT)
  })

  it('[4] collectedAt이 null이고 두 구역이 0건이면 기준 시각 없이 「오늘 올라온 공고 0건」과 빈 구역 안내가 보인다', async () => {
    vi.mocked(getHome).mockResolvedValue(EMPTY_DATA)

    const w = await mountHome()

    expect(getHome).toHaveBeenCalledTimes(1)
    expect(pill(w)).toBe('오늘 올라온 공고 0건')
    expect(closing(w).text()).toContain('3일 안에 마감되는 공고가 없습니다')
    expect(today(w).text()).toContain('오늘 올라온 공고가 아직 없습니다')
    expect(cardTitles(w)).toHaveLength(0)
    expect(w.text()).not.toContain(ERROR_TEXT)
  })

  it.each([
    ['INTERNAL_ERROR(500)', apiError('INTERNAL_ERROR', 500)],
    ['NETWORK_ERROR', apiError('NETWORK_ERROR', undefined)],
  ])(
    '[5] %s로 실패하면 「공고를 불러오지 못했습니다」와 「다시 시도」가 보이고 알약은 없다',
    async (_name, err) => {
      vi.mocked(getHome).mockRejectedValue(err)

      const w = await mountHome()

      expect(getHome).toHaveBeenCalledTimes(1)
      for (const sec of [closing(w), today(w)]) {
        expect(sec.text()).toContain(ERROR_TEXT)
        expect(retryButtons(sec)).toHaveLength(1)
      }
      expect(pill(w)).toBeNull()
      expect(w.find('.bid-card-skeleton').exists()).toBe(false)
      expect(cardTitles(w)).toHaveLength(0)
    },
  )

  it('[6] 실패 뒤 「다시 시도」를 누르면 두 번째로 부르고, 부르는 동안 오류 안내가 그대로이며 버튼이 막히고, 성공하면 카드와 마감 임박 첫 쪽이 보인다', async () => {
    const second = deferred()
    vi.mocked(getHome)
      .mockRejectedValueOnce(apiError('INTERNAL_ERROR', 500))
      .mockReturnValueOnce(second.promise)
    const w = await mountHome()
    expect(getHome).toHaveBeenCalledTimes(1)

    await retryButtons(w)[0].trigger('click')
    await flushPromises()

    expect(getHome).toHaveBeenCalledTimes(2)
    expect(w.text()).toContain(ERROR_TEXT)
    const buttons = retryButtons(w)
    expect(buttons).toHaveLength(2)
    for (const b of buttons) expect(b.attributes('disabled')).toBeDefined()
    expect(w.find('.bid-card-skeleton').exists()).toBe(false)

    second.resolve(homeData())
    await flushPromises()

    expect(w.text()).not.toContain(ERROR_TEXT)
    expect(titlesIn(closing(w))).toEqual(rangeTitles(1, 6))
    // FR-BID-01.45: 「01 / 02」 쪽 글자 대신 선(slider)의 값 글자 (jsdom은 보이는 3장 → 6장이면 4칸)
    expect(closing(w).find('[role="slider"]').attributes('aria-valuetext')).toBe('1 / 4')
    expect(titlesIn(today(w))).toEqual(rangeTitles(101, 103))
    expect(pill(w)).toBe(PILL_TEXT)
  })

  it('[7] 다시 부르는 동안 「다시 시도」를 두 번 더 눌러도 getHome은 모두 2번이다', async () => {
    const second = deferred()
    vi.mocked(getHome)
      .mockRejectedValueOnce(apiError('INTERNAL_ERROR', 500))
      .mockReturnValueOnce(second.promise)
    const w = await mountHome()
    expect(getHome).toHaveBeenCalledTimes(1)

    await retryButtons(w)[0].trigger('click')
    await retryButtons(w)[0].trigger('click')
    await retryButtons(w)[1].trigger('click')
    await flushPromises()

    expect(getHome).toHaveBeenCalledTimes(2)
  })

  it('[8] 다시 시도도 실패하면 오류 안내가 남고 「다시 시도」가 다시 눌린다', async () => {
    const second = deferred()
    vi.mocked(getHome)
      .mockRejectedValueOnce(apiError('INTERNAL_ERROR', 500))
      .mockReturnValueOnce(second.promise)
    const w = await mountHome()
    expect(getHome).toHaveBeenCalledTimes(1)
    await retryButtons(w)[0].trigger('click')
    await flushPromises()
    expect(getHome).toHaveBeenCalledTimes(2)

    second.reject(apiError('NETWORK_ERROR', undefined))
    await flushPromises()

    expect(w.text()).toContain(ERROR_TEXT)
    const buttons = retryButtons(w)
    expect(buttons).toHaveLength(2)
    for (const b of buttons) expect(b.attributes('disabled')).toBeUndefined()
    expect(cardTitles(w)).toHaveLength(0)
    expect(pill(w)).toBeNull()
  })

  it('[9] 홈 → /bids → 홈으로 다시 들어오면 getHome을 다시 부른다 (캐시 없음)', async () => {
    vi.mocked(getHome).mockResolvedValue(homeData())
    await mountHome()
    expect(getHome).toHaveBeenCalledTimes(1)

    await router.push('/bids')
    await flushPromises()
    expect(getHome).toHaveBeenCalledTimes(1)

    await router.push('/')
    await flushPromises()

    expect(getHome).toHaveBeenCalledTimes(2)
  })
})

// FR-BID-01.53 (요구사항 변경, D-111): 전에는 FR-BID-01.16 「메인이 열린 동안만 html에 home-snap-root가 붙고 구역 4개에 home-snap」을 기대했다.
// 이제 한 구역씩 넘기지 않으므로 html에 넘김 클래스가 붙지 않고 구역에도 home-snap이 없다. 구역 4개(히어로 · 마감 임박 · 오늘 · 소개)는 그대로 있다
describe('홈 자유 스크롤 (FR-BID-01.53)', () => {
  it('홈에서도 html에 home-snap-root가 붙지 않고, 비로그인 구역 4개 모두 home-snap이 없다', async () => {
    vi.mocked(getHome).mockResolvedValue(homeData())
    const w = await mountHome()

    expect(document.documentElement.classList.contains('home-snap-root')).toBe(false)
    expect(w.findAll('.home-snap')).toHaveLength(0)
    for (const section of [w.find('.home-hero'), closing(w), today(w), w.find('.home-intro')]) {
      expect(section.exists()).toBe(true)
      expect(section.classes()).not.toContain('home-snap')
    }

    await router.push('/bids')
    await flushPromises()
    expect(document.documentElement.classList.contains('home-snap-root')).toBe(false)
  })

  it('오른쪽 세로 구역 점 표시(nav 「홈 구역」)가 없고, 구역에 data-snap-label이 없다', async () => {
    vi.mocked(getHome).mockResolvedValue(homeData())
    const w = await mountHome()

    expect(w.find('[data-testid="home-progress"]').exists()).toBe(false)
    expect(w.find('nav[aria-label="홈 구역"]').exists()).toBe(false)
    expect(w.find('[data-snap-label]').exists()).toBe(false)
  })

  // FR-BID-01.59 (요구사항 변경, D-112 · D-111 보완): 전에는 「홈이 window · document에 wheel · keydown · touch 이벤트를 걸지 않는다」를 기대했다.
  // 이제 첫 화면 → 두 번째 구역 한 번 걸림 때문에 듣기는 하지만, 조건 밖(작은 화면 · 동작 줄이기 · matchMedia 없음)에서는 막지 않는다.
  // 걸림 동작 자체는 composables/__tests__/useHomeScroll.spec.js가 본다
  it('조건 밖에서는 휠 · 키 · 터치를 막지 않고, 홈은 첫 화면 걸림 · 구역 올라옴을 켠다', async () => {
    vi.mocked(getHome).mockResolvedValue(homeData())
    await mountHome()

    const fire = (event) => {
      window.dispatchEvent(event)
      return event.defaultPrevented
    }
    expect(fire(new WheelEvent('wheel', { deltaY: 4, cancelable: true }))).toBe(false)
    expect(fire(new KeyboardEvent('keydown', { key: 'ArrowDown', cancelable: true }))).toBe(false)
    expect(fire(new Event('touchmove', { cancelable: true }))).toBe(false)
    expect(homeViewSource).toMatch(/useHomeHeroSnap\(\)/)
    expect(homeViewSource).toMatch(/useHomeReveal\(\)/)
  })
})
