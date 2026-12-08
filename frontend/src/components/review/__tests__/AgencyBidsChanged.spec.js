import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getChangedBidNos } from '@/api/bidChanges'
import AgencyOpenBids from '@/components/review/AgencyOpenBids.vue'
import AgencyRecentBids from '@/components/review/AgencyRecentBids.vue'

// FR-BID-05.7 기관 상세 진행 중·최근 공고 목록의 「변경됨」 배지. getChangedBidNos는 목.
vi.mock('@/api/bidChanges', () => ({ getChangedBidNos: vi.fn() }))

const now = new Date('2026-12-08T10:00:00+09:00')
const bids = [1, 2, 3].map((n) => ({
  bidNoticeNo: `R26BK0000000${n}`,
  title: `기관 공고 ${n}`,
  closeAt: '2026-12-20T17:00:00+09:00',
  estimatedPrice: 10000000,
  budgetAmount: null,
  watched: false,
}))

const lists = [
  ['진행 중 공고', AgencyOpenBids, { bids, now }],
  ['최근 공고', AgencyRecentBids, { bids, now, agencyName: '○○구청' }],
]

async function mountList(component, props) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:p(.*)*', component: { render: () => null } }],
  })
  const wrapper = mount(component, { props, global: { plugins: [router] } })
  await flushPromises()
  return wrapper
}

const rowOf = (wrapper, title) => wrapper.findAll('li').find((li) => li.text().includes(title))
const badge = 'a[aria-label="변경됨, 변경 내역 보기"]'

beforeEach(() => {
  vi.mocked(getChangedBidNos).mockReset()
})

describe.each(lists)('FR-BID-05.7 기관 상세 %s 「변경됨」', (_name, component, props) => {
  it('변경된 공고 줄에만 배지가 붙고, 누르면 그 공고의 변경 내역으로 간다', async () => {
    vi.mocked(getChangedBidNos).mockResolvedValue({ changedBidNos: ['R26BK00000003'] })
    const wrapper = await mountList(component, props)

    const found = rowOf(wrapper, '기관 공고 3').find(badge)
    expect(found.exists()).toBe(true)
    expect(found.text()).toBe('변경됨')
    expect(found.attributes('href')).toBe('/bids/R26BK00000003#bid-changes')
    expect(rowOf(wrapper, '기관 공고 1').find(badge).exists()).toBe(false)
    expect(rowOf(wrapper, '기관 공고 2').find(badge).exists()).toBe(false)
  })

  it('목록의 공고 번호를 모아 한 번만 묻는다', async () => {
    vi.mocked(getChangedBidNos).mockResolvedValue({ changedBidNos: [] })
    await mountList(component, props)

    expect(getChangedBidNos).toHaveBeenCalledTimes(1)
    expect(getChangedBidNos).toHaveBeenCalledWith([
      'R26BK00000001',
      'R26BK00000002',
      'R26BK00000003',
    ])
  })

  it('묻기가 실패하면 배지만 없고 목록은 그대로다', async () => {
    vi.mocked(getChangedBidNos).mockImplementation(() => Promise.reject(new Error('network')))
    const wrapper = await mountList(component, props)

    expect(wrapper.findAll(badge)).toHaveLength(0)
    expect(wrapper.findAll('li')).toHaveLength(3)
  })
})
