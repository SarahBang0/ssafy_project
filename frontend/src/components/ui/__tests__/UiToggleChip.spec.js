import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import UiMoreLink from '../UiMoreLink.vue'
import UiToggleChip from '../UiToggleChip.vue'

// FR-BID-01.35 G4 토글 칩 · G5 링크 부품
describe('UiToggleChip (FR-BID-01.35 G4)', () => {
  it('누르면 켜짐을 바로 알리고, 켜지면 체크 표시와 켜짐 모양이 생긴다', async () => {
    const wrapper = mount(UiToggleChip, { props: { label: '제안서 평가만', modelValue: false } })
    const box = wrapper.get('input[type="checkbox"]')
    expect(box.element.checked).toBe(false)
    expect(wrapper.find('.ui-toggle-chip__check').exists()).toBe(false)

    await box.setValue(true)
    expect(wrapper.emitted('update:modelValue')).toEqual([[true]])

    await wrapper.setProps({ modelValue: true })
    expect(box.element.checked).toBe(true)
    expect(wrapper.classes()).toContain('ui-toggle-chip--on')
    expect(wrapper.find('.ui-toggle-chip__check').attributes('aria-hidden')).toBe('true')
    // 이름은 칩 글자 (label로 감싼 체크박스)
    expect(wrapper.element.tagName).toBe('LABEL')
    expect(wrapper.text()).toBe('제안서 평가만')
  })

  it('disabled면 체크박스도 막힌다', () => {
    const wrapper = mount(UiToggleChip, { props: { label: '마감 포함', disabled: true } })
    expect(wrapper.get('input').attributes('disabled')).toBeDefined()
  })
})

describe('UiMoreLink (FR-BID-01.35 G5)', () => {
  it('글자는 밑줄 칸, 화살표는 읽히지 않는 칸이다', () => {
    const wrapper = mount(UiMoreLink, {
      props: { to: '/bids' },
      slots: { default: '전체 공고 보기' },
      global: { stubs: { RouterLink: { props: ['to'], template: '<a :href="to"><slot /></a>' } } },
    })
    expect(wrapper.classes()).toContain('ui-more-link')
    expect(wrapper.attributes('href')).toBe('/bids')
    expect(wrapper.get('.ui-more-link__text').text()).toBe('전체 공고 보기')
    expect(wrapper.get('.ui-more-link__arrow').attributes('aria-hidden')).toBe('true')
  })
})
