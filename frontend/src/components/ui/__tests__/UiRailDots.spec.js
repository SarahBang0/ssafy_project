import { afterEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'

import UiRailDots from '../UiRailDots.vue'

// FR-BID-01.45: 가는 선 + 청록 원 손잡이. 선 폭 150 · 원 반지름 11 · 양 끝 여백 13 → 4칸이면 중심 x = 13, 54.33, 95.67, 137 (간격 124/3).
let wrapper

function mountDots(props = {}) {
  wrapper = mount(UiRailDots, { props: { count: 4, index: 0, ...props } })
  return wrapper
}

const knob = () => wrapper.find('button.ui-rail-dots__knob')
const line = () => wrapper.find('[role="slider"]')

// jsdom에는 레이아웃이 없어 선의 화면 자리를 x 100부터 150px로 가짜로 준다
function stubLine() {
  vi.spyOn(Element.prototype, 'getBoundingClientRect').mockReturnValue({
    left: 100,
    top: 0,
    width: 150,
    height: 30,
    right: 250,
    bottom: 30,
    x: 100,
    y: 0,
  })
}

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.restoreAllMocks()
})

describe('UiRailDots (FR-BID-01.45)', () => {
  it('원 버튼 이름이 멈춤 ↔ 재생으로 바뀌고, 누르면 toggle을 알린다 (aria-pressed는 없다)', async () => {
    mountDots()
    expect(knob().attributes('aria-label')).toBe('자동 넘김 멈춤')
    expect(knob().attributes('aria-pressed')).toBeUndefined()
    expect(knob().find('.ui-rail-dots__icon--pause').exists()).toBe(true)

    await knob().trigger('click')
    expect(wrapper.emitted('toggle')).toHaveLength(1)
    // 선 누르기로 번지지 않는다
    expect(wrapper.emitted('select')).toBeUndefined()

    await wrapper.setProps({ paused: true })
    expect(knob().attributes('aria-label')).toBe('자동 넘김 재생')
    expect(knob().find('.ui-rail-dots__icon--play').exists()).toBe(true)
    expect(knob().find('.ui-rail-dots__icon--pause').exists()).toBe(false)
  })

  it('선을 누르면 누른 자리에서 가장 가까운 칸을 알리고, 지금 칸이면 알리지 않는다', async () => {
    stubLine()
    mountDots({ index: 1 })

    // 선 안 x = 105 → 세 번째 칸(중심 95.67)
    await line().trigger('click', { clientX: 205 })
    expect(wrapper.emitted('select')).toEqual([[2]])

    // x = 60 → 두 번째 칸(지금 칸)
    await line().trigger('click', { clientX: 160 })
    expect(wrapper.emitted('select')).toHaveLength(1)

    // 양 끝 밖은 첫 · 마지막 칸으로
    await line().trigger('click', { clientX: 102 })
    await line().trigger('click', { clientX: 249 })
    expect(wrapper.emitted('select').slice(1)).toEqual([[0], [3]])
  })

  it('선은 초점을 받는 slider이고 ←/→로 이웃 칸을 알린다 (끝에서 멈춘다)', async () => {
    mountDots({ index: 1 })
    expect(line().attributes('tabindex')).toBe('0')
    expect(line().attributes('aria-label')).toBe('카드 위치')

    await line().trigger('keydown', { key: 'ArrowRight' })
    await line().trigger('keydown', { key: 'ArrowLeft' })
    expect(wrapper.emitted('select')).toEqual([[2], [0]])

    await wrapper.setProps({ index: 0 })
    await line().trigger('keydown', { key: 'ArrowLeft' })
    await wrapper.setProps({ index: 3 })
    await line().trigger('keydown', { key: 'ArrowRight' })
    expect(wrapper.emitted('select')).toHaveLength(2)
  })

  it('slider 값 글자는 「2 / 4」이고 min · max · now가 칸 번호를 따라간다', async () => {
    mountDots({ index: 1 })
    expect(line().attributes()).toMatchObject({
      'aria-valuemin': '1',
      'aria-valuemax': '4',
      'aria-valuenow': '2',
      'aria-valuetext': '2 / 4',
    })

    await wrapper.setProps({ index: 3 })
    expect(line().attributes('aria-valuetext')).toBe('4 / 4')
  })

  it('원 덩어리와 원 버튼이 칸 번호에 따라 선 위를 옮겨 간다 (양 끝에서 잘리지 않는다)', async () => {
    mountDots()
    const shape = () => wrapper.find('.ui-rail-dots__shape').attributes('style')
    expect(shape()).toContain('translate(13px')
    expect(knob().attributes('style')).toContain('translateX(2px)')

    await wrapper.setProps({ index: 2 })
    expect(shape()).toMatch(/translate\(95\.66\d*px, 15px\)/)
    expect(knob().attributes('style')).toMatch(/translateX\(84\.66\d*px\)/)

    await wrapper.setProps({ index: 3 })
    expect(shape()).toContain('translate(137px')
  })

  it('칸이 하나면 원이 선 가운데에 놓인다', () => {
    mountDots({ count: 1 })
    expect(wrapper.find('.ui-rail-dots__shape').attributes('style')).toContain('translate(75px')
  })
})
