import { afterEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'

import UiCardRail from '@/components/ui/UiCardRail.vue'

// FR-BID-01.20 A6 가로 카드 줄. jsdom에는 레이아웃이 없어 크기를 가짜로 끼운다:
// 카드 300 + 간격 50 = 한 장 350, 한 번에 3장(보이는 폭 1000), 전체 6장 → 맨 끝은 3장 넘긴 1050.
const STEP = 350
const AUTO_MS = 5000

let wrapper

function define(el, name, value) {
  Object.defineProperty(el, name, { value, configurable: true })
}

function mountRail() {
  wrapper = mount(UiCardRail, {
    props: { label: '테스트 카드 줄', count: 6 },
    slots: {
      default: Array.from({ length: 6 }, (_, i) => `<div class="card">카드 ${i + 1}</div>`).join(
        '',
      ),
    },
    attachTo: document.body,
  })
  const trackWrapper = wrapper.find('.ui-card-rail__track')
  const track = trackWrapper.element
  define(track, 'clientWidth', 1000)
  define(track, 'scrollWidth', 2050)
  Array.from(track.children).forEach((card, i) => {
    define(card, 'offsetLeft', i * STEP)
    define(card, 'offsetWidth', 300)
  })
  track.scrollTo = vi.fn(({ left }) => {
    track.scrollLeft = left
  })
  return { track, trackWrapper }
}

const lefts = (track) => track.scrollTo.mock.calls.map(([arg]) => arg.left)
const pauseButton = () => wrapper.find('.ui-card-rail__pause')

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.useRealTimers()
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
})

describe('UiCardRail (FR-BID-01.20 A6)', () => {
  it('5초마다 한 장씩 넘어가고, 마지막 다음은 처음으로 돌아간다', async () => {
    vi.useFakeTimers()
    const { track } = mountRail()

    await vi.advanceTimersByTimeAsync(AUTO_MS - 1)
    expect(track.scrollTo).not.toHaveBeenCalled()

    await vi.advanceTimersByTimeAsync(1)
    expect(lefts(track)).toEqual([STEP])
    await vi.advanceTimersByTimeAsync(AUTO_MS * 2)
    expect(lefts(track)).toEqual([STEP, STEP * 2, STEP * 3])

    await vi.advanceTimersByTimeAsync(AUTO_MS)
    expect(lefts(track).at(-1)).toBe(0)
  })

  it('마우스를 올리면 멈추고, 뗀 뒤 5초가 지나야 다시 넘어간다', async () => {
    vi.useFakeTimers()
    const { track } = mountRail()
    const root = wrapper.find('.ui-card-rail')

    await root.trigger('mouseenter')
    await vi.advanceTimersByTimeAsync(AUTO_MS * 4)
    expect(track.scrollTo).not.toHaveBeenCalled()

    await root.trigger('mouseleave')
    await vi.advanceTimersByTimeAsync(AUTO_MS - 1)
    expect(track.scrollTo).not.toHaveBeenCalled()
    await vi.advanceTimersByTimeAsync(1)
    expect(lefts(track)).toEqual([STEP])
  })

  it('움직임 줄이기이거나 탭이 안 보일 때는 자동으로 넘기지 않는다', async () => {
    vi.useFakeTimers()
    vi.stubGlobal(
      'matchMedia',
      vi.fn(() => ({ matches: true, addEventListener() {}, removeEventListener() {} })),
    )
    const reduced = mountRail()
    await vi.advanceTimersByTimeAsync(AUTO_MS * 3)
    expect(reduced.track.scrollTo).not.toHaveBeenCalled()
    wrapper.unmount()
    vi.unstubAllGlobals()

    vi.spyOn(document, 'hidden', 'get').mockReturnValue(true)
    const hidden = mountRail()
    await vi.advanceTimersByTimeAsync(AUTO_MS * 3)
    expect(hidden.track.scrollTo).not.toHaveBeenCalled()
  })

  it('일시정지 버튼은 이름이 「자동 넘김 멈춤」 ↔ 「자동 넘김 재생」으로 바뀌고, 멈춘 동안은 넘어가지 않는다', async () => {
    vi.useFakeTimers()
    const { track } = mountRail()
    expect(pauseButton().attributes('aria-label')).toBe('자동 넘김 멈춤')

    await pauseButton().trigger('click')
    expect(pauseButton().attributes('aria-label')).toBe('자동 넘김 재생')
    await vi.advanceTimersByTimeAsync(AUTO_MS * 4)
    expect(track.scrollTo).not.toHaveBeenCalled()

    await pauseButton().trigger('click')
    expect(pauseButton().attributes('aria-label')).toBe('자동 넘김 멈춤')
    await vi.advanceTimersByTimeAsync(AUTO_MS)
    expect(lefts(track)).toEqual([STEP])
  })

  it('카드 줄이 초점을 받고, ←/→로 한 장씩 움직이며 「01 / 02」 · 막대가 있다', async () => {
    const { track, trackWrapper } = mountRail()
    expect(trackWrapper.attributes('tabindex')).toBe('0')
    expect(trackWrapper.attributes('aria-label')).toBe('테스트 카드 줄')
    expect(wrapper.find('[data-testid="rail-page"]').text()).toBe('01 / 02')
    expect(wrapper.find('[data-testid="rail-bar"]').exists()).toBe(true)

    await trackWrapper.trigger('keydown', { key: 'ArrowRight' })
    await trackWrapper.trigger('keydown', { key: 'ArrowRight' })
    expect(lefts(track)).toEqual([STEP, STEP * 2])

    await trackWrapper.trigger('keydown', { key: 'ArrowLeft' })
    expect(lefts(track).at(-1)).toBe(STEP)
  })
})
