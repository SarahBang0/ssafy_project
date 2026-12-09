// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { h } from 'vue'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { undoGiveUp } from '@/api/plans'
import { getWatches, unwatchBid } from '@/api/watches'
import WatchCard from '@/components/watch/WatchCard.vue'
import { hold, stubVisualViewport } from '@/components/watch/__tests__/watchTestHelpers'
import WatchListView from '@/views/WatchListView.vue'

// FR-PLAN-01.12 내 찜 화면 연결: 「포기 되돌리기」·「보드에서 보기」 (docs/requirements/PLAN.md 01.12)
// 마운트·라우터·목은 WatchListView.actions.spec.js와 같은 방식이다. getWatches는 한 번 응답하고, undoGiveUp은 테스트가 정한다.
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  unwatchBid: vi.fn(),
  unwatchPreSpec: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))
vi.mock('@/api/plans', () => ({
  undoGiveUp: vi.fn(),
}))

const GAVE_UP_AT = '2026-12-01T09:00:00+09:00'

const bidNo = (n) => `R26BK${String(n).padStart(8, '0')}`

function watchItem(n, overrides = {}) {
  const closeAt = '2026-12-05T17:00:00+09:00'
  return {
    watchId: n,
    targetType: 'BID',
    bid: {
      bidNoticeNo: bidNo(n),
      bidNoticeOrd: '000',
      title: `찜한 공고 ${n}`,
      demandAgencyName: '○○광역시 ○○구',
      estimatedPrice: 120000000,
      budgetAmount: null,
      closeAt,
      noticeKind: '등록공고',
      isNegotiation: false,
      watched: true,
    },
    preSpec: null,
    memo: null,
    stage: 'NOTICE',
    gaveUpAt: null,
    closeAt,
    closed: false,
    canceled: false,
    fromPreSpec: false,
    ...overrides,
  }
}

// 1번 카드 포기(단계 PREP), 2번 카드 포기 안 함(메모 있음), 3번 카드 포기(단계 NOTICE)
function body() {
  return {
    items: [
      watchItem(1, { gaveUpAt: GAVE_UP_AT, stage: 'PREP' }),
      watchItem(2, { memo: '둘째 메모' }),
      watchItem(3, { gaveUpAt: GAVE_UP_AT, stage: 'NOTICE', memo: '셋째 메모' }),
    ],
    page: 1,
    size: 20,
    totalCount: 3,
    collectedAt: '2026-12-03T10:00:00+09:00',
  }
}

let router
let wrapper
let pendingNavigations = 0

function createTestRouter() {
  const blank = { render: () => null }
  const testRouter = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: blank },
      { path: '/plans', name: 'plans', component: blank },
      { path: '/bids/:bidNo', name: 'bid-detail', component: blank },
      { path: '/watches', name: 'watches', component: WatchListView },
    ],
  })
  pendingNavigations = 0
  testRouter.beforeEach(() => {
    pendingNavigations += 1
  })
  testRouter.afterEach(() => {
    pendingNavigations -= 1
  })
  return testRouter
}

async function settle() {
  await flushPromises()
  await vi.waitFor(() => expect(pendingNavigations).toBe(0))
  await flushPromises()
}

async function mountList() {
  router = createTestRouter()
  await router.push('/')
  await router.push('/watches')
  await router.isReady()
  wrapper = mount(
    { render: () => h(RouterView) },
    { attachTo: document.body, global: { plugins: [router], stubs: { transition: false } } },
  )
  await settle()
}

beforeEach(() => {
  stubVisualViewport()
  vi.resetAllMocks()
  vi.mocked(getWatches).mockResolvedValue(body())
  vi.mocked(undoGiveUp).mockResolvedValue({ watchId: 1, stage: 'PREP', gaveUpAt: null })
  vi.mocked(unwatchBid).mockResolvedValue(null)
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
})

const apiError = (status) => new ApiError({ code: 'X', message: 'x', status })

const cards = () => wrapper.findAllComponents(WatchCard)
const buttonIn = (card, text) => card.findAll('button, a').find((b) => b.text().includes(text))
const undoButton = (index) => buttonIn(cards()[index], '포기 되돌리기')
const chipTexts = (index) =>
  cards()
    [index].findAll('[data-testid="watch-chip"]')
    .map((c) => c.text())
const press = async (button) => {
  await button.trigger('click')
  await flushPromises()
}

describe('WatchListView 포기 되돌리기·보드에서 보기 (FR-PLAN-01.12)', () => {
  it('[1] 포기한 카드에만 「포기 되돌리기」가 있고, 누르면 확인 없이 undoGiveUp(watchId)를 한 번 부른다', async () => {
    await mountList()

    expect(undoButton(1)).toBeUndefined()
    await press(undoButton(0))

    expect(undoGiveUp).toHaveBeenCalledTimes(1)
    expect(undoGiveUp).toHaveBeenCalledWith(1)
    expect(document.body.querySelector('[role="dialog"].v-overlay--active')).toBeNull()
  })

  // FR-MYPAGE-01.14 (디자이너 검수 2차): 단계 칩은 왼쪽 칸(watch-stage)으로 옮겼고, 줄마다 있던 「보드에서 보기」는 빠졌다
  it('[2] 성공하면 그 카드만 바뀐다: 포기 칩이 사라지고 「보드: 단계」 칩이 생기고 되돌리기 버튼이 사라진다', async () => {
    vi.mocked(undoGiveUp).mockResolvedValue({ watchId: 1, stage: 'BID', gaveUpAt: null })
    await mountList()
    expect(chipTexts(0)).toEqual(['포기', '보드에서 빠짐'])
    expect(cards()[0].find('[data-testid="watch-stage"]').exists()).toBe(false)

    await press(undoButton(0))

    expect(chipTexts(0)).toEqual([])
    expect(cards()[0].find('[data-testid="watch-stage"]').text()).toBe('보드: 투찰')
    expect(undoButton(0)).toBeUndefined()
    expect(buttonIn(cards()[0], '보드에서 보기')).toBeUndefined()
  })

  it('[2] 성공해도 목록을 다시 부르지 않고 다른 카드·메모·순서는 그대로다', async () => {
    await mountList()

    await press(undoButton(0))

    expect(getWatches).toHaveBeenCalledTimes(1)
    expect(cards().map((c) => c.find('h3').text())).toEqual([
      '찜한 공고 1',
      '찜한 공고 2',
      '찜한 공고 3',
    ])
    expect(chipTexts(2)).toEqual(['포기', '보드에서 빠짐'])
    expect(cards()[2].text()).toContain('메모: 셋째 메모')
    expect(cards()[1].text()).toContain('메모: 둘째 메모')
    expect(undoButton(2)).toBeTruthy()
  })

  it.each([
    { name: '404', status: 404, message: '찾을 수 없는 찜입니다' },
    { name: '500', status: 500, message: '되돌리지 못했습니다' },
  ])(
    '[3] $name 실패면 그 카드 버튼 옆에 문구가 보이고 칩·버튼은 그대로다',
    async ({ status, message }) => {
      vi.mocked(undoGiveUp).mockRejectedValue(apiError(status))
      await mountList()

      await press(undoButton(0))

      const alert = cards()[0].find('[role="alert"]')
      expect(alert.text()).toBe(message)
      expect(alert.classes()).toEqual(expect.arrayContaining(['text-caption', 'text-error']))
      expect(chipTexts(0)).toEqual(['포기', '보드에서 빠짐'])
      expect(undoButton(0)).toBeTruthy()
      expect(cards()[2].find('[role="alert"]').exists()).toBe(false)
      expect(getWatches).toHaveBeenCalledTimes(1)
    },
  )

  it('[4] 요청 중에는 그 카드 버튼이 loading이고 다시 눌러도 요청은 한 번이며, 다른 카드 버튼은 그대로다', async () => {
    const request = hold(vi.mocked(undoGiveUp))
    await mountList()

    await press(undoButton(0))
    await press(undoButton(0))

    expect(undoGiveUp).toHaveBeenCalledTimes(1)
    expect(undoButton(0).classes()).toContain('v-btn--loading')
    expect(undoButton(2).classes()).not.toContain('v-btn--loading')
    request.resolve({ watchId: 1, stage: 'PREP', gaveUpAt: null })
    await flushPromises()
  })

  it('[4] 실패한 뒤 다시 누르면 옛 실패 문구가 지워지고, 다시 실패하면 새로 보인다', async () => {
    vi.mocked(undoGiveUp).mockRejectedValueOnce(apiError(500))
    await mountList()
    await press(undoButton(0))
    expect(cards()[0].find('[role="alert"]').exists()).toBe(true)

    const request = hold(vi.mocked(undoGiveUp))
    await press(undoButton(0))
    expect(cards()[0].find('[role="alert"]').exists()).toBe(false)

    request.reject(apiError(404))
    await flushPromises()
    expect(cards()[0].find('[role="alert"]').text()).toBe('찾을 수 없는 찜입니다')
  })

  // FR-MYPAGE-01.14 (디자이너 검수 2차): 줄마다 있던 보조 버튼 대신 목록 위 작은 글자 링크 하나로 바뀌었다. 가는 곳(/plans, 쿼리 없음)은 같다
  it('[5] 목록 위 「보드에서 보기 →」 링크 하나를 누르면 /plans로 간다 (쿼리 없음)', async () => {
    await mountList()

    expect(buttonIn(cards()[1], '보드에서 보기')).toBeUndefined()
    const link = wrapper.find('[data-testid="watch-board-link"]')
    expect(link.text()).toBe('보드에서 보기 →')
    expect(link.attributes('href')).toBe('/plans')

    await link.trigger('click')

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/plans'))
  })

  it('[6] 포기한 카드의 「찜 해제」도 확인 창을 거쳐 해제된다', async () => {
    await mountList()

    await press(buttonIn(cards()[0], '찜 해제'))
    await vi.waitFor(() =>
      expect(document.body.querySelector('[role="dialog"].v-overlay--active')).not.toBeNull(),
    )
    await flushPromises()
    const confirm = [
      ...document.body.querySelectorAll('[role="dialog"].v-overlay--active button'),
    ].find((b) => b.textContent.trim() === '해제')
    confirm.click()
    await flushPromises()

    expect(unwatchBid).toHaveBeenCalledWith(bidNo(1))
    await vi.waitFor(() => expect(getWatches).toHaveBeenCalledTimes(2))
  })
})
