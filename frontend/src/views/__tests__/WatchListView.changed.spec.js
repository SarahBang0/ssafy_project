// FR-MYPAGE-01.8(12/08): 찜 카드가 줄로 바뀌어 .v-card → .watch-row (선택자만 고침)
// FR-MYPAGE-01.22(12/17): 2열 카드로 바뀌어 .watch-row → .watch-card (선택자만 고침)
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { h } from 'vue'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import { getChangedBidNos } from '@/api/bidChanges'
import { getWatches } from '@/api/watches'
import WatchListView from '@/views/WatchListView.vue'

// FR-BID-05.7 찜 목록 「변경됨」 배지. getWatches·getChangedBidNos는 목, 카드는 실제 WatchCard.
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))
vi.mock('@/api/bidChanges', () => ({ getChangedBidNos: vi.fn() }))

const closeAt = '2026-12-20T17:00:00+09:00'
const bidItem = (n) => ({
  watchId: n,
  targetType: 'BID',
  bid: { bidNoticeNo: `R26BK0000000${n}`, title: `찜한 공고 ${n}`, closeAt, watched: true },
  preSpec: null,
  memo: null,
  stage: 'NOTICE',
  gaveUpAt: null,
  closeAt,
  closed: false,
  canceled: false,
  fromPreSpec: false,
})
const preSpecItem = {
  watchId: 9,
  targetType: 'PRE_SPEC',
  bid: null,
  preSpec: { preSpecNo: 'R26BD00000009', title: '찜한 사전규격', watched: true },
  memo: null,
  stage: 'PRE_SPEC',
  gaveUpAt: null,
  closeAt,
  closed: false,
  canceled: false,
  fromPreSpec: false,
}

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
const badgeIn = (title) => cardOf(title).find('a[aria-label="변경됨, 변경 내역 보기"]')

beforeEach(() => {
  vi.mocked(getWatches).mockReset()
  vi.mocked(getWatches).mockResolvedValue({
    items: [bidItem(1), bidItem(2), preSpecItem],
    page: 1,
    size: 20,
    totalCount: 3,
    collectedAt: '2026-12-08T10:00:00+09:00',
  })
  vi.mocked(getChangedBidNos).mockReset()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('FR-BID-05.7 찜 목록 「변경됨」', () => {
  it('변경된 공고 카드에만 배지가 붙고, 누르면 그 공고의 변경 내역으로 간다', async () => {
    vi.mocked(getChangedBidNos).mockResolvedValue({ changedBidNos: ['R26BK00000002'] })
    await mountList()

    expect(badgeIn('찜한 공고 2').exists()).toBe(true)
    expect(badgeIn('찜한 공고 2').text()).toBe('변경됨')
    expect(badgeIn('찜한 공고 2').attributes('href')).toBe('/bids/R26BK00000002#bid-changes')
    expect(badgeIn('찜한 공고 1').exists()).toBe(false)
    expect(badgeIn('찜한 사전규격').exists()).toBe(false)
  })

  it('찜한 공고 번호만 모아 한 번만 묻는다 (사전규격 번호는 묻지 않음)', async () => {
    vi.mocked(getChangedBidNos).mockResolvedValue({ changedBidNos: [] })
    await mountList()

    expect(getChangedBidNos).toHaveBeenCalledTimes(1)
    expect(getChangedBidNos).toHaveBeenCalledWith(['R26BK00000001', 'R26BK00000002'])
  })

  it('묻기가 실패하면 배지만 없고 카드는 그대로다', async () => {
    vi.mocked(getChangedBidNos).mockImplementation(() => Promise.reject(new Error('network')))
    await mountList()

    expect(wrapper.findAll('a[aria-label="변경됨, 변경 내역 보기"]')).toHaveLength(0)
    expect(cardOf('찜한 공고 1').exists()).toBe(true)
    expect(cardOf('찜한 공고 2').exists()).toBe(true)
  })
})
