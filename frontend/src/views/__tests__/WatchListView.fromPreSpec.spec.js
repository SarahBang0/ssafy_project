// FR-MYPAGE-01.22(12/17): 찜 목록이 2열 카드로 바뀌어 카드 선택자 .watch-row → .watch-card (선택자만 고침)
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { h } from 'vue'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import { getChangedBidNos } from '@/api/bidChanges'
import { getWatches } from '@/api/watches'
import WatchListView from '@/views/WatchListView.vue'

// FR-DATA-10.7 찜 목록 「사전규격에서 넘어옴」 칩과 맨 위 「본공고가 올라왔습니다」 줄.
// getWatches 응답은 서버 #964(FR-DATA-10.5)가 주는 07 WatchItem 모양·순서 그대로 (맨 앞 카드가 먼저, 그 안에서 watchId 큰 것 먼저).
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))
vi.mock('@/api/bidChanges', () => ({ getChangedBidNos: vi.fn() }))

const closeAt = '2026-12-20T17:00:00+09:00'
const bidItem = (n, over = {}) => ({
  watchId: n,
  targetType: 'BID',
  bid: {
    bidNoticeNo: `R26BK0000000${n}`,
    bidNoticeOrd: '000',
    title: `찜한 공고 ${n}`,
    demandAgencyName: '○○광역시',
    estimatedPrice: null,
    budgetAmount: 50000000,
    closeAt,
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
  ...over,
})
const preSpecItem = {
  watchId: 3,
  targetType: 'PRE_SPEC',
  bid: null,
  preSpec: {
    preSpecNo: 'R26BD00000003',
    title: '찜한 사전규격',
    demandAgencyName: '○○광역시',
    budgetAmount: 30000000,
    opinionCloseAt: closeAt,
    watched: true,
  },
  memo: null,
  stage: 'PRE_SPEC',
  gaveUpAt: null,
  closeAt,
  closed: false,
  canceled: false,
  fromPreSpec: false,
}
const page = (items) => ({
  items,
  page: 1,
  size: 20,
  totalCount: items.length,
  collectedAt: '2026-12-08T10:00:00+09:00',
})

let wrapper

async function mountList() {
  const blank = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: blank },
      { path: '/bids/:bidNo', component: blank },
      { path: '/pre-specs/:no', component: blank },
      { path: '/watches', name: 'watches', component: WatchListView },
    ],
  })
  await router.push('/watches')
  await router.isReady()
  wrapper = mount({ render: () => h(RouterView) }, { global: { plugins: [router] } })
  await flushPromises()
  await flushPromises()
}

const cardOf = (title) => wrapper.findAll('.watch-card').find((card) => card.text().includes(title))
const banner = () => wrapper.find('.linked-banner')

beforeEach(() => {
  vi.mocked(getWatches).mockReset()
  vi.mocked(getChangedBidNos).mockReset()
  vi.mocked(getChangedBidNos).mockResolvedValue({ changedBidNos: [] })
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('FR-DATA-10.7 찜 목록 「넘어옴」 표시', () => {
  it('맨 앞 카드 두 장이면 첫 공고 링크와 「외 1건」 줄, 두 카드에만 칩이 보인다', async () => {
    vi.mocked(getWatches).mockResolvedValue(
      page([
        bidItem(9, { fromPreSpec: true }),
        bidItem(5, { fromPreSpec: true }),
        bidItem(1),
        preSpecItem,
      ]),
    )
    await mountList()

    expect(banner().text()).toContain('본공고가 올라왔습니다')
    expect(banner().text()).toContain('「찜한 공고 9」')
    expect(banner().text()).toContain('외 1건')
    expect(banner().text()).toContain('공고를 사전규격에서 입찰 공고로 옮겼습니다')
    expect(banner().find('a').attributes('href')).toBe('/bids/R26BK00000009')
    expect(cardOf('찜한 공고 9').text()).toContain('사전규격에서 넘어옴')
    expect(cardOf('찜한 공고 5').text()).toContain('사전규격에서 넘어옴')
    expect(cardOf('찜한 공고 1').text()).not.toContain('사전규격에서 넘어옴')
    expect(cardOf('찜한 사전규격').text()).not.toContain('사전규격에서 넘어옴')
  })

  it("넘어온 카드가 '준비'로 옮겨졌으면 줄은 없고 칩만 남는다", async () => {
    vi.mocked(getWatches).mockResolvedValue(
      page([bidItem(1), bidItem(7, { fromPreSpec: true, stage: 'PREP' })]),
    )
    await mountList()

    expect(banner().exists()).toBe(false)
    expect(cardOf('찜한 공고 7').text()).toContain('사전규격에서 넘어옴')
  })

  it('모든 찜의 fromPreSpec이 false면 줄도 칩도 없다', async () => {
    vi.mocked(getWatches).mockResolvedValue(page([bidItem(1), preSpecItem]))
    await mountList()

    expect(banner().exists()).toBe(false)
    expect(wrapper.text()).not.toContain('사전규격에서 넘어옴')
  })
})
