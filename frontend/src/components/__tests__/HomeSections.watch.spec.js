// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { unwatchBid, watchBid } from '@/api/watches'
import HomeSections from '@/components/HomeSections.vue'
import {
  confirmRemove,
  heartOf,
  hold,
  loginAs,
  messageOf,
  openLoginDialog,
  LOGIN_DIALOG_TITLE,
  stubVisualViewport,
  waitLoginDialogText,
} from '@/components/watch/__tests__/watchTestHelpers'

// FR-WATCH-01.7 홈 하트 연결 (docs/tdd/FR-WATCH-01/FR-WATCH-01.7.md 케이스 1~5·7·8·14).
// 찜 API 모듈은 목이고, 요청마다 손에 쥔 deferred를 돌려주고 테스트가 원하는 때 푼다.
// FR-BID-01.33: 오늘 구역 분야 카드의 분류 목록은 실패로 둔다 (오늘 3줄 그대로)
vi.mock('@/api/categories', () => ({
  getCategories: vi.fn(() => Promise.reject(new Error('mock'))),
}))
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

const bids = (from, count) => Array.from({ length: count }, (_, i) => bid(from + i))

function homeData({ closing = bids(1, 3), today = bids(101, 3) } = {}) {
  return {
    collectedAt: '2026-12-03T10:00:00+09:00',
    closingSoon: { totalCount: closing.length, items: closing },
    today: { totalCount: today.length, items: today },
  }
}

// 마감 임박 첫 카드(공고 1)와 오늘 올라온 첫 카드가 같은 공고인 홈
const sharedData = (overrides = {}) =>
  homeData({ closing: [bid(1, overrides), bid(2), bid(3)], today: [bid(1, overrides), bid(102)] })

const NO_1 = 'R26BK00000001'
const LABEL_OFF = '찜하기'
const LABEL_ON = '찜 해제'
const serverError = () =>
  new ApiError({ code: 'INTERNAL_ERROR', message: '서버 메시지', status: 500 })

let router
let wrapper

beforeEach(async () => {
  vi.resetAllMocks()
  stubVisualViewport()
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids', component: { template: '<div />' } },
      { path: '/bids/:bidNo', component: { template: '<div />' } },
      { path: '/login', component: { template: '<div />' } },
    ],
  })
  router.push('/')
  await router.isReady()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
})

function mountHome(data) {
  wrapper = mount(HomeSections, {
    props: { data, status: 'ready' },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  return wrapper
}

const closing = (w) => w.find('.home-sections__closing')
const today = (w) => w.find('.home-sections__today')
// FR-BID-01.14 (디자인 시안 v2 F1): 오늘 올라온 공고는 카드(BidCard) 대신 줄 목록(BidRow)이다. 하트 · 문구는 같다
const cardAt = (section, index = 0) => section.findAll('.bid-card, .bid-row')[index]
const labelOf = (card) => heartOf(card).attributes('aria-label')

async function press(card) {
  await heartOf(card).trigger('click')
  await flushPromises()
}

describe('FR-WATCH-01.7 HomeSections 하트 연결', () => {
  it('[1] 로그인 상태에서 하트를 누르면 watchBid가 그 공고번호로 한 번 불린다', async () => {
    loginAs()
    hold(watchBid)
    const w = mountHome(homeData())

    await press(cardAt(closing(w)))

    expect(watchBid).toHaveBeenCalledTimes(1)
    expect(watchBid).toHaveBeenCalledWith(NO_1)
    expect(unwatchBid).not.toHaveBeenCalled()
  })

  it('[1] 누른 카드의 하트가 채워지고 「찜 해제」로 바뀐다', async () => {
    loginAs()
    hold(watchBid)
    const w = mountHome(homeData())

    await press(cardAt(closing(w)))

    const heart = heartOf(cardAt(closing(w)))
    expect(heart.attributes('aria-label')).toBe(LABEL_ON)
    expect(heart.find('svg.lucide-heart[fill="currentColor"]').exists()).toBe(true)
    expect(heart.find('svg.lucide-heart[fill="none"]').exists()).toBe(false)
  })

  it('[1] 찜한 카드의 하트를 누르면 unwatchBid가 불리고 빈 하트「찜하기」로 바뀐다', async () => {
    loginAs()
    hold(unwatchBid)
    const w = mountHome(homeData({ closing: [bid(1, { watched: true }), bid(2), bid(3)] }))

    await press(cardAt(closing(w)))
    await confirmRemove()

    expect(unwatchBid).toHaveBeenCalledTimes(1)
    expect(unwatchBid).toHaveBeenCalledWith(NO_1)
    expect(watchBid).not.toHaveBeenCalled()
    expect(labelOf(cardAt(closing(w)))).toBe(LABEL_OFF)
  })

  it('[3] 서버가 watched true로 준 카드는 처음부터 찬 하트「찜 해제」로 그려진다', () => {
    const w = mountHome(homeData({ closing: [bid(1, { watched: true }), bid(2), bid(3)] }))

    expect(labelOf(cardAt(closing(w), 0))).toBe(LABEL_ON)
    expect(labelOf(cardAt(closing(w), 1))).toBe(LABEL_OFF)
  })

  it('[2] 같은 공고가 두 구역에 있으면 한쪽 하트를 눌렀을 때 다른 구역 카드도 채워진다', async () => {
    loginAs()
    hold(watchBid)
    const w = mountHome(sharedData())

    await press(cardAt(closing(w)))

    expect(labelOf(cardAt(closing(w)))).toBe(LABEL_ON)
    expect(labelOf(cardAt(today(w)))).toBe(LABEL_ON)
  })

  it('[2] 오늘 올라온 구역에서 눌러도 마감 임박 구역의 같은 공고가 같이 채워진다', async () => {
    loginAs()
    hold(watchBid)
    const w = mountHome(sharedData())
    await flushPromises() // 분야 목록(실패)을 받은 뒤 오늘 3줄 (01.33)

    await press(cardAt(today(w)))

    expect(labelOf(cardAt(closing(w)))).toBe(LABEL_ON)
    expect(labelOf(cardAt(today(w)))).toBe(LABEL_ON)
  })

  it('[2] 찜이 실패하면 두 구역 카드가 같이 빈 하트로 되돌아간다', async () => {
    loginAs()
    const request = hold(watchBid)
    const w = mountHome(sharedData())
    await press(cardAt(closing(w)))
    expect(labelOf(cardAt(today(w)))).toBe(LABEL_ON) // 요청 중에는 두 카드 모두 채워져 있다

    request.reject(serverError())
    await flushPromises()

    expect(labelOf(cardAt(closing(w)))).toBe(LABEL_OFF)
    expect(labelOf(cardAt(today(w)))).toBe(LABEL_OFF)
  })

  it('[2] 실패 문구는 누른 카드에만 보이고 같은 공고의 다른 구역 카드에는 없다', async () => {
    loginAs()
    const request = hold(watchBid)
    const w = mountHome(sharedData())
    await press(cardAt(closing(w)))

    request.reject(serverError())
    await flushPromises()

    expect(messageOf(cardAt(closing(w)))).toBe('찜하지 못했습니다')
    expect(messageOf(cardAt(today(w)))).toBe('')
  })

  it.each([
    ['찜 실패', '찜하지 못했습니다', {}, serverError()],
    ['해제 실패', '찜을 해제하지 못했습니다', { watched: true }, serverError()],
    [
      '404 BID_NOT_FOUND',
      '찾을 수 없는 공고입니다',
      {},
      new ApiError({ code: 'BID_NOT_FOUND', message: '서버 메시지', status: 404 }),
    ],
  ])('[4] %s이면 누른 카드 옆에 「%s」가 보인다', async (_name, expected, bidOverrides, error) => {
    loginAs()
    const request = hold(bidOverrides.watched ? unwatchBid : watchBid)
    const w = mountHome(homeData({ closing: [bid(1, bidOverrides), bid(2), bid(3)] }))
    await press(cardAt(closing(w)))
    if (bidOverrides.watched) await confirmRemove()

    request.reject(error)
    await flushPromises()

    expect(messageOf(cardAt(closing(w)))).toBe(expected)
  })

  it('[4] 문구는 다른 카드 옆에는 보이지 않는다', async () => {
    loginAs()
    const request = hold(watchBid)
    const w = mountHome(homeData())
    await press(cardAt(closing(w), 0))

    request.reject(serverError())
    await flushPromises()

    expect(messageOf(cardAt(closing(w), 1))).toBe('')
  })

  it('[4] 실패 문구가 보이는 하트를 다시 누르면 문구가 사라진다', async () => {
    loginAs()
    const first = hold(watchBid)
    const w = mountHome(homeData())
    await press(cardAt(closing(w)))
    first.reject(serverError())
    await flushPromises()
    hold(watchBid) // 다시 누른 요청은 끝나지 않은 채로 둔다

    await press(cardAt(closing(w)))

    expect(messageOf(cardAt(closing(w)))).toBe('')
  })

  it('[5] 비로그인이 하트를 누르면 찜 요청은 없고 하트도 그대로다', async () => {
    const w = mountHome(homeData())

    await press(cardAt(closing(w)))

    expect(watchBid).not.toHaveBeenCalled()
    expect(unwatchBid).not.toHaveBeenCalled()
    expect(labelOf(cardAt(closing(w)))).toBe(LABEL_OFF)
  })

  it('[5] 비로그인이 하트를 누르면 「로그인하면 찜할 수 있습니다」 창이 열린다', async () => {
    const w = mountHome(homeData())

    await press(cardAt(closing(w)))

    expect(await waitLoginDialogText()).toContain(LOGIN_DIALOG_TITLE)
  })

  it('[5] 로그인 상태에서 하트를 눌러도 로그인 창은 열리지 않는다', async () => {
    loginAs()
    hold(watchBid)
    const w = mountHome(homeData())

    await press(cardAt(closing(w)))

    expect(openLoginDialog()).toBeNull()
  })

  it('[7] 요청 중에는 누른 카드의 하트가 aria-busy="true"이고 끝나면 아니다', async () => {
    loginAs()
    const request = hold(watchBid)
    const w = mountHome(homeData())

    await press(cardAt(closing(w)))
    expect(heartOf(cardAt(closing(w))).attributes('aria-busy')).toBe('true')

    request.resolve({ watchId: 1, stage: 'NOTICE' })
    await flushPromises()

    expect(heartOf(cardAt(closing(w))).attributes('aria-busy')).not.toBe('true')
  })

  it('[8] 하트를 눌러도 라우터 이동이 없다 (하트는 제목 링크 안에 있지 않다)', async () => {
    loginAs()
    hold(watchBid)
    const w = mountHome(homeData())

    await press(cardAt(closing(w)))

    expect(router.currentRoute.value.fullPath).toBe('/')
    expect(heartOf(cardAt(closing(w))).element.closest('a')).toBeNull()
  })

  it('[14] 하트를 눌러도 목록은 retry·toggle-watch 이벤트를 올리지 않는다 (옛 「아무 일 없음」 중 이벤트 부분)', async () => {
    loginAs()
    hold(watchBid)
    const w = mountHome(homeData())

    await press(cardAt(closing(w)))

    expect(w.emitted('retry')).toBeUndefined()
    expect(w.emitted('toggle-watch')).toBeUndefined()
  })
})
