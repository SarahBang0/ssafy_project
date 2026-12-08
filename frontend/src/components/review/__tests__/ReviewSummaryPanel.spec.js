import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import ReviewSummaryPanel from '@/components/review/ReviewSummaryPanel.vue'

// FR-REVIEW-03 리뷰 요약
const dist = (five, one) => ({ 1: one, 2: 0, 3: 0, 4: 0, 5: five })

function summary(over = {}) {
  return {
    reviewCount: 3,
    companyCount: 3,
    averages: { change: 4.0, payment: 4.6, communication: 4.2 },
    distributions: { change: dist(2, 1), payment: dist(3, 0), communication: dist(1, 2) },
    ...over,
  }
}

describe('FR-REVIEW-03 리뷰 요약', () => {
  it('세 항목 평균과 그 평균, 세 항목을 더한 분포를 보인다', () => {
    const wrapper = mount(ReviewSummaryPanel, { props: { summary: summary() } })

    expect(wrapper.find('.review-summary__overall').text()).toBe('4.3')
    expect(wrapper.find('.review-summary__items').text()).toContain('4.6')
    const counts = wrapper.findAll('.review-summary__count').map((el) => el.text())
    expect(counts).toEqual(['6', '0', '0', '0', '3']) // 5점 → 1점
  })

  it('리뷰가 없으면 「-」이고 분포를 그리지 않는다', () => {
    const wrapper = mount(ReviewSummaryPanel, {
      props: {
        summary: summary({
          reviewCount: 0,
          averages: { change: null, payment: null, communication: null },
        }),
      },
    })

    expect(wrapper.find('.review-summary__overall').text()).toBe('-')
    expect(wrapper.find('.review-summary__bars').exists()).toBe(false)
  })

  it('「리뷰 쓰기」를 누르면 write를 올린다', async () => {
    const wrapper = mount(ReviewSummaryPanel, { props: { summary: summary() } })
    await wrapper.find('.v-btn').trigger('click')

    expect(wrapper.emitted('write')).toHaveLength(1)
  })
})
