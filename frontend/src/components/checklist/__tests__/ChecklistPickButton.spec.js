import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import ChecklistPickButton from '@/components/checklist/ChecklistPickButton.vue'

// FR-PLAN-06 담기 버튼 (06.5 · 06.6 공용)
describe('ChecklistPickButton', () => {
  it('0개면 꺼지고 개수를 보이지 않는다', () => {
    const wrapper = mount(ChecklistPickButton, { props: { count: 0 } })
    expect(wrapper.attributes('disabled')).toBeDefined()
    expect(wrapper.text()).toBe('고른 항목 체크리스트에 담기')
  })

  it('고른 개수를 보이고 누르면 pick을 올린다', async () => {
    const wrapper = mount(ChecklistPickButton, { props: { count: 3 } })
    expect(wrapper.text().replace(/\s+/g, ' ')).toBe('고른 항목 체크리스트에 담기 (3)')
    await wrapper.trigger('click')
    expect(wrapper.emitted('pick')).toHaveLength(1)
  })

  it('요청 중이면 꺼진다', () => {
    const wrapper = mount(ChecklistPickButton, { props: { count: 2, sending: true } })
    expect(wrapper.attributes('disabled')).toBeDefined()
  })

  it('block이면 전체 폭이다', () => {
    const wrapper = mount(ChecklistPickButton, { props: { count: 1, block: true } })
    expect(wrapper.classes()).toContain('v-btn--block')
  })
})
