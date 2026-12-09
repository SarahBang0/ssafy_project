import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import ReviewTabView from '@/views/posts/ReviewTabView.vue'

// FR-REVIEW-06 기관 리뷰 탭
vi.mock('@/api/http', () => ({ default: { get: vi.fn() } }))

const get = vi.mocked(http.get)

const review = (id, agencyName, rating) => ({
  reviewId: id,
  agencyCode: `A${id}`,
  agencyName,
  ratingChange: rating,
  ratingPayment: rating,
  ratingCommunication: rating,
  summaryLine: `한 줄 ${id}`,
  author: { companyId: 3, companyName: '다온시스템', withdrawn: false },
  mine: false,
  createdAt: '2026-12-03T10:00:00+09:00',
  updatedAt: '2026-12-03T10:00:00+09:00',
})

const body = (items) => ({ items, page: 1, size: 20, totalCount: items.length })

let router
let wrapper
async function mountAt(path = '/posts?tab=reviews') {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', name: 'posts', component: ReviewTabView },
      { path: '/agencies/:agencyCode', component: { template: '<p />' } },
      { path: '/companies/:companyId', component: { template: '<p />' } },
    ],
  })
  await router.push(path)
  wrapper = mount(RouterView, { global: { plugins: [router] } })
  await flushPromises()
}
const names = () => wrapper.findAll('.review-tab__agency a').map((a) => a.text())

describe('FR-REVIEW-06 기관 리뷰 탭', () => {
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => wrapper?.unmount())

  it('최신순 20개를 받아 기관명 링크·총점·한 줄·쓴 회사·날짜를 보인다', async () => {
    get.mockResolvedValue(body([review(1, '서울특별시교육청', 4)]))
    await mountAt()

    expect(get).toHaveBeenCalledWith('/reviews', {
      params: { sort: 'latest', page: 1, size: 20 },
    })
    expect(wrapper.find('.review-tab__agency a').attributes('href')).toBe('/agencies/A1')
    expect(wrapper.text()).toContain('4.0')
    expect(wrapper.text()).toContain('한 줄 1')
    expect(wrapper.text()).toContain('다온시스템')
    expect(wrapper.text()).toContain('2026.12.03')
  })

  it('기관명으로 검색하면 주소에 남고 맞는 기관만 보인다', async () => {
    get.mockResolvedValue(body([review(1, '서울특별시교육청', 4), review(2, '경기도청', 3)]))
    await mountAt()
    await wrapper.find('input').setValue('경기')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(router.currentRoute.value.query.q).toBe('경기')
    expect(names()).toEqual(['경기도청'])
  })

  it('「별점 낮은순」은 총점이 낮은 것부터 보인다', async () => {
    get.mockResolvedValue(body([review(1, '가기관', 5), review(2, '나기관', 2)]))
    await mountAt('/posts?tab=reviews&sort=rating_low')

    expect(names()).toEqual(['나기관', '가기관'])
  })

  it('리뷰가 없으면 빈 안내를 보인다', async () => {
    get.mockResolvedValue(body([]))
    await mountAt()

    expect(wrapper.text()).toContain('아직 리뷰가 없습니다')
  })
})

// FR-USER-03.17 (디자이너 검수): 기관명 뒤 「›」가 혼자 다음 줄로 가지 않게 마지막 글자와 한 덩어리
describe('기관 리뷰 기관명 줄바꿈 (FR-USER-03.17)', () => {
  beforeEach(() => get.mockReset())
  afterEach(() => wrapper?.unmount())

  it('링크 글자는 기관명 그대로이고, 마지막 글자와 화살표가 줄바꿈 없는 덩어리 안에 있다', async () => {
    get.mockResolvedValue(body([review(1, '한국지능정보사회진흥원', 4)]))
    await mountAt()

    expect(names()).toEqual(['한국지능정보사회진흥원'])
    const tail = wrapper.find('.review-tab__agency a .text-no-wrap')
    expect(tail.text()).toBe('원')
    expect(tail.find('.v-icon').exists()).toBe(true)
  })
})
