import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import UiInfoNote from '@/components/ui/UiInfoNote.vue'

// FR-REVIEW-04.10 안내 한 줄 부품
describe('UiInfoNote', () => {
  it('안내 아이콘은 읽기 프로그램에서 숨기고 문구를 그대로 보인다', () => {
    const wrapper = mount(UiInfoNote, { slots: { default: '안내 문구입니다' } })

    const icon = wrapper.find('.v-icon')
    expect(icon.classes()).toContain('mdi-information-outline')
    expect(icon.attributes('aria-hidden')).toBe('true')
    expect(wrapper.text()).toBe('안내 문구입니다')
  })
})
