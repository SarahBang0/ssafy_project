import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import SiteBackdrop from '@/components/layout/SiteBackdrop.vue'

// FR-MYPAGE-01.18 사이트 전체 배경 그래픽: 꾸밈 그림이라 읽기 프로그램에서 감추고, 빛 덩어리 3 · 궤도 선 4 · 빛 점 20을 그린다.
// 움직임 · 마스크 · 동작 줄이기는 CSS라 캡처 · 대비 측정으로 확인한다 (jsdom은 CSS를 계산하지 않는다).
describe('SiteBackdrop', () => {
  it('[1] 읽기 프로그램에서 감춘 꾸밈 그림이다', () => {
    const wrapper = mount(SiteBackdrop)

    expect(wrapper.attributes('aria-hidden')).toBe('true')
    expect(wrapper.find('svg').attributes('focusable')).toBe('false')
    expect(wrapper.find('a, button, input, [tabindex]').exists()).toBe(false)
  })

  it('[2] 빛 덩어리 3개 · 궤도 선 4개 · 빛 점 20개를 그린다', () => {
    const wrapper = mount(SiteBackdrop)

    expect(wrapper.findAll('.site-backdrop__blob')).toHaveLength(3)
    expect(wrapper.findAll('ellipse.site-backdrop__orbit')).toHaveLength(4)
    expect(wrapper.findAll('circle.site-backdrop__dot')).toHaveLength(20)
  })
})
