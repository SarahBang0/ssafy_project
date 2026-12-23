import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { h } from 'vue'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import { getBoard } from '@/api/plans'
import { getWatches } from '@/api/watches'
import ListPagination from '@/components/ListPagination.vue'
import WatchCard from '@/components/watch/WatchCard.vue'
import { stubVisualViewport } from '@/components/watch/__tests__/watchTestHelpers'
import WatchListView from '@/views/WatchListView.vue'

// FR-MYPAGE-01.22 (3차 시안 Z12) 단계 거르기. 서버에는 단계 거르기가 없어 단계를 고르면 1쪽 size=100으로 받아 화면에서 거른다 (수용 기준 7).
// 마운트·라우터·목은 WatchListView.tabs.spec.js와 같다.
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

// 1 공고 · 2 준비 · 3 준비 · 4 투찰. totalCount는 시험마다 바꾼다
function list(overrides = {}) {
  return {
    items: [
      watchItem(1, { stage: 'NOTICE' }),
      watchItem(2, { stage: 'PREP' }),
      watchItem(3, { stage: 'PREP' }),
      watchItem(4, { stage: 'BID' }),
    ],
    page: 1,
    size: 8,
    totalCount: 4,
    counts: { all: 4, active: 4, closed: 0, stopped: 0 },
    collectedAt: '2026-12-03T10:00:00+09:00',
    ...overrides,
  }
}

const BOARD = { items: [], collectedAt: '2026-12-03T10:00:00+09:00' }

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

async function mountAt(path) {
  router = createTestRouter()
  await router.push('/')
  await router.push(path)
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
const lastCall = () => vi.mocked(getWatches).mock.calls.at(-1)[0]
const query = () => router.currentRoute.value.query
const selectOf = (key) => wrapper.find(`[data-testid="watch-${key}-select"]`)
async function pick(key, label) {
  await selectOf(key).get('.ui-select__field').trigger('click')
  await selectOf(key)
    .findAll('[role="option"]')
    .find((option) => option.text() === label)
    .trigger('click')
  await settle()
}
const note = () => wrapper.find('[data-testid="watch-stage-limit-note"]')

describe('FR-MYPAGE-01.22 단계 거르기 (수용 기준 6 · 7)', () => {
  it('[7] 「단계」를 고르면 지금 상태 조건으로 1쪽 size=100을 받고 그 단계 카드만 그리며 쪽 넘김은 숨긴다. 주소에 ?stage=가 남는다', async () => {
    vi.mocked(getWatches).mockResolvedValue(list({ totalCount: 40 }))
    await mountAt('/watches?status=ACTIVE&page=2')
    expect(lastCall()).toEqual({ page: 2, size: 8, sort: 'closeAt', status: 'ACTIVE' })
    expect(wrapper.findComponent(ListPagination).exists()).toBe(true)

    await pick('stage', '준비')

    expect(lastCall()).toEqual({
      page: 1,
      size: 100,
      sort: 'closeAt',
      status: 'ACTIVE',
    })
    expect(query()).toEqual({ status: 'ACTIVE', stage: 'PREP', page: '1' })
    expect(titles()).toEqual(['찜한 공고 2', '찜한 공고 3'])
    expect(selectOf('stage').get('.ui-select__field').text()).toBe('단계준비')
    expect(wrapper.findComponent(ListPagination).exists()).toBe(false)
  })

  it('[7] 받은 전체 건수가 100을 넘을 때만 「앞 100건 안에서 거른 결과입니다」를 보인다', async () => {
    vi.mocked(getWatches).mockResolvedValue(list({ totalCount: 101 }))
    await mountAt('/watches?stage=PREP')
    expect(note().text()).toBe('앞 100건 안에서 거른 결과입니다')

    wrapper.unmount()
    vi.mocked(getWatches).mockResolvedValue(list({ totalCount: 100 }))
    await mountAt('/watches?stage=PREP')
    expect(note().exists()).toBe(false)
    expect(titles()).toHaveLength(2)
  })

  it('[7] 고른 단계의 카드가 없으면 「이 단계의 찜한 공고가 없습니다」, 탭 줄과 드롭다운은 그대로 둔다', async () => {
    await mountAt('/watches?stage=RESULT')

    expect(wrapper.get('[data-testid="watch-filtered-empty"]').text()).toBe(
      '이 단계의 찜한 공고가 없습니다',
    )
    expect(titles()).toEqual([])
    expect(selectOf('stage').exists()).toBe(true)
    expect(wrapper.find('[data-testid="watch-tab-all"]').exists()).toBe(true)
  })

  it('[7] 「전체」로 돌아오면 stage 없이 8개씩 쪽 넘김으로, 거르기를 바꾸면 1쪽으로 간다', async () => {
    vi.mocked(getWatches).mockResolvedValue(list({ totalCount: 40 }))
    await mountAt('/watches?stage=BID')
    expect(lastCall()).toMatchObject({ page: 1, size: 100 })

    await pick('stage', '전체')
    expect(lastCall()).toEqual({ page: 1, size: 8, sort: 'closeAt' })
    expect(query()).toEqual({ page: '1' })
    expect(titles()).toHaveLength(4)

    await pick('stage', '투찰')
    // FR-MYPAGE-01.35: 종류 드롭다운 대신 「사전규격」 탭
    await wrapper.get('[data-testid="watch-tab-preSpec"]').trigger('click')
    await settle()
    expect(lastCall()).toEqual({ page: 1, size: 100, sort: 'closeAt', type: 'PRE_SPEC' })
    expect(query()).toEqual({ type: 'PRE_SPEC', stage: 'BID', page: '1' })
  })

  it('[6] 주소의 stage 글자가 다르면 거르지 않는다 (전체)', async () => {
    await mountAt('/watches?stage=bid')

    expect(lastCall()).toEqual({ page: 1, size: 8, sort: 'closeAt' })
    expect(selectOf('stage').get('.ui-select__field').text()).toBe('단계전체')
  })
})
