import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import SearchResultList from '@/components/SearchResultList.vue'

// FR-BID-05 공고 목록의 「변경됨」 배지
// FR-BID-02.22(12/08): 검색 결과가 줄(BidRow)로 바뀌어 선택자만 고쳤다 (.bid-card → .bid-row, .bid-card__changed → .ui-changed-badge)
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), post: vi.fn(), delete: vi.fn() } }))

const get = vi.mocked(http.get)

const bid = (no, title) => ({
  bidNoticeNo: no,
  bidNoticeOrd: '000',
  title,
  demandAgencyName: '서울특별시교육청',
  estimatedPrice: 120000000,
  budgetAmount: null,
  closeAt: '2026-12-10T10:00:00+09:00',
  noticeKind: '등록공고',
  isNegotiation: false,
  watched: false,
})

let router
let wrapper
async function mountList(items) {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids/:bidNo', component: { template: '<div />' } },
    ],
  })
  await router.push('/')
  wrapper = mount(SearchResultList, {
    props: {
      items,
      totalCount: items.length,
      status: 'ready',
      now: new Date('2026-12-08T10:00:00+09:00'),
    },
    global: { plugins: [router] },
  })
  await flushPromises()
}

describe('FR-BID-05 「변경됨」 배지', () => {
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => wrapper?.unmount())

  it('목록 번호로 한 번 묻고, 변경 내역이 있는 공고에만 배지를 단다', async () => {
    get.mockResolvedValue({ changedBidNos: ['R2'] })
    await mountList([bid('R1', '첫 공고'), bid('R2', '둘째 공고')])

    expect(get).toHaveBeenCalledWith('/bids/changed', { params: { bidNos: 'R1,R2' } })
    const cards = wrapper.findAll('.bid-row')
    expect(cards[0].find('.ui-changed-badge').exists()).toBe(false)
    expect(cards[1].find('.ui-changed-badge').text()).toBe('변경됨')
  })

  it('배지를 누르면 상세의 변경 내역 구역(#bid-changes)으로 간다', async () => {
    get.mockResolvedValue({ changedBidNos: ['R2'] })
    await mountList([bid('R2', '둘째 공고')])
    await wrapper.find('.ui-changed-badge').trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.fullPath).toBe('/bids/R2#bid-changes')
  })

  it('묻기에 실패하면 배지 없이 목록은 그대로 보인다', async () => {
    get.mockRejectedValue(new Error('network'))
    await mountList([bid('R1', '첫 공고')])

    expect(wrapper.text()).toContain('첫 공고')
    expect(wrapper.find('.ui-changed-badge').exists()).toBe(false)
  })
})
