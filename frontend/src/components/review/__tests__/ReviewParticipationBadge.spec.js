import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import ReviewParticipationBadge from '@/components/review/ReviewParticipationBadge.vue'
import badgeSource from '@/components/review/ReviewParticipationBadge.vue?raw'

// FR-REVIEW-04.9 리뷰 카드 배지
const participation = (over = {}) => ({
  bidNo: '20261234567-00',
  bidTitle: '청사 보수 공사',
  otherCount: 0,
  ...over,
})
const badgeOf = (props) => mount(ReviewParticipationBadge, { props })

describe('FR-REVIEW-04.9 리뷰 참가 배지', () => {
  it('participation이 있으면 「입찰 참가 · 공고명」 배지를 보인다', () => {
    const wrapper = badgeOf({ participation: participation() })

    expect(wrapper.text()).toBe('입찰 참가 · 청사 보수 공사')
  })

  it('otherCount가 2면 「외 2건」이 붙고, 0이면 「외」 글자가 없다', () => {
    expect(badgeOf({ participation: participation({ otherCount: 2 }) }).text()).toBe(
      '입찰 참가 · 청사 보수 공사외 2건',
    )
    expect(badgeOf({ participation: participation({ otherCount: 0 }) }).text()).not.toContain('외')
  })

  it('participation이 null이거나 없으면 배지를 그리지 않는다', () => {
    expect(badgeOf({ participation: null }).find('.participation-badge').exists()).toBe(false)
    expect(badgeOf({}).find('.participation-badge').exists()).toBe(false)
    expect(badgeOf({ participation: undefined }).text()).toBe('')
  })

  it('Check 아이콘(aria-hidden)을 쓰고 이모지·✔ 글자는 없다', () => {
    const wrapper = badgeOf({ participation: participation({ otherCount: 1 }) })
    const icon = wrapper.find('.participation-badge__icon')

    expect(icon.find('svg.lucide-check').exists()).toBe(true)
    expect(icon.attributes('aria-hidden')).toBe('true')
    expect(wrapper.text()).not.toMatch(/[✔✓✅☑]|\p{Extended_Pictographic}/u)
  })

  it('title에 공고명 전체 문구가 있고, 공고명만 말줄임·「외 n건」은 줄지 않으며 색은 변수만 쓴다', () => {
    const wrapper = badgeOf({
      participation: participation({ bidTitle: '아주 아주 긴 공고명'.repeat(10), otherCount: 3 }),
    })

    expect(wrapper.find('.participation-badge').attributes('title')).toBe(
      `입찰 참가 · ${'아주 아주 긴 공고명'.repeat(10)} 외 3건`,
    )
    // jsdom이 scoped CSS를 계산하지 않아 소스 규칙으로 본다
    expect(wrapper.find('.participation-badge__more').text()).toBe('외 3건')
    expect(badgeSource).toMatch(/\.participation-badge__title\s*\{[^}]*text-overflow:\s*ellipsis/)
    expect(badgeSource).toMatch(/\.participation-badge__more\s*\{[^}]*flex:\s*none/)
    expect(badgeSource).toMatch(/\.participation-badge\.ui-chip\s*\{[^}]*max-width:\s*100%/)
    expect(badgeSource).not.toMatch(/#[0-9a-fA-F]{3,8}\b|rgba?\(/)
  })

  it('FR-REVIEW-04.13 배지에는 테두리 선이 보이지 않는다', () => {
    // jsdom이 scoped CSS를 계산하지 않아 소스 규칙으로 본다
    expect(badgeSource).toMatch(
      /\.participation-badge\.ui-chip\s*\{[^}]*border-color:\s*transparent/,
    )
  })
})
