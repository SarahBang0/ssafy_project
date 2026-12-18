// FR-USER-02.11 (디자인 시안 v2): 빈 · 오류 안내 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { defineComponent, h } from 'vue'
import { createMemoryHistory, createRouter, RouterView } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getHome } from '@/api/home'
import HomeView from '@/views/HomeView.vue'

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

  // FR-BID-01.60 (요구사항 변경, 6차 지시 S26): 전에는 점 표시(nav 「홈 구역」)가 없다고 기대했다. 되살리되 data-snap-label(멈춤 표시)은 그대로 없다
  it('오른쪽 세로 구역 점 표시(nav 「홈 구역」)가 비로그인 구역 넷을 차례로 가리키고, data-snap-label은 없다', async () => {
    vi.mocked(getHome).mockResolvedValue(homeData())
    const w = await mountHome()

    expect(w.find('nav[aria-label="홈 구역"]').exists()).toBe(true)
    expect(w.findAll('.home-dots__btn').map((b) => b.attributes('aria-label'))).toEqual([
      '첫 화면 구역으로 이동',
      '마감 임박 구역으로 이동',
      '오늘 올라온 공고 구역으로 이동',
      '서비스 소개 구역으로 이동',
    ])
    expect(w.find('[data-snap-label]').exists()).toBe(false)
  })

  it('휠 · 키 · 터치를 가로채지 않는다: 홈이 window · document에 wheel · keydown · touch 이벤트를 걸지 않는다', async () => {
    const watched = ['wheel', 'mousewheel', 'keydown', 'touchstart', 'touchmove', 'touchend']
    const onWindow = vi.spyOn(window, 'addEventListener')
    const onDocument = vi.spyOn(document, 'addEventListener')
    vi.mocked(getHome).mockResolvedValue(homeData())
    await mountHome()

    const added = [...onWindow.mock.calls, ...onDocument.mock.calls].map(([type]) => type)
    expect(added.filter((type) => watched.includes(type))).toEqual([])
    onWindow.mockRestore()
    onDocument.mockRestore()
  })
})

// FR-BID-01.59 바꿈 (7차 지시 12/18, D-112): 첫 화면 걸림을 빼고 홈 전체가 자유 스크롤이다.
// 지은 #1659 변경 요청 1 · 2를 큰 화면(폭 960 · 높이 700 이상 조건이 맞는 matchMedia)에서 재현해, 걸림을 빼면 함께 없어지는지 본다
describe('홈 전체 자유 스크롤: 지은 #1659 변경 요청 재현 (FR-BID-01.59)', () => {
  beforeEach(() => {
    vi.stubGlobal(
      'matchMedia',
      vi.fn((query) => ({
        // 큰 화면 · 동작 줄이기 아님 (no-preference 조건 글자에도 「reduce」가 들어 있어 「: reduce」로 가른다)
        matches: !query.includes(': reduce'),
        media: query,
        addEventListener() {},
        removeEventListener() {},
        addListener() {},
        removeListener() {},
      })),
    )
    Object.defineProperty(window, 'innerHeight', { configurable: true, value: 730 })
    window.scrollTo = vi.fn()
  })
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  const fire = (target, type, init, touches) => {
    const event =
      type === 'wheel'
        ? new WheelEvent('wheel', { cancelable: true, bubbles: true, ...init })
        : new Event(type, { cancelable: true, bubbles: true })
    if (touches) event.touches = touches
    target.dispatchEvent(event)
    return event.defaultPrevented
  }

  it('[요청 1] 첫 화면이 화면보다 157px 길어도 휠 4px은 막지 않고 다른 자리로 옮기지 않는다', async () => {
    vi.mocked(getHome).mockResolvedValue(homeData())
    const w = await mountHome()
    // 1536×730에서 잰 값: 첫 화면 아래 끝이 화면 아래로 157px 잘린다
    w.find('.home-hero').element.getBoundingClientRect = () => ({
      top: 72,
      bottom: 887,
      height: 815,
    })

    expect(fire(window, 'wheel', { deltaY: 4 })).toBe(false)
    expect(fire(window, 'wheel', { deltaY: 40 })).toBe(false)
    expect(window.scrollTo).not.toHaveBeenCalled()
  })

  it('[요청 2] 진행 막대(slider)를 옆으로 끌며 손가락이 위로 12px 올라가도 페이지를 옮기지 않는다', async () => {
    vi.mocked(getHome).mockResolvedValue(homeData())
    const w = await mountHome()
    // 첫 화면이 「화면 높이 − 헤더」로 화면 안에 딱 들어오는 보통 경우
    w.find('.home-hero').element.getBoundingClientRect = () => ({
      top: 72,
      bottom: 730,
      height: 658,
    })
    const slider = w.find('[role="slider"]').element

    fire(slider, 'touchstart', {}, [{ clientX: 600, clientY: 500 }])
    expect(fire(slider, 'touchmove', {}, [{ clientX: 655, clientY: 494 }])).toBe(false)
    expect(fire(slider, 'touchmove', {}, [{ clientX: 710, clientY: 488 }])).toBe(false)
    fire(slider, 'touchend', {}, [])
    expect(window.scrollTo).not.toHaveBeenCalled()
  })
})
