import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import http from '@/api/http'
import AgencyDetailView from '@/views/AgencyDetailView.vue'

// FR-REVIEW-01 기관 상세 화면
vi.mock('@/api/http', () => ({
  default: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
}))

const get = vi.mocked(http.get)

const bid = (n, over = {}) => ({
  bidNoticeNo: `R26BK${n}`,
  bidNoticeOrd: '000',
  title: `공고 ${n}`,
  demandAgencyName: '서울특별시교육청',
  estimatedPrice: 120000000,
  budgetAmount: null,
  closeAt: '2099-12-05T18:00:00+09:00',
  noticeKind: '등록공고',
  isNegotiation: false,
  watched: false,
  ...over,
})

const dist = { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 }
const agency = (over = {}) => ({
  agencyCode: '7010000',
  agencyName: '서울특별시교육청',
  reviewSummary: {
    reviewCount: 18,
    companyCount: 12,
    averages: { change: 4.0, payment: 4.6, communication: 4.2 },
    distributions: { change: dist, payment: dist, communication: dist },
  },
  openBids: { items: [bid(1)], totalCount: 2 },
  recentBids: { items: [bid(2)], totalCount: 12 },
  ...over,
})

let wrapper
async function mountAt(path = '/agencies/7010000') {
  const stub = { template: '<div />' }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/agencies/:agencyCode', name: 'agency-detail', component: AgencyDetailView },
      { path: '/bids', component: stub },
      { path: '/bids/:bidNo', component: stub },
      { path: '/posts', component: stub },
    ],
  })
  await router.push(path)
  wrapper = mount(RouterView, { global: { plugins: [router] } })
  await flushPromises()
}

describe('FR-REVIEW-01 기관 상세', () => {
  // 중괄호가 없으면 목 함수가 반환돼 Vitest가 정리 함수로 다시 부른다
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => wrapper?.unmount())

  it('기관 이름·정보 요약·진행 중 공고를 보인다', async () => {
    get.mockResolvedValue(agency())
    await mountAt()

    expect(get).toHaveBeenCalledWith('/agencies/7010000')
    expect(wrapper.find('h1').text()).toBe('서울특별시교육청')
    expect(wrapper.text()).toContain('리뷰를 남긴 회사')
    expect(wrapper.text()).toContain('4.6')
    expect(wrapper.text()).toContain('공고 1')
  })

  it('「최근 공고」 탭을 누르면 최근 공고와 기관명 검색 링크를 보인다', async () => {
    get.mockResolvedValue(agency())
    await mountAt()
    await wrapper.find('[data-tab="recent"]').trigger('click')

    expect(wrapper.text()).toContain('공고 2')
    const link = wrapper.findAll('a').find((a) => a.text().includes('전체 공고에서 보기'))
    expect(link.attributes('href')).toContain('/bids?agency=')
  })

  it('공고가 없으면 빈 안내를 보인다', async () => {
    get.mockResolvedValue(agency({ openBids: { items: [], totalCount: 0 } }))
    await mountAt()

    expect(wrapper.text()).toContain('진행 중인 공고가 없습니다')
  })

  it.each([
    ['AGENCY_NOT_FOUND', 404, '기관을 찾을 수 없습니다'],
    ['NETWORK_ERROR', undefined, '기관 정보를 불러오지 못했습니다'],
  ])('%s(%s) 오류면 「%s」', async (code, status, text) => {
    get.mockRejectedValue(new ApiError({ code, status, message: 'x' }))
    await mountAt()

    expect(wrapper.text()).toContain(text)
  })
})
