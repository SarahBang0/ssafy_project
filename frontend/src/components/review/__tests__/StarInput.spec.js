import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import StarInput from '@/components/review/StarInput.vue'

// FR-REVIEW-06.6 11번: 고르기 별은 Lucide Star 24. 라디오와 읽기 이름은 그대로
describe('FR-REVIEW-06.6 별점 고르기', () => {
  it('고른 점수만큼 채운 Star 24를 보이고 라디오는 그대로다', async () => {
    const wrapper = mount(StarInput, { props: { modelValue: 2, label: '소통' } })
    const filled = () => wrapper.findAll('svg.lucide-star[fill="currentColor"]')

    expect(wrapper.findAll('svg.lucide-star')).toHaveLength(5)
    expect(filled()).toHaveLength(2)
    expect(wrapper.findAll('.star-input__icon--on')).toHaveLength(2)
    expect(wrapper.find('.v-icon').attributes('style')).toContain('font-size: 24px')
    expect(wrapper.find('.v-icon').attributes('aria-hidden')).toBe('true')

    const radios = wrapper.findAll('input[type="radio"]')
    expect(radios.map((radio) => radio.attributes('aria-label'))).toEqual(
      [1, 2, 3, 4, 5].map((n) => `소통 ${n}점`),
    )
    await radios[3].setValue()
    expect(wrapper.emitted('update:modelValue')).toEqual([[4]])
    await wrapper.setProps({ modelValue: 4 })
    expect(filled()).toHaveLength(4)
  })
})
