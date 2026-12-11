import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import AgencyDetailView from '@/views/AgencyDetailView.vue'

// FR-REVIEW-04.10 (D-106): 확인된 리뷰가 0개면 평균 별점 칸이 「-」 + 안내 한 줄
vi.mock('@/api/http', () => ({
  default: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
}))

const get = vi.mocked(http.get)
const dist = { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 }
const agency = (summary) => ({
  agencyCode: '7010000',
  agencyName: '서울특별시교육청',
  reviewSummary: {
    reviewCount: 4,
    companyCount: 0,
    averages: { change: null, payment: null, communication: null, overall: null },
    distributions: { change: dist, payment: dist, communication: dist },
    ...summary,
  },
  openBids: { items: [], totalCount: 0 },
  recentBids: { items: [], totalCount: 0 },
})

let wrapper
async function mountView() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/agencies/:agencyCode', name: 'agency-detail', component: AgencyDetailView },
      { path: '/posts', component: { template: '<div />' } },
    ],
  })
  await router.push('/agencies/7010000')
  wrapper = mount(RouterView, { global: { plugins: [router] } })
  await flushPromises()
}

describe('FR-REVIEW-04.10 기관 상세 숫자 카드', () => {
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => wrapper?.unmount())

  it('확인된 리뷰가 0개이고 리뷰는 있으면 평균 별점 「-」 · 「리뷰 n」 · 안내 한 줄이 붙고, 키가 없으면 안내가 없다', async () => {
    get.mockResolvedValue(agency({ verifiedCount: 0 }))
    await mountView()

    const cell = wrapper.findAll('.agency-stats__cell')[2]
    expect(cell.find('.ui-num').text()).toBe('-')
    expect(cell.find('.agency-stats__note').text()).toBe('리뷰 4')
    expect(cell.find('[data-testid="agency-no-verified"]').text()).toBe(
      '참가가 확인된 리뷰가 없습니다',
    )
    wrapper.unmount()

    get.mockResolvedValue(agency({}))
    await mountView()

    expect(wrapper.find('[data-testid="agency-no-verified"]').exists()).toBe(false)
  })
})
