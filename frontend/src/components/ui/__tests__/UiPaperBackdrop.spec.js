import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import UiPaperBackdrop from '@/components/ui/UiPaperBackdrop.vue'

// FR-BID-03.22 9번: 상세 화면 뒤 종이 배경 (공통 부품). 모양(흰색 → 투명 그라데이션)은 화면으로 본다
describe('UiPaperBackdrop', () => {
  it('안에 둔 내용을 그대로 그리고 class를 받는다', () => {
    const wrapper = mount(UiPaperBackdrop, {
      slots: { default: '<p class="inside">본문</p>' },
      attrs: { class: 'extra' },
    })

    expect(wrapper.classes()).toEqual(expect.arrayContaining(['ui-paper', 'extra']))
    expect(wrapper.find('.inside').text()).toBe('본문')
  })
})
