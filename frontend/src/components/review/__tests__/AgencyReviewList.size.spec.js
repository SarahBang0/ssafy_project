import { flushPromises, shallowMount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'

import { getAgencyReviews } from '@/api/reviews'
import AgencyReviewList from '@/components/review/AgencyReviewList.vue'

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
})
