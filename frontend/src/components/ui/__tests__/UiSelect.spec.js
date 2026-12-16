import { afterEach, describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import SearchResultBar from '@/components/SearchResultBar.vue'
import UiSelect from '../UiSelect.vue'

// FR-BID-01.39 정렬 칸 UiSelect (수용 기준 1~4 · 6, 적용처 대표 하나)
const OPTIONS = [
  { value: 'latest', label: '최신순' },
  { value: 'closeAt', label: '마감 임박순' },
  { value: 'price', label: '금액 높은순' },
]

let wrapper
function mountSelect(props = {}) {
  wrapper = mount(UiSelect, {
    props: { modelValue: 'closeAt', options: OPTIONS, ...props },
    attachTo: document.body,
  })
  return wrapper
}
const field = () => wrapper.get('.ui-select__field')
const list = () => wrapper.find('[role="listbox"]')
const options = () => wrapper.findAll('[role="option"]')
const activeId = () => list().attributes('aria-activedescendant')
const activeText = () => wrapper.get(`#${CSS.escape(activeId())}`).text()

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('UiSelect (FR-BID-01.39)', () => {
  it('[1·3] 닫힘: 칸은 고른 항목 이름을 보이는 버튼이고 이름(label, 기본 「정렬」)과 aria가 붙는다', () => {
    mountSelect()

    expect(wrapper.classes()).toContain('ui-select')
    expect(field().element.tagName).toBe('BUTTON')
    expect(field().text()).toBe('마감 임박순')
    expect(field().attributes('aria-label')).toBe('정렬')
    expect(field().attributes('aria-haspopup')).toBe('listbox')
    expect(field().attributes('aria-expanded')).toBe('false')
    expect(list().exists()).toBe(false)
  })

  it('[2·3] 누르면 열리고(목록 · aria-selected · 고른 항목 ✓ · chevron 뒤집힘) 다시 누르면 닫힌다', async () => {
    mountSelect({ label: '종류' })
    await field().trigger('click')

    expect(field().attributes('aria-expanded')).toBe('true')
    expect(field().attributes('aria-label')).toBe('종류')
    expect(options().map((o) => o.text())).toEqual(['최신순', '마감 임박순', '금액 높은순'])
    expect(options().map((o) => o.attributes('aria-selected'))).toEqual(['false', 'true', 'false'])
    expect(options()[1].find('.ui-select__check').exists()).toBe(true)
    expect(options()[0].find('.ui-select__check').exists()).toBe(false)
    expect(wrapper.find('.ui-select__chevron--open').exists()).toBe(true)

    await field().trigger('click')
    expect(list().exists()).toBe(false)
    expect(wrapper.find('.ui-select__chevron--open').exists()).toBe(false)
  })

  it('[3] 칸에서 Enter · Space · ↓를 누르면 열리고 고른 항목이 활성이 되며 초점이 목록으로 간다', async () => {
    mountSelect()

    for (const key of ['Enter', ' ', 'ArrowDown']) {
      await field().trigger('keydown', { key })
      expect(list().exists()).toBe(true)
      expect(activeText()).toBe('마감 임박순')
      expect(document.activeElement).toBe(list().element)
      await list().trigger('keydown', { key: 'Escape' })
    }
  })

  it('[3] ↑↓로 항목을 옮기고(끝에서 멈춤) Enter로 고르면 알리고 닫히며 초점은 칸으로 돌아온다', async () => {
    mountSelect()
    await field().trigger('keydown', { key: 'ArrowDown' })

    await list().trigger('keydown', { key: 'ArrowDown' })
    await list().trigger('keydown', { key: 'ArrowDown' })
    expect(activeText()).toBe('금액 높은순')
    await list().trigger('keydown', { key: 'ArrowUp' })
    await list().trigger('keydown', { key: 'ArrowUp' })
    await list().trigger('keydown', { key: 'ArrowUp' })
    expect(activeText()).toBe('최신순')

    await list().trigger('keydown', { key: 'Enter' })

    expect(wrapper.emitted('update:modelValue')).toEqual([['latest']])
    expect(list().exists()).toBe(false)
    expect(document.activeElement).toBe(field().element)
  })

  it('[3] Esc는 고르지 않고 닫고 초점은 칸으로 돌아온다', async () => {
    mountSelect()
    await field().trigger('keydown', { key: 'Enter' })
    await list().trigger('keydown', { key: 'ArrowDown' })

    await list().trigger('keydown', { key: 'Escape' })

    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(list().exists()).toBe(false)
    expect(document.activeElement).toBe(field().element)
  })

  it('[3] 바깥을 누르거나 초점이 나가면 고르지 않고 닫힌다', async () => {
    mountSelect()
    await field().trigger('click')
    document.body.dispatchEvent(new Event('pointerdown', { bubbles: true }))
    await wrapper.vm.$nextTick()
    expect(list().exists()).toBe(false)

    await field().trigger('click')
    expect(list().exists()).toBe(true)
    await list().trigger('focusout', { relatedTarget: document.body })
    expect(list().exists()).toBe(false)
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
  })

  it('[3] 마우스로 다른 항목을 누르면 고르고 닫는다. 같은 항목이면 알리지 않는다', async () => {
    mountSelect()
    await field().trigger('click')
    await options()[2].trigger('click')
    expect(wrapper.emitted('update:modelValue')).toEqual([['price']])
    expect(list().exists()).toBe(false)

    await field().trigger('click')
    await options()[1].trigger('click')
    expect(wrapper.emitted('update:modelValue')).toHaveLength(1)
    expect(list().exists()).toBe(false)
  })

  it('[6] 목록이 화면 오른쪽을 넘으면 목록 오른쪽을 칸 오른쪽에 맞춘다', async () => {
    mountSelect()
    wrapper.element.getBoundingClientRect = () => ({ left: document.documentElement.clientWidth })
    const original = Object.getOwnPropertyDescriptor(HTMLElement.prototype, 'offsetWidth')
    Object.defineProperty(HTMLElement.prototype, 'offsetWidth', {
      configurable: true,
      get: () => 160,
    })
    try {
      await field().trigger('click')
      await wrapper.vm.$nextTick()
      expect(list().classes()).toContain('ui-select__list--end')
    } finally {
      Object.defineProperty(HTMLElement.prototype, 'offsetWidth', original)
    }
  })

  it('[5] 적용처 대표: 공고 검색 결과 줄의 정렬 칸은 UiSelect다', () => {
    wrapper = mount(SearchResultBar, { props: { sort: 'latest', totalCount: 3 } })

    expect(wrapper.findComponent(UiSelect).exists()).toBe(true)
    expect(wrapper.find('select').exists()).toBe(false)
  })

  // FR-MYPAGE-01.22 (3차 시안 Z12) 테두리형
  it('[FR-MYPAGE-01.22 8] variant="outlined"는 칸 안 작은 라벨 + 값 + SVG 꺾쇠, 고른 항목에 SVG ✓, 폭은 width로 바꾼다. 기본 모양은 그대로다', async () => {
    mountSelect({ variant: 'outlined', fieldLabel: '종류', label: '종류', width: 140 })

    expect(wrapper.classes()).toContain('ui-select--outlined')
    expect(wrapper.attributes('style')).toContain('--ui-select-w: 140px')
    expect(wrapper.get('.ui-select__field-label').text()).toBe('종류')
    expect(field().text()).toBe('종류마감 임박순')
    expect(field().attributes('aria-label')).toBe('종류')
    expect(field().find('svg.ui-select__chevron').exists()).toBe(true)

    await field().trigger('click')
    expect(field().classes()).toContain('ui-select__field--open')
    const checked = options().filter((o) => o.find('svg.ui-select__check').exists())
    expect(checked.map((o) => o.text())).toEqual(['마감 임박순'])
    wrapper.unmount()

    // 기본형(variant 안 줌)은 라벨 · 테두리형 클래스가 없다
    mountSelect()
    expect(wrapper.classes()).not.toContain('ui-select--outlined')
    expect(wrapper.find('.ui-select__field-label').exists()).toBe(false)
  })
})
