import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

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

// FR-BID-01.27 loop: 1200 이상 · 4장 이상이면 앞에 마지막 2장 · 뒤에 처음 5장을 꾸밈으로 덧붙여 양옆 카드가 보이고 끝없이 이어진다.
// 크기는 형제 순서로 정한다 (카드 하나 350, 보이는 폭 1000 = 3장). 진짜 첫 카드는 덧붙인 2장 뒤 → 처음 자리 700.
describe('UiCardRail loop (FR-BID-01.27)', () => {
  const ORIGIN = STEP * 2
  const SETTLE_MS = 150

  function stubLayout({ wide = true } = {}) {
    vi.stubGlobal(
      'matchMedia',
      vi.fn((query) => ({
        // 폭을 숫자로 흉내 내 min-width 값과 비교한다. 좁은 쪽은 1000px(960 이상 · 1200 미만, 지시 14-2)
        matches: Number(/min-width:\s*(\d+)/.exec(query)?.[1] ?? Infinity) <= (wide ? 1920 : 1000),
        addEventListener() {},
        removeEventListener() {},
      })),
    )
    vi.spyOn(HTMLElement.prototype, 'offsetLeft', 'get').mockImplementation(function () {
      return this.parentElement ? Array.from(this.parentElement.children).indexOf(this) * STEP : 0
    })
    vi.spyOn(HTMLElement.prototype, 'offsetWidth', 'get').mockReturnValue(300)
    vi.spyOn(Element.prototype, 'clientWidth', 'get').mockReturnValue(1000)
    vi.spyOn(Element.prototype, 'scrollWidth', 'get').mockImplementation(function () {
      return this.children.length * STEP - 50
    })
    Element.prototype.scrollTo = vi.fn(function ({ left }) {
      this.scrollLeft = left
    })
  }

  afterEach(() => {
    delete Element.prototype.scrollTo
  })

  async function mountLoop(count = 6) {
    wrapper = mount(UiCardRail, {
      props: { label: '테스트 카드 줄', count, loop: true },
      slots: {
        default: Array.from(
          { length: count },
          (_, i) => `<div class="card">카드 ${i + 1}</div>`,
        ).join(''),
        clone: ({ index }) => `복제 ${index + 1}`,
      },
      attachTo: document.body,
    })
    await flushPromises()
    return wrapper.find('.ui-card-rail__track').element
  }

  const clones = () => wrapper.findAll('[data-testid="rail-clone"]')
  const calls = (track) => track.scrollTo.mock.calls.map(([arg]) => arg)

  it('앞에 마지막 2장 · 뒤에 처음 5장이 누를 수 없는 꾸밈으로 붙고, 처음에는 진짜 첫 카드가 본문 왼쪽에 온다', async () => {
    stubLayout()
    const track = await mountLoop()

    expect(wrapper.find('.ui-card-rail').classes()).toContain('ui-card-rail--loop')
    expect(clones().map((c) => c.text())).toEqual([
      '복제 5',
      '복제 6',
      '복제 1',
      '복제 2',
      '복제 3',
      '복제 4',
      '복제 5',
    ])
    for (const clone of clones()) {
      expect(clone.attributes('aria-hidden')).toBe('true')
      expect(clone.attributes('inert')).toBeDefined()
    }
    expect(Array.from(track.children).map((c) => c.textContent)[2]).toBe('카드 1')
    expect(track.scrollLeft).toBe(ORIGIN)
    expect(wrapper.find('[data-testid="rail-page"]').text()).toBe('01 / 02')
  })

  it('마지막 카드 다음은 앞으로 한 장 넘어가(덧붙인 처음 카드) 멈춘 뒤 같은 모양의 처음 자리로 순간 옮긴다', async () => {
    stubLayout()
    vi.useFakeTimers()
    const track = await mountLoop()
    track.scrollTo.mockClear()

    await vi.advanceTimersByTimeAsync(AUTO_MS * 6)
    expect(calls(track).map((c) => c.left)).toEqual(
      [1, 2, 3, 4, 5, 6].map((n) => ORIGIN + n * STEP),
    )
    expect(calls(track).every((c) => c.behavior === 'smooth')).toBe(true)

    await wrapper.find('.ui-card-rail__track').trigger('scroll')
    await vi.advanceTimersByTimeAsync(SETTLE_MS)
    expect(calls(track).at(-1)).toEqual({ left: ORIGIN, behavior: 'instant' })
    expect(track.scrollLeft).toBe(ORIGIN)
    expect(wrapper.find('[data-testid="rail-page"]').text()).toBe('01 / 02')
  })

  it('덧붙인 처음 카드 자리에서 바로 다음 넘김이 오면, 처음 자리로 옮긴 뒤 두 번째 카드로 간다 (덧붙인 카드 끝으로 가지 않는다)', async () => {
    stubLayout()
    vi.useFakeTimers()
    const track = await mountLoop()

    await vi.advanceTimersByTimeAsync(AUTO_MS * 6)
    expect(track.scrollLeft).toBe(ORIGIN + 6 * STEP)
    track.scrollTo.mockClear()

    await vi.advanceTimersByTimeAsync(AUTO_MS)
    expect(calls(track)).toEqual([
      { left: ORIGIN, behavior: 'instant' },
      { left: ORIGIN + STEP, behavior: 'smooth' },
    ])
  })

  it('첫 카드에서 ←를 누르면 왼쪽 덧붙인 카드(마지막 공고)로 가고, 멈추면 마지막 공고의 진짜 자리로 옮긴다', async () => {
    stubLayout()
    vi.useFakeTimers()
    const track = await mountLoop()

    await wrapper.find('.ui-card-rail__track').trigger('keydown', { key: 'ArrowLeft' })
    expect(track.scrollLeft).toBe(ORIGIN - STEP)
    await wrapper.find('.ui-card-rail__track').trigger('scroll')
    await vi.advanceTimersByTimeAsync(SETTLE_MS)
    expect(track.scrollLeft).toBe(ORIGIN + 5 * STEP)
    expect(wrapper.find('[data-testid="rail-page"]').text()).toBe('02 / 02')
  })

  it.each([
    ['3장 이하', 3, true],
    // 12/09 지시 14-2: 기준을 960 → 1200으로 올려 1000px(전에는 loop)에서 loop가 아닌지 본다
    ['1200 미만(1000px)', 6, false],
  ])('%s이면 덧붙인 카드가 없고 loop가 아니다', async (_, count, wide) => {
    stubLayout({ wide })
    await mountLoop(count)

    expect(clones()).toHaveLength(0)
    expect(wrapper.find('.ui-card-rail').classes()).not.toContain('ui-card-rail--loop')
  })
})
