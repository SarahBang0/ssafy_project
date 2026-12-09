import { flushPromises, shallowMount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'

import { getAgencyReviews } from '@/api/reviews'
import AgencyReviewList from '@/components/review/AgencyReviewList.vue'
import ListPagination from '@/components/ListPagination.vue'

vi.mock('@/api/reviews')

// FR-BID-02.25: 기관 화면의 리뷰 목록도 한 쪽 8개로 부른다 (12/09 예진 지시 13-2)
describe('AgencyReviewList 한 쪽 개수 (FR-BID-02.25)', () => {
  it('기관 리뷰를 최신순 1쪽 size=8로 부른다', async () => {
    getAgencyReviews.mockResolvedValue({ items: [], page: 1, size: 8, totalCount: 0 })

    shallowMount(AgencyReviewList, { props: { agencyCode: '7010000' } })
    await flushPromises()

    expect(getAgencyReviews).toHaveBeenCalledTimes(1)
    expect(getAgencyReviews).toHaveBeenCalledWith('7010000', { sort: 'latest', page: 1, size: 8 })
  })

  // 리뷰 권장 1 (12/09 예진 결정): 빈 마지막 쪽이면 응답 size(8)로 마지막 쪽을 계산해 앞 쪽으로 간다
  it('3쪽이 비고 리뷰가 16개면 size=8 기준 마지막 쪽인 2쪽을 다시 부른다', async () => {
    const item = (id) => ({
      reviewId: id,
      rating: 5,
      content: '좋아요',
      createdAt: '2026-12-01T10:00:00+09:00',
    })
    getAgencyReviews.mockResolvedValue({
      items: [item(1)],
      page: 1,
      size: 8,
      totalCount: 17,
    })
    const wrapper = shallowMount(AgencyReviewList, { props: { agencyCode: '7010000' } })
    await flushPromises()

    getAgencyReviews.mockReset()
    getAgencyReviews
      .mockResolvedValueOnce({ items: [], page: 3, size: 8, totalCount: 16 })
      .mockResolvedValueOnce({ items: [item(2)], page: 2, size: 8, totalCount: 16 })
    wrapper.findComponent(ListPagination).vm.$emit('update:page', 3)
    await flushPromises()

    expect(getAgencyReviews).toHaveBeenNthCalledWith(1, '7010000', {
      sort: 'latest',
      page: 3,
      size: 8,
    })
    expect(getAgencyReviews).toHaveBeenNthCalledWith(2, '7010000', {
      sort: 'latest',
      page: 2,
      size: 8,
    })
    expect(getAgencyReviews).toHaveBeenCalledTimes(2)
    expect(wrapper.findComponent(ListPagination).props('page')).toBe(2)
  })
})
