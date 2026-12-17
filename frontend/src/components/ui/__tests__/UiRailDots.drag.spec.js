import { afterEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'

import UiRailDots from '../UiRailDots.vue'
import dotsSource from '../UiRailDots.vue?raw'

// FR-BID-01.50: 진행 막대 끌기 · Home/End · 낭독기 이름. 선 폭 150 · 원 반지름 11 · 양 끝 여백 13 → 4칸이면 중심 x = 13, 54.33, 95.67, 137.
// jsdom에 선의 화면 자리가 없어 x 100부터 150px로 가짜로 준다 (선 안 x = clientX - 100).
let wrapper

function mountDots(props = {}) {
  wrapper = mount(UiRailDots, { props: { count: 4, index: 0, ...props } })
  return wrapper
}

const line = () => wrapper.find('[role="slider"]')
const knob = () => wrapper.find('button.ui-rail-dots__knob')
const selects = () => (wrapper.emitted('select') ?? []).map(([i]) => i)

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

// jsdom에 PointerEvent가 없을 수 있어 trigger로 보내고, 포인터 번호를 붙인다
const down = (x) => line().trigger('pointerdown', { clientX: x, pointerId: 1, button: 0 })
const move = (x) => line().trigger('pointermove', { clientX: x, pointerId: 1 })
const up = (x) => line().trigger('pointerup', { clientX: x, pointerId: 1 })

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.restoreAllMocks()
})

describe('UiRailDots 끌기 (FR-BID-01.50 2)', () => {
  it('끄는 동안 지나는 칸마다 select를 바로 알리고, 되돌아오면 다시 알린다', async () => {
    stubLine()
    mountDots()

    await down(113)
    await move(160) // 선 안 x 60 → 두 번째 칸
    await move(205) // 105 → 세 번째 칸
    await move(207) // 같은 칸이면 다시 알리지 않는다
    await move(160) // 되돌아와 두 번째 칸
    await up(160)

    expect(selects()).toEqual([1, 2, 1])
  })

  it('끄는 동안 원은 포인터 x를 칸 사이에서도 따라가고 움직임 효과를 끈다, 놓으면 칸 자리로 붙는다', async () => {
    stubLine()
    mountDots()

    await down(113)
    await move(180) // 선 안 x 80 (칸 사이)
    expect(wrapper.find('.ui-rail-dots').classes()).toContain('ui-rail-dots--dragging')
    expect(knob().attributes('style')).toContain('translateX(69px)')
    expect(wrapper.find('.ui-rail-dots__shape').attributes('style')).toContain('translate(80px')

    // 양 끝 밖으로 끌어도 원은 선 안에 머문다
    await move(400)
    expect(knob().attributes('style')).toContain('translateX(126px)')
    await move(0)
    expect(knob().attributes('style')).toContain('translateX(2px)')

    // 부모가 마지막 select(3번 칸)를 반영한 뒤 놓으면 그 칸 중심에 붙는다
    await move(400)
    await wrapper.setProps({ index: 3 })
    await up(400)
    expect(wrapper.find('.ui-rail-dots').classes()).not.toContain('ui-rail-dots--dragging')
    expect(knob().attributes('style')).toContain('translateX(126px)')
  })

  it('끌기를 시작하면 drag-start, 놓으면 drag-end를 한 번씩 알린다 (취소해도 끝낸다)', async () => {
    stubLine()
    mountDots()

    await down(113)
    expect(wrapper.emitted('drag-start')).toBeUndefined()
    await move(160)
    await move(205)
    expect(wrapper.emitted('drag-start')).toHaveLength(1)
    expect(wrapper.emitted('drag-end')).toBeUndefined()
    await up(205)
    expect(wrapper.emitted('drag-end')).toHaveLength(1)

    await down(113)
    await move(160)
    await line().trigger('pointercancel', { pointerId: 1 })
    expect(wrapper.emitted('drag-start')).toHaveLength(2)
    expect(wrapper.emitted('drag-end')).toHaveLength(2)
    expect(wrapper.find('.ui-rail-dots').classes()).not.toContain('ui-rail-dots--dragging')
  })

  it('누르면 포인터를 선에 붙잡아 선 밖으로 나가도 계속 따라간다', async () => {
    stubLine()
    mountDots()
    const capture = vi.fn()
    line().element.setPointerCapture = capture

    await down(113)

    expect(capture).toHaveBeenCalledWith(1)
  })

  it('6px 미만 움직임은 끌기가 아니라 누르기다: 누른 칸으로 한 번만 간다', async () => {
    stubLine()
    mountDots({ index: 0 })

    await down(205)
    await move(208)
    await up(208)
    await line().trigger('click', { clientX: 208 })

    expect(wrapper.emitted('drag-start')).toBeUndefined()
    expect(wrapper.emitted('drag-end')).toBeUndefined()
    expect(selects()).toEqual([2])
  })

  it('끌고 놓은 뒤 이어서 오는 click은 또 칸을 옮기지 않는다 (그 다음 누르기는 정상)', async () => {
    stubLine()
    mountDots()

    await down(113)
    await move(160)
    await move(205)
    await up(205)
    // 끌고 놓은 자리와 다른 곳(마지막 칸 자리)으로 click이 와도 무시한다
    await line().trigger('click', { clientX: 249 })
    expect(selects()).toEqual([1, 2])

    await wrapper.setProps({ index: 2 })
    await line().trigger('click', { clientX: 102 })
    expect(selects()).toEqual([1, 2, 0])
  })

  it('칸이 하나면 끌어도 알리지 않는다', async () => {
    stubLine()
    mountDots({ count: 1 })

    await down(113)
    await move(200)
    await up(200)

    expect(selects()).toEqual([])
  })

  it('선은 세로 스크롤을 가로채지 않도록 touch-action: none이다', () => {
    expect(dotsSource).toMatch(/\.ui-rail-dots__line\s*\{[^}]*touch-action:\s*none/)
  })
})

describe('UiRailDots 키보드 · 이름 (FR-BID-01.50 3 4)', () => {
  it('Home은 처음 칸, End는 마지막 칸으로 가고 이미 거기면 알리지 않는다', async () => {
    mountDots({ index: 2 })

    await line().trigger('keydown', { key: 'Home' })
    await line().trigger('keydown', { key: 'End' })
    expect(selects()).toEqual([0, 3])

    await wrapper.setProps({ index: 0 })
    await line().trigger('keydown', { key: 'Home' })
    await wrapper.setProps({ index: 3 })
    await line().trigger('keydown', { key: 'End' })
    expect(selects()).toEqual([0, 3])
  })

  it('낭독기 이름은 label로 정하고, 안 주면 「카드 위치」다', () => {
    mountDots()
    expect(line().attributes('aria-label')).toBe('카드 위치')
    wrapper.unmount()

    mountDots({ label: '마감 임박 카드 위치' })
    expect(line().attributes('aria-label')).toBe('마감 임박 카드 위치')
  })
})
