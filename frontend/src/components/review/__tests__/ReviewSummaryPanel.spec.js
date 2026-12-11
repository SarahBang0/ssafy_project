import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import ReviewSummaryPanel from '@/components/review/ReviewSummaryPanel.vue'

// FR-REVIEW-03 리뷰 요약
const dist = (five, one) => ({ 1: one, 2: 0, 3: 0, 4: 0, 5: five })

function summary(over = {}) {
  return {
    reviewCount: 3,
    companyCount: 3,
    // FR-BID-03.18: 서버 REVIEW-03.4(#1200) 응답처럼 overall이 함께 온다
    averages: { change: 4.0, payment: 4.6, communication: 4.2, overall: 4.3 },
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
    // FR-REVIEW-01.11 7번: 세부 점수 3개는 값 / 5 길이의 막대와 숫자
    const fills = wrapper.findAll('.review-summary__item-fill').map((el) => el.attributes('style'))
    expect(fills).toEqual(['width: 80%;', 'width: 92%;', 'width: 84%;'])
    const rows = wrapper.findAll('.review-summary__item').map((el) => el.text())
    expect(rows).toEqual(['과업 변경 빈도4.0', '대금 지급4.6', '소통4.2'])
  })

  it('리뷰가 없으면 「-」이고 분포를 그리지 않는다', () => {
    const wrapper = mount(ReviewSummaryPanel, {
      props: {
        summary: summary({
          reviewCount: 0,
          averages: { change: null, payment: null, communication: null, overall: null },
        }),
      },
    })

    expect(wrapper.find('.review-summary__overall').text()).toBe('-')
    expect(wrapper.find('.review-summary__bars').exists()).toBe(false)
    // 값이 없으면 막대는 비고 숫자 자리는 「-」
    const fills = wrapper.findAll('.review-summary__item-fill').map((el) => el.attributes('style'))
    expect(fills).toEqual(['width: 0%;', 'width: 0%;', 'width: 0%;'])
    expect(wrapper.findAll('.review-summary__item dd').map((el) => el.text())).toEqual([
      '-',
      '-',
      '-',
    ])
  })

  // FR-REVIEW-01.11 9번(요구사항 변경): 요약 안의 「리뷰 쓰기」 버튼과 설명은 없다 (머리줄에만 있다)
  it('요약에는 「리뷰 쓰기」 버튼과 설명이 없다', () => {
    const wrapper = mount(ReviewSummaryPanel, { props: { summary: summary() } })

    expect(wrapper.find('button').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('리뷰 쓰기')
    expect(wrapper.text()).not.toContain('이 기관과 일해 본 경험')
  })
})

// FR-BID-03.18 3번: 큰 평균은 화면 계산 대신 서버 averages.overall
describe('리뷰 요약 큰 평균 (FR-BID-03.18)', () => {
  it('세 항목으로 다시 계산하지 않고 서버 overall을 그대로 보인다 (계산하면 1.4, 서버 값 1.5)', () => {
    const wrapper = mount(ReviewSummaryPanel, {
      props: {
        summary: summary({
          averages: { change: 1.0, payment: 1.5, communication: 1.6, overall: 1.5 },
        }),
      },
    })

    expect(wrapper.find('.review-summary__overall').text()).toBe('1.5')
  })

  it('overall이 null이거나 없거나 수가 아니면 세 항목 값이 있어도 「-」이다', () => {
    for (const overall of [null, undefined, '4.3']) {
      const wrapper = mount(ReviewSummaryPanel, {
        props: {
          summary: summary({
            averages: { change: 4.0, payment: 4.6, communication: 4.2, overall },
          }),
        },
      })
      expect(wrapper.find('.review-summary__overall').text()).toBe('-')
      expect(wrapper.find('.review-summary__items').text()).toContain('4.6')
      wrapper.unmount()
    }
  })
})
