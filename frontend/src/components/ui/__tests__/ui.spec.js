import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import UiAvatar from '@/components/ui/UiAvatar.vue'
import UiDday from '@/components/ui/UiDday.vue'
import UiStars from '@/components/ui/UiStars.vue'
import UiTabs from '@/components/ui/UiTabs.vue'

const NOW = new Date('2026-12-08T10:00:00+09:00')

describe('공통 부품', () => {
  it.each([
    ['2026-12-11T10:00:00+09:00', 'D-3', 'ui-chip--accent'],
    ['2026-12-12T10:00:00+09:00', 'D-4', 'ui-chip--ink'],
    ['2026-12-07T10:00:00+09:00', '마감', 'ui-chip--line'],
  ])('D-day 칩 %s → %s (%s)', (closeAt, text, cls) => {
    const wrapper = mount(UiDday, { props: { closeAt, now: NOW } })

    expect(wrapper.text()).toBe(text)
    expect(wrapper.find('.ui-chip').classes()).toContain(cls)
  })

  it('별점은 반올림한 개수만 채우고 점수를 읽어 준다', () => {
    const wrapper = mount(UiStars, { props: { value: 4.3, showValue: true } })

    expect(wrapper.findAll('.ui-stars__star--on')).toHaveLength(4)
    expect(wrapper.text()).toBe('4.3')
    expect(wrapper.attributes('aria-label')).toBe('별점 5점 중 4.3점')
  })

  it('아바타는 「(주)」를 건너뛴 첫 글자다', () => {
    expect(mount(UiAvatar, { props: { name: '(주)한빛소프트' } }).text()).toBe('한')
  })

  it('탭은 고른 탭에 aria-selected를 주고 누르면 key를 올린다', async () => {
    const wrapper = mount(UiTabs, {
      props: {
        label: '구분',
        modelValue: 'a',
        tabs: [
          { key: 'a', label: '가', count: 2 },
          { key: 'b', label: '나' },
        ],
      },
    })
    expect(wrapper.find('[data-tab="a"]').attributes('aria-selected')).toBe('true')

    await wrapper.find('[data-tab="b"]').trigger('click')
    expect(wrapper.emitted('update:modelValue')).toEqual([['b']])
  })
})
