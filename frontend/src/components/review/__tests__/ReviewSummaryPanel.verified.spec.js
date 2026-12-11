import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import ReviewSummaryPanel from '@/components/review/ReviewSummaryPanel.vue'

// FR-REVIEW-04.10 (D-106): 점수는 입찰 참가가 확인된 리뷰만 센다. 서버 계약대로 만든 가짜 응답으로 확인한다.
const dist = (five, one) => ({ 1: one, 2: 0, 3: 0, 4: 0, 5: five })
const zero = dist(0, 0)
const note = (wrapper) => wrapper.find('[data-testid="review-verified-note"]')

function summary(over = {}) {
  return {
    reviewCount: 5,
    verifiedCount: 3,
    companyCount: 2,
    averages: { change: 4.0, payment: 4.6, communication: 4.2, overall: 4.3 },
    distributions: { change: dist(2, 1), payment: dist(3, 0), communication: dist(1, 2) },
    ...over,
  }
}

describe('FR-REVIEW-04.10 리뷰 요약 안내', () => {
  it('확인된 리뷰가 있으면 큰 점수 아래에 「확인된 리뷰 n개 (전체 리뷰 m개)」 안내와 분포를 보인다', () => {
    const wrapper = mount(ReviewSummaryPanel, {
      props: { summary: summary({ reviewCount: 1234, verifiedCount: 1000 }) },
    })

    expect(note(wrapper).text()).toBe(
      '점수는 입찰 참가가 확인된 리뷰 1,000개로 계산했습니다 (전체 리뷰 1,234개)',
    )
    expect(wrapper.find('.review-summary__bars').exists()).toBe(true)
    expect(wrapper.text()).toContain('세 항목의 별점을 모두 더한 분포입니다')
  })

  it('확인된 리뷰가 0개이고 리뷰는 있으면 점수 「-」, 분포·분포 설명을 숨기고 점수를 안 보이는 이유를 안내한다', () => {
    const wrapper = mount(ReviewSummaryPanel, {
      props: {
        summary: summary({
          verifiedCount: 0,
          averages: { change: null, payment: null, communication: null, overall: null },
          distributions: { change: zero, payment: zero, communication: zero },
        }),
      },
    })

    expect(wrapper.find('.review-summary__overall').text()).toBe('-')
    expect(note(wrapper).text()).toBe(
      '아직 입찰 참가가 확인된 리뷰가 없어 점수를 보여 드리지 않습니다',
    )
    expect(wrapper.find('.review-summary__bars').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('세 항목의 별점을 모두 더한 분포입니다')
    expect(wrapper.findAll('.review-summary__item dd').map((el) => el.text())).toEqual([
      '-',
      '-',
      '-',
    ])
  })

  it('verifiedCount 키가 없으면(서버 머지 전) 안내 없이 예전처럼 리뷰 수로 분포를 보이고, 리뷰 0개면 안내도 분포도 없다', () => {
    const legacy = summary()
    delete legacy.verifiedCount
    const withReviews = mount(ReviewSummaryPanel, { props: { summary: legacy } })
    expect(note(withReviews).exists()).toBe(false)
    expect(withReviews.find('.review-summary__bars').exists()).toBe(true)

    const empty = mount(ReviewSummaryPanel, {
      props: {
        summary: summary({
          reviewCount: 0,
          verifiedCount: 0,
          averages: { change: null, payment: null, communication: null, overall: null },
        }),
      },
    })
    expect(note(empty).exists()).toBe(false)
    expect(empty.find('.review-summary__bars').exists()).toBe(false)
  })
})
