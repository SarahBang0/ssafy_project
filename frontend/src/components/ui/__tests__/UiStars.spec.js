import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import UiStars from '@/components/ui/UiStars.vue'
import source from '@/components/ui/UiStars.vue?raw'

// FR-REVIEW-06.6 11번: 별은 Lucide Star 16, 채운 별은 민트로 채우고 빈 별은 선만
describe('FR-REVIEW-06.6 별점 표시', () => {
  it.each([
    [3, 3],
    [null, 0],
  ])('value %s → Star 5개 중 %i개를 채운다', (value, count) => {
    const wrapper = mount(UiStars, { props: { value } })
    const stars = wrapper.findAll('svg.lucide-star')

    expect(stars).toHaveLength(5)
    expect(stars.filter((star) => star.attributes('fill') === 'currentColor')).toHaveLength(count)
    expect(stars.filter((star) => star.attributes('fill') === 'none')).toHaveLength(5 - count)
    expect(wrapper.findAll('.ui-stars__star--on')).toHaveLength(count)
    expect(wrapper.find('.v-icon').attributes('style')).toContain('font-size: 16px')
    expect(wrapper.find('.v-icon').element.closest('[aria-hidden="true"]')).not.toBeNull()
    expect(wrapper.text()).toBe('')
    expect(source).toMatch(/\.ui-stars__star\s*\{[^}]*color:\s*var\(--accent\);/)
  })
})
