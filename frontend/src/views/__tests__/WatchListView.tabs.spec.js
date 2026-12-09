import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { h } from 'vue'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import { getBoard } from '@/api/plans'
import { getWatches } from '@/api/watches'
import WatchCard from '@/components/watch/WatchCard.vue'
import { stubVisualViewport } from '@/components/watch/__tests__/watchTestHelpers'
import WatchListView from '@/views/WatchListView.vue'

// FR-MYPAGE-01.14 (디자이너 검수 2차, 시안 377:5813): 상태 탭 · 단계 범례 · 체크리스트 막대 · 보드 링크.
// 마운트·라우터·목은 WatchListView.giveUp.spec.js와 같다. 보드(getBoard)는 체크리스트 막대와 탭 건수에 쓴다.
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  unwatchBid: vi.fn(),
  unwatchPreSpec: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))
vi.mock('@/api/plans', () => ({
  getBoard: vi.fn(),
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

// 1 진행 중 · 2 마감 지남 · 3 취소 · 4 포기(마감 지남이기도 함) · 5 진행 중. 서버 전체 5건이 한 쪽에 다 있다
function list(overrides = {}) {
  return {
    items: [
      watchItem(1, { stage: 'PREP' }),
      watchItem(2, { closed: true }),
      watchItem(3, { canceled: true }),
      watchItem(4, { gaveUpAt: GAVE_UP_AT, closed: true }),
      watchItem(5),
    ],
    page: 1,
    size: 20,
    totalCount: 5,
    collectedAt: '2026-12-03T10:00:00+09:00',
    ...overrides,
  }
}

// 보드: 포기한 4번은 없다
const card = (watchId, over = {}) => ({
  watchId,
  stage: 'NOTICE',
  closed: false,
  canceled: false,
  checklistDone: 0,
  checklistTotal: 4,
  ...over,
})
const BOARD = {
  items: [
    card(1, { stage: 'PREP', checklistDone: 2 }),
    card(2, { closed: true, checklistDone: 4 }),
    card(3, { canceled: true }),
    card(5),
  ],
  collectedAt: '2026-12-03T10:00:00+09:00',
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
  vi.mocked(getWatches).mockResolvedValue(list())
  vi.mocked(getBoard).mockResolvedValue(BOARD)
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
})

const titles = () => wrapper.findAllComponents(WatchCard).map((c) => c.find('h3').text())
const tab = (key) => wrapper.find(`[data-testid="watch-tab-${key}"]`)
const choose = async (key) => {
  await tab(key).trigger('click')
  await flushPromises()
}

// FR-MYPAGE-01.16 4번(디자이너 3차 정리): 「포기」 · 「취소」 탭을 「포기 · 취소」 하나로 합쳐 탭 목록 · 건수(포기 1 + 취소 1) ·
// 거르기 기대값을 그 탭으로 옮겼다. 포기한 줄과 취소된 줄이 둘 다 보이는지는 그대로 확인한다.
describe('FR-MYPAGE-01.14 찜한 공고 상태 탭', () => {
  it('탭 4개(전체 · 진행 중 · 마감 지남 · 포기 · 취소)에 건수: 전체는 totalCount, 나머지는 보드로 센다', async () => {
    await mountList()

    expect(
      wrapper.findAll('[data-testid^="watch-tab-"]').map((el) => el.attributes('data-testid')),
    ).toEqual(['watch-tab-all', 'watch-tab-active', 'watch-tab-closed', 'watch-tab-stopped'])
    expect(['all', 'active', 'closed', 'stopped'].map((k) => tab(k).text())).toEqual([
      '전체 5',
      '진행 중 2',
      '마감 지남 1',
      '포기 · 취소 2',
    ])
    expect(getBoard).toHaveBeenCalledTimes(1)
    expect(tab('all').attributes('aria-pressed')).toBe('true')
  })

  it.each([
    ['active', ['찜한 공고 1', '찜한 공고 5']],
    ['closed', ['찜한 공고 2']],
    ['stopped', ['찜한 공고 3', '찜한 공고 4']],
  ])(
    '「%s」 탭은 서버 값(gaveUpAt · canceled > closed)으로 지금 쪽을 거른다',
    async (key, expected) => {
      await mountList()

      await choose(key)

      expect(titles()).toEqual(expected)
      expect(tab(key).attributes('aria-pressed')).toBe('true')
      expect(getWatches).toHaveBeenCalledTimes(1) // 다시 부르지 않는다
    },
  )

  it('「전체」로 돌아오면 다 보인다', async () => {
    await mountList()
    await choose('closed')
    await choose('all')

    expect(titles()).toHaveLength(5)
  })

  it('보드를 못 받으면 전체만 건수가 있고 탭 거르기는 그대로 된다', async () => {
    vi.mocked(getBoard).mockRejectedValue(new Error('x'))
    await mountList()

    expect(tab('all').text()).toBe('전체 5')
    expect(tab('active').text()).toBe('진행 중')
    await choose('stopped')
    expect(titles()).toEqual(['찜한 공고 3', '찜한 공고 4'])
  })

  it('쪽이 여럿이면 거를 때 「지금 쪽 안에서 거른 결과입니다」를 알린다', async () => {
    vi.mocked(getWatches).mockResolvedValue(list({ totalCount: 25 }))
    await mountList()
    expect(wrapper.find('[data-testid="watch-filter-note"]').exists()).toBe(false)

    await choose('active')

    expect(wrapper.find('[data-testid="watch-filter-note"]').text()).toBe(
      '지금 쪽 안에서 거른 결과입니다',
    )
  })

  it('거른 결과가 없으면 「이 쪽에 해당하는 찜이 없습니다」', async () => {
    vi.mocked(getWatches).mockResolvedValue(list({ items: [watchItem(1)], totalCount: 1 }))
    vi.mocked(getBoard).mockResolvedValue({ items: [card(1)], collectedAt: null })
    await mountList()

    await choose('stopped')

    expect(titles()).toEqual([])
    expect(wrapper.text()).toContain('이 쪽에 해당하는 찜이 없습니다')
  })
})

describe('FR-MYPAGE-01.14 체크리스트 막대 · 단계 범례 · 보드 링크', () => {
  it('보드 카드의 checklistDone/Total을 watchId로 붙이고, 포기한 찜은 막대가 없다', async () => {
    await mountList()

    const cards = wrapper.findAllComponents(WatchCard)
    expect(cards[0].find('[data-testid="watch-checklist"]').text()).toContain('체크리스트 2/4')
    expect(cards[1].find('[data-testid="watch-checklist"]').text()).toContain('체크리스트 4/4')
    expect(cards[3].find('[data-testid="watch-checklist"]').exists()).toBe(false)
  })

  it('단계 범례는 보드 단계 5개를 순서대로 보인다', async () => {
    await mountList()

    const legend = wrapper.find('[data-testid="watch-stage-legend"]')
    expect(legend.findAll('.ui-chip').map((c) => c.text())).toEqual([
      '사전규격',
      '공고',
      '준비',
      '투찰',
      '결과',
    ])
  })
})
