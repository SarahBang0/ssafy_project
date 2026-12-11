import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getAgencyReviews } from '@/api/reviews'
import AgencyReviewList from '@/components/review/AgencyReviewList.vue'

vi.mock('@/api/reviews')

// FR-REVIEW-04.9: participation이 있는 줄에만 배지, null · 키 없음 줄에는 없다
const review = (id, over = {}) => ({
  reviewId: id,
  ratingChange: 4,
  ratingPayment: 5,
  ratingCommunication: 3,
  content: `내용 ${id}`,
  createdAt: '2026-12-01T10:00:00+09:00',
  updatedAt: '2026-12-01T10:00:00+09:00',
  mine: false,
  author: { companyId: 7, companyName: '○○건설', withdrawn: false },
  ...over,
})

describe('FR-REVIEW-04.9 기관 리뷰 목록 배지', () => {
  it('participation이 있는 줄에만 배지가 있고 null · 키 없음 줄에는 없다', async () => {
    getAgencyReviews.mockResolvedValue({
      items: [
        review(11, { participation: { bidNo: 'B1', bidTitle: '청사 보수 공사', otherCount: 2 } }),
        review(12, { participation: null }),
        review(13),
      ],
      page: 1,
      size: 8,
      totalCount: 3,
    })
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/:p(.*)*', component: { render: () => null } }],
    })
    const wrapper = mount(AgencyReviewList, {
      props: { agencyCode: '7010000' },
      global: { plugins: [router] },
    })
    await flushPromises()

    const rows = wrapper.findAll('li.agency-reviews__row')
    expect(rows[0].find('.participation-badge').text()).toBe('입찰 참가 · 청사 보수 공사외 2건')
    expect(rows[1].find('.participation-badge').exists()).toBe(false)
    expect(rows[2].find('.participation-badge').exists()).toBe(false)
    wrapper.unmount()
  })
})
