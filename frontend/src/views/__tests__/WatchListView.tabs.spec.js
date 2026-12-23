import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { h } from 'vue'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import { getBoard } from '@/api/plans'
import { getWatchCounts, getWatches, unwatchBid } from '@/api/watches'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import WatchCard from '@/components/watch/WatchCard.vue'
import WatchRemoveDialog from '@/components/watch/WatchRemoveDialog.vue'
import { stubVisualViewport } from '@/components/watch/__tests__/watchTestHelpers'
import WatchListView from '@/views/WatchListView.vue'

// FR-MYPAGE-01.14 (디자이너 검수 2차, 시안 377:5813): 상태 탭 · 단계 범례 · 체크리스트 막대 · 보드 링크.
// 마운트·라우터·목은 WatchListView.giveUp.spec.js와 같다. 보드(getBoard)는 체크리스트 막대에만 쓴다 (탭 건수는 FR-WATCH-03.10부터 counts).
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  getWatchCounts: vi.fn(),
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
  vi.mocked(getWatchCounts).mockImplementation(async ({ type } = {}) =>
    type ? { totalCount: 1 } : { totalCount: 5, counts: COUNTS },
  )
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
})

const titles = () => wrapper.findAllComponents(WatchCard).map((c) => c.find('h3').text())
const tab = (key) => wrapper.find(`[data-testid="watch-tab-${key}"]`)
const STATUS_KEYS = ['all', 'active', 'closed', 'stopped']
const choose = async (key) => {
  await tab(key).trigger('click')
  await flushPromises()
}

// FR-WATCH-03.10 (WATCH.md 03.10 수용 기준 1~4): 탭 · 종류는 서버가 거르고 건수는 응답 counts를 쓴다.
// 옛 FR-MYPAGE-01.14 탭 테스트(지금 쪽 안에서 거르기 · 보드로 건수 세기 · 「지금 쪽 안에서 거른 결과입니다」 ·
// 「이 쪽에 해당하는 찜이 없습니다」)는 그 방식을 03.10이 대신해 새 기준으로 바꿨다 (03.10 머리글 「대신한다」).
// 탭 4개 · 이름 · 「포기 · 취소」 한 탭은 그대로 확인한다.
// status · type 요청과 counts 응답은 서버 FR-WATCH-03.9(#1150) 실제 모양과 같다 (2026-12-09 확인).
const COUNTS = { all: 5, active: 2, closed: 1, stopped: 2 }
const lastCall = () => vi.mocked(getWatches).mock.calls.at(-1)[0]
const query = () => router.currentRoute.value.query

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

// FR-BID-02.25: 목록 한 쪽 8개로 고정해 요청에 size=8이 붙는다 (12/09 예진 지시 13-2)
describe('FR-WATCH-03.10 상태 탭 (서버 거르기)', () => {
  beforeEach(() => {
    vi.mocked(getWatches).mockResolvedValue(list({ counts: COUNTS }))
  })

  it('[2] 탭 4개(전체 · 진행 중 · 마감 지남 · 포기 · 취소)의 건수는 응답 counts', async () => {
    await mountList()
    expect(STATUS_KEYS.map((key) => tab(key).text())).toEqual([
      '전체 5',
      '진행 중 2',
      '마감 지남 1',
      '포기 · 취소 2',
    ])
    expect(tab('all').attributes('aria-pressed')).toBe('true')
  })

  it.each([
    ['active', 'ACTIVE'],
    ['closed', 'CLOSED'],
    ['stopped', 'STOPPED'],
  ])(
    '[1] 「%s」 탭 → getWatches({ status: %s, page: 1 }), 주소에 남고 응답 줄을 그대로 그린다',
    async (key, status) => {
      await mountList()
      // 서버가 거른 응답이라 화면은 다시 거르지 않는다 (마감 지남 줄이 섞여 와도 그대로 그린다)
      vi.mocked(getWatches).mockResolvedValue(
        list({
          items: [watchItem(1), watchItem(2, { closed: true })],
          totalCount: 2,
          counts: COUNTS,
        }),
      )
      await choose(key)
      await settle()
      expect(lastCall()).toEqual({ page: 1, size: 8, sort: 'closeAt', status })
      expect(query()).toEqual({ status, page: '1' })
      expect(titles()).toEqual(['찜한 공고 1', '찜한 공고 2'])
      expect(tab(key).attributes('aria-pressed')).toBe('true')
    },
  )

  it('[1] 2쪽을 보다 탭을 바꾸면 1쪽부터, 「전체」로 돌아오면 status 없이', async () => {
    await mountAt('/watches?page=2')
    expect(lastCall()).toEqual({ page: 2, size: 8, sort: 'closeAt' })
    await choose('closed')
    await settle()
    expect(lastCall()).toEqual({ page: 1, size: 8, sort: 'closeAt', status: 'CLOSED' })
    await choose('all')
    await settle()
    expect(lastCall()).toEqual({ page: 1, size: 8, sort: 'closeAt' })
    expect(query()).toEqual({ page: '1' })
  })

  it('[1] 「지금 쪽 안에서 거른 결과입니다」 안내는 없다', async () => {
    vi.mocked(getWatches).mockResolvedValue(
      list({ totalCount: 45, counts: { ...COUNTS, all: 45 } }),
    )
    await mountList()
    await choose('active')
    await settle()
    expect(wrapper.text()).not.toContain('지금 쪽 안에서')
    expect(wrapper.find('[data-testid="watch-filter-note"]').exists()).toBe(false)
  })

  it('[2] counts가 없으면 탭만 있고 건수는 없다 (보드로 세지 않는다)', async () => {
    vi.mocked(getWatches).mockResolvedValue(list())
    await mountList()
    expect(STATUS_KEYS.map((key) => tab(key).text())).toEqual([
      '전체',
      '진행 중',
      '마감 지남',
      '포기 · 취소',
    ])
  })

  it('[2] 찜을 해제해 다시 부르면 건수도 새 응답으로 바뀐다', async () => {
    vi.mocked(unwatchBid).mockResolvedValue(null)
    await mountList()
    vi.mocked(getWatches).mockResolvedValue(
      list({
        items: list().items.slice(1),
        totalCount: 4,
        counts: { all: 4, active: 1, closed: 1, stopped: 2 },
      }),
    )
    const first = wrapper.findAllComponents(WatchCard)[0]
    first.vm.$emit('unwatch', first.props('item'))
    await flushPromises()
    wrapper.findComponent(ConfirmDialog).vm.$emit('confirm')
    await settle()
    expect(tab('all').text()).toBe('전체 4')
    expect(tab('active').text()).toBe('진행 중 1')
  })

  it('[3] 고른 탭이 비면 「이 상태의 찜이 없습니다」, 탭은 그대로 둔다', async () => {
    await mountList()
    vi.mocked(getWatches).mockResolvedValue(
      list({ items: [], totalCount: 0, counts: { all: 5, active: 2, closed: 0, stopped: 3 } }),
    )
    await choose('closed')
    await settle()
    expect(wrapper.get('[data-testid="watch-filtered-empty"]').text()).toBe(
      '이 상태의 찜이 없습니다',
    )
    expect(wrapper.text()).not.toContain('아직 찜한 공고가 없습니다')
    expect(tab('closed').text()).toBe('마감 지남 0')
  })

  it('탭을 눌러 다시 부르는 동안에도 탭 줄은 남는다 (깜빡이지 않음)', async () => {
    await mountList()
    let resolve
    vi.mocked(getWatches).mockReturnValue(new Promise((r) => (resolve = r)))
    await choose('active')
    await settle() // 주소 이동까지만 끝낸다. 목록 응답은 아직 오지 않았다
    expect(wrapper.find('[role="status"]').text()).toContain('불러오는 중')
    expect(wrapper.find('[data-testid="watch-filters"]').exists()).toBe(true)
    expect(tab('active').attributes('aria-pressed')).toBe('true')
    resolve(list({ counts: COUNTS }))
    await settle()
    expect(wrapper.find('[data-testid="watch-filters"]').exists()).toBe(true)
  })

  it('목록을 못 받아도 탭 줄이 남아 다른 탭으로 바꿀 수 있다', async () => {
    await mountList()
    vi.mocked(getWatches).mockRejectedValueOnce(new Error('네트워크'))
    await choose('closed')
    await settle()
    expect(wrapper.text()).toContain('찜 목록을 불러오지 못했습니다')
    await choose('all')
    await settle()
    expect(lastCall()).toEqual({ page: 1, size: 8, sort: 'closeAt' })
    expect(titles().length).toBeGreaterThan(0)
  })

  it('[2] 「사전규격」을 눌러 목록 요청이 실패하면 그 탭의 건수만 비고 탭은 남는다 (PR #1160 리뷰, FR-MYPAGE-01.35로 바뀜)', async () => {
    await mountList()
    expect(tab('preSpec').text()).toBe('사전규격 1')
    vi.mocked(getWatches).mockRejectedValueOnce(new Error('네트워크'))
    await choose('preSpec')
    await settle()
    expect(wrapper.text()).toContain('찜 목록을 불러오지 못했습니다')
    expect(tab('preSpec').text()).toBe('사전규격')
    expect(tab('all').text()).toBe('전체 5')
  })

  it('주소의 탭 · 쪽으로 열고, 뒤로 가기하면 앞 조건으로 다시 부른다 (사전규격 탭, FR-MYPAGE-01.35로 바뀜)', async () => {
    const preSpecPage2 = { page: 2, size: 8, sort: 'closeAt', type: 'PRE_SPEC' }
    // 사전규격 탭은 상태로 거르지 않는다
    await mountAt('/watches?status=STOPPED&type=PRE_SPEC&page=2')
    expect(lastCall()).toEqual(preSpecPage2)
    expect(tab('preSpec').attributes('aria-pressed')).toBe('true')
    expect(tab('stopped').attributes('aria-pressed')).toBe('false')
    await choose('active')
    await settle()
    expect(lastCall()).toEqual({ page: 1, size: 8, sort: 'closeAt', status: 'ACTIVE' })
    expect(query()).toEqual({ status: 'ACTIVE', page: '1' })
    router.back()
    await settle()
    expect(lastCall()).toEqual(preSpecPage2)
    expect(tab('preSpec').attributes('aria-pressed')).toBe('true')
  })

  it.each([['?status=active'], ['?status=GAVE_UP'], ['?type=bid'], ['?type=ALL']])(
    '주소 %s처럼 글자가 다르면 거르지 않는다 (전체)',
    async (search) => {
      await mountAt(`/watches${search}`)
      expect(lastCall()).toEqual({ page: 1, size: 8, sort: 'closeAt' })
      expect(tab('all').attributes('aria-pressed')).toBe('true')
    },
  )
})

// FR-MYPAGE-01.35: 드롭다운 「종류」가 「사전규격」 탭으로 바뀌어 기대값을 고쳤다
describe('FR-MYPAGE-01.35 사전규격 탭 (전에는 종류 드롭다운)', () => {
  beforeEach(() => {
    vi.mocked(getWatches).mockResolvedValue(list({ counts: COUNTS }))
  })

  it('[7] 탭은 전체 · 사전규격 · 진행 중 · 마감 지남 · 포기 · 취소 순서이고 드롭다운은 「단계」 하나다', async () => {
    await mountList()
    const filters = wrapper.get('.watch-list__filters')
    expect(filters.findAll('.watch-list__tab').map((t) => t.text())).toEqual([
      '전체 5',
      '사전규격 1',
      '진행 중 2',
      '마감 지남 1',
      '포기 · 취소 2',
    ])
    expect(filters.findAll('.watch-list__select')).toHaveLength(1)
    expect(filters.find('[data-testid="watch-stage-select"]').exists()).toBe(true)
    expect(filters.element.lastElementChild.className).toContain('watch-list__selects')
  })

  it('[8] 「사전규격」 → 상태 없이 type=PRE_SPEC로 1쪽부터, 같은 탭을 다시 눌러도 1쪽으로 간다', async () => {
    await mountAt('/watches?status=ACTIVE&page=3')
    await choose('preSpec')
    await settle()
    expect(lastCall()).toEqual({ page: 1, size: 8, sort: 'closeAt', type: 'PRE_SPEC' })
    expect(query()).toEqual({ type: 'PRE_SPEC', page: '1' })
    await router.push('/watches?type=PRE_SPEC&page=2')
    await settle()
    await choose('preSpec')
    await settle()
    expect(query()).toEqual({ type: 'PRE_SPEC', page: '1' })
  })

  it('[9] 옛 주소 ?type=BID는 type 없이 부른다. 상태가 있으면 그 상태 탭이다', async () => {
    await mountAt('/watches?type=BID')
    expect(lastCall()).toEqual({ page: 1, size: 8, sort: 'closeAt' })
    expect(tab('all').attributes('aria-pressed')).toBe('true')
    await router.push('/watches?status=ACTIVE&type=BID')
    await settle()
    expect(lastCall()).toEqual({ page: 1, size: 8, sort: 'closeAt', status: 'ACTIVE' })
    expect(tab('active').attributes('aria-pressed')).toBe('true')
  })

  it('[10] 사전규격 탭에서는 사전규격 건수를 목록에서, 나머지와 제목 옆 건수를 따로 받고, 찜을 해제하면 다시 맞춘다', async () => {
    vi.mocked(unwatchBid).mockResolvedValue(null)
    // 서버 counts는 type을 반영하므로 사전규격 목록의 counts는 쓰지 않는다
    vi.mocked(getWatches).mockResolvedValue(
      list({ totalCount: 3, counts: { all: 3, active: 3, closed: 0, stopped: 0 } }),
    )
    await mountAt('/watches?type=PRE_SPEC')
    expect(tab('preSpec').text()).toBe('사전규격 3')
    expect(tab('all').text()).toBe('전체 5')
    expect(wrapper.get('[data-testid="watch-count"]').text()).toBe('5건')

    vi.mocked(getWatchCounts).mockResolvedValue({ totalCount: 4, counts: { ...COUNTS, all: 4 } })
    vi.mocked(getWatches).mockResolvedValue(list({ totalCount: 2, counts: COUNTS }))
    const first = wrapper.findAllComponents(WatchCard)[0]
    first.vm.$emit('unwatch', first.props('item'))
    await flushPromises()
    wrapper.findComponent(WatchRemoveDialog).findComponent(ConfirmDialog).vm.$emit('confirm')
    await settle()
    expect(tab('preSpec').text()).toBe('사전규격 2')
    expect(tab('all').text()).toBe('전체 4')
  })

  it('[10] 건수 요청이 실패하면 그 숫자만 비고 목록은 그대로 보인다', async () => {
    vi.mocked(getWatchCounts).mockRejectedValue(new Error('네트워크'))
    await mountList()
    expect(tab('preSpec').text()).toBe('사전규격')
    expect(tab('all').text()).toBe('전체 5')
    expect(titles()).toHaveLength(5)
  })

  it('[11] 사전규격 탭이 비면 「찜한 사전규격이 없습니다」', async () => {
    vi.mocked(getWatches).mockResolvedValue(
      list({ items: [], totalCount: 0, counts: { all: 0, active: 0, closed: 0, stopped: 0 } }),
    )
    await mountAt('/watches?type=PRE_SPEC')
    expect(wrapper.get('[data-testid="watch-filtered-empty"]').text()).toBe(
      '찜한 사전규격이 없습니다',
    )
    expect(tab('preSpec').exists()).toBe(true)
  })

  it('거르지 않았는데 0건이면 지금처럼 「아직 찜한 공고가 없습니다」', async () => {
    vi.mocked(getWatches).mockResolvedValue(
      list({ items: [], totalCount: 0, counts: { all: 0, active: 0, closed: 0, stopped: 0 } }),
    )
    await mountList()
    expect(wrapper.text()).toContain('아직 찜한 공고가 없습니다')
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

  // FR-MYPAGE-01.22 5번: 「보드 단계」 범례 줄은 없애고 「보드에서 보기 →」는 머리(제목 줄) 오른쪽 끝으로
  it('범례 줄은 없고 「보드에서 보기 →」는 제목 줄 안에 하나뿐이다 (FR-MYPAGE-01.22로 바뀜)', async () => {
    await mountList()

    expect(wrapper.find('[data-testid="watch-stage-legend"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('보드 단계')
    const link = wrapper.get('.watch-list__head [data-testid="watch-board-link"]')
    expect(link.text()).toBe('보드에서 보기 →')
    expect(link.attributes('href')).toBe('/plans')
  })
})
