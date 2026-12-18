import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import UiHeart from '@/components/ui/UiHeart.vue'
import heartSource from '@/components/ui/UiHeart.vue?raw'

// FR-WATCH-01.8 (디자이너 검수): 찜 하트는 상자 없이 청록 하트만. 찜 안 함 = 선 하트, 찜 함 = 채운 하트
describe('UiHeart (FR-WATCH-01.8)', () => {
  it('찜 안 함은 선 하트(Heart fill=none), 찜 함은 같은 하트에 fill=currentColor', async () => {
    const wrapper = mount(UiHeart, { props: { watched: false }, attrs: { 'aria-label': '찜하기' } })
    expect(wrapper.find('svg.lucide-heart[fill="none"]').exists()).toBe(true)
    expect(wrapper.find('svg.lucide-heart[fill="currentColor"]').exists()).toBe(false)

    await wrapper.setProps({ watched: true })
    expect(wrapper.find('svg.lucide-heart[fill="currentColor"]').exists()).toBe(true)
    expect(wrapper.find('svg.lucide-heart[fill="none"]').exists()).toBe(false)
  })

  it('누르면 click이 올라가고, 요청 중이면 aria-busy, 이름은 그대로 넘어간다', async () => {
    const wrapper = mount(UiHeart, { props: { busy: true }, attrs: { 'aria-label': '찜 해제' } })

    await wrapper.trigger('click')

    expect(wrapper.emitted('click')).toHaveLength(1)
    expect(wrapper.attributes('aria-busy')).toBe('true')
    expect(wrapper.attributes('aria-label')).toBe('찜 해제')
  })

  it('색은 청록(--accent-strong)이고 빨간 --like는 쓰지 않는다', () => {
    expect(heartSource).toContain('var(--accent-strong)')
    expect(heartSource).not.toContain('var(--like)')
  })
})
