import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import UiAvatar from '@/components/ui/UiAvatar.vue'
import UiDday from '@/components/ui/UiDday.vue'
import UiStars from '@/components/ui/UiStars.vue'
import UiTabs from '@/components/ui/UiTabs.vue'
import tabsSource from '@/components/ui/UiTabs.vue?raw'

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

  // FR-MYPAGE-01.34 (테스트는 CSS를 그리지 않아 스타일 글자를 읽는다)
  it('탭은 sortRow면 정렬 칸 줄 클래스를 붙이고, 초점 테두리와 좁은 폭 정렬 칸 규칙을 갖는다', () => {
    const props = { label: '구분', modelValue: 'a', tabs: [{ key: 'a', label: '가' }] }
    expect(mount(UiTabs, { props }).classes()).not.toContain('ui-tabs--sort-row')
    expect(mount(UiTabs, { props: { ...props, sortRow: true } }).classes()).toContain(
      'ui-tabs--sort-row',
    )

    expect(tabsSource).toMatch(
      /\.ui-tabs__tab:focus-visible \{\s*outline: 2px solid var\(--accent-strong\);\s*outline-offset: 2px;\s*border-radius: var\(--radius-sm\) var\(--radius-sm\) 0 0;/,
    )
    expect(tabsSource).toMatch(/\.ui-tabs--sort-row :deep\(\.ui-select\) \{\s*margin-bottom: 12px;/)
    const narrow = tabsSource.slice(tabsSource.indexOf('@media (max-width: 599.98px)'))
    expect(narrow).toMatch(
      /:deep\(\.ui-select--outlined \.ui-select__field\) \{\s*height: 34px;\s*padding: 0 6px 0 8px;\s*font-size: 13px;/,
    )
    expect(narrow).toMatch(/\.ui-tabs--sort-row \.ui-tabs__list \{\s*gap: 14px;/)
    expect(narrow).not.toMatch(/flex-wrap/)
  })

  it('탭 선은 줄 바닥에서 회색 선을 덮는 ::after의 둥근 3px이고, 고르면 펼쳐지며 동작 줄이기면 바로 보인다 (FR-NOTI-02.12)', () => {
    const style = tabsSource.split('<style scoped>')[1]
    expect(style).not.toMatch(/border-bottom: 2px|border-bottom-color/)
    expect(style).toMatch(/\.ui-tabs__list \{\s*display: flex;\s*align-self: flex-end;/)
    expect(style).toMatch(/\.ui-tabs__tab \{\s*position: relative;\s*padding: 0 2px 14px;/)
    expect(style).toMatch(
      /\.ui-tabs__tab::after \{[^}]*bottom: -1px;\s*height: 3px;\s*border-radius: 999px;\s*background: var\(--accent-strong\);\s*opacity: 0;\s*transform: scaleX\(0\.6\);\s*transition:\s*opacity 160ms var\(--ease-menu\),\s*transform 160ms var\(--ease-menu\);/,
    )
    expect(style).toMatch(
      /\.ui-tabs__tab--active::after \{\s*opacity: 1;\s*transform: scaleX\(1\);/,
    )
    expect(style).toMatch(
      /prefers-reduced-motion: reduce\) \{\s*\.ui-tabs__tab::after \{\s*transition: none;\s*transform: none;/,
    )
  })
})
