import { afterEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'

import UiRailDots from '../UiRailDots.vue'
import dotsSource from '../UiRailDots.vue?raw'

// FR-BID-01.54 (#1619 리뷰 약속): 청록 원(재생/멈춤 버튼)을 잡고 끌어도 선처럼 움직인다. 4px 미만이면 지금처럼 누르기(toggle).
// 선 폭 150 · 원 반지름 11 · 양 끝 여백 13 → 4칸이면 중심 x = 13, 54.33, 95.67, 137.
// jsdom에 선의 화면 자리가 없어 x 100부터 150px로 가짜로 준다 (선 안 x = clientX - 100). 원 위치도 같은 선 기준으로 계산한다
let wrapper

function mountDots(props = {}) {
  wrapper = mount(UiRailDots, { props: { count: 4, index: 0, ...props } })
  return wrapper
}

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

// 브라우저 순서: pointerdown → pointermove … → pointerup → click (버튼). jsdom은 click을 만들지 않아 놓은 뒤 직접 보낸다
const down = (x) => knob().trigger('pointerdown', { clientX: x, pointerId: 7, button: 0 })
const move = (x) => knob().trigger('pointermove', { clientX: x, pointerId: 7 })
const up = async (x) => {
  await knob().trigger('pointerup', { clientX: x, pointerId: 7 })
  await knob().trigger('click', { clientX: x })
}

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.restoreAllMocks()
})

describe('UiRailDots 원 잡고 끌기 (FR-BID-01.54)', () => {
  it('[1] 원을 잡고 끌면 지나는 칸마다 select를 알리고, 되돌아오면 다시 알린다', async () => {
    stubLine()
    mountDots()

    await down(113) // 첫 칸 원 중심
    await move(160) // 선 안 x 60 → 두 번째 칸
    await move(205) // 105 → 세 번째 칸
    await move(160) // 되돌아와 두 번째 칸
    await up(160)

    expect(selects()).toEqual([1, 2, 1])
  })

  it('[1] 끄는 동안 원이 포인터 x를 칸 사이에서도 따라가고(움직임 효과 끔), 놓으면 칸 자리로 붙는다', async () => {
    stubLine()
    mountDots()

    await down(113)
    await move(180) // 선 안 x 80 (칸 사이)
    expect(wrapper.find('.ui-rail-dots').classes()).toContain('ui-rail-dots--dragging')
    expect(knob().attributes('style')).toContain('translateX(69px)')
    expect(wrapper.find('.ui-rail-dots__shape').attributes('style')).toContain('translate(80px')

    await move(400) // 선 밖으로 끌어도 선 안에 머문다
    expect(knob().attributes('style')).toContain('translateX(126px)')
    await wrapper.setProps({ index: 3 })
    await up(400)
    expect(wrapper.find('.ui-rail-dots').classes()).not.toContain('ui-rail-dots--dragging')
    expect(knob().attributes('style')).toContain('translateX(126px)')
  })

  it('[1] 원 끌기를 시작하면 drag-start, 놓거나 취소하면 drag-end를 한 번씩 알린다', async () => {
    stubLine()
    mountDots()

    await down(113)
    await move(115) // 2px: 아직 끌기 아님
    expect(wrapper.emitted('drag-start')).toBeUndefined()
    await move(160)
    await move(205)
    expect(wrapper.emitted('drag-start')).toHaveLength(1)
    await up(205)
    expect(wrapper.emitted('drag-end')).toHaveLength(1)

    await down(205)
    await move(160)
    await knob().trigger('pointercancel', { pointerId: 7 })
    expect(wrapper.emitted('drag-start')).toHaveLength(2)
    expect(wrapper.emitted('drag-end')).toHaveLength(2)
    expect(wrapper.find('.ui-rail-dots').classes()).not.toContain('ui-rail-dots--dragging')
  })

  it('[1] 원을 누르면 포인터를 원에 붙잡아, 원 밖으로 나가도 계속 따라간다', async () => {
    stubLine()
    mountDots()
    const capture = vi.fn()
    knob().element.setPointerCapture = capture

    await down(113)

    expect(capture).toHaveBeenCalledWith(7)
  })

  it('[1] 4px 움직이면 끌기다: 원이 따라가고 놓은 뒤 toggle은 나가지 않는다', async () => {
    stubLine()
    mountDots()

    await down(113)
    await move(117)
    expect(wrapper.find('.ui-rail-dots').classes()).toContain('ui-rail-dots--dragging')
    await up(117)

    expect(wrapper.emitted('drag-start')).toHaveLength(1)
    expect(wrapper.emitted('toggle')).toBeUndefined()
  })

  it('[2] 3px 움직임은 짧게 누르기다: toggle 한 번, select · drag 알림 없음', async () => {
    stubLine()
    mountDots()

    await down(113)
    await move(116)
    await up(116)

    expect(wrapper.emitted('toggle')).toHaveLength(1)
    expect(wrapper.emitted('select')).toBeUndefined()
    expect(wrapper.emitted('drag-start')).toBeUndefined()
  })

  it('[2] 끌고 놓은 다음 다시 짧게 누르면 그때는 toggle이 한 번 나간다', async () => {
    stubLine()
    mountDots()

    await down(113)
    await move(160)
    await up(160)
    expect(wrapper.emitted('toggle')).toBeUndefined()

    await down(154)
    await up(154)
    expect(wrapper.emitted('toggle')).toHaveLength(1)
  })

  it('[3] 원도 터치로 끌 때 브라우저가 가로채지 않는다 (touch-action: none)', () => {
    const style = dotsSource.slice(dotsSource.indexOf('<style'))
    // `.ui-rail-dots__knob { … }` 규칙들 (다른 선택자와 묶인 것 포함) 중 하나에 있으면 된다
    const bodies = [...style.matchAll(/\n\.ui-rail-dots__knob\s*\{([^}]*)\}/g)].map((m) => m[1])
    expect(bodies.length).toBeGreaterThan(0)
    expect(bodies.join('\n')).toMatch(/touch-action:\s*none/)
  })
})
