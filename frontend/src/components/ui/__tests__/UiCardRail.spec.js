import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import UiCardRail from '@/components/ui/UiCardRail.vue'
import railSource from '@/components/ui/UiCardRail.vue?raw'

// FR-BID-01.20 A6 가로 카드 줄. jsdom에는 레이아웃이 없어 크기를 가짜로 끼운다:
// 카드 300 + 간격 50 = 한 장 350, 한 번에 3장(보이는 폭 1000), 전체 6장 → 맨 끝은 3장 넘긴 1050.
// 화면 좌표(FR-BID-01.29 마우스 자리)는 줄이 x 0~1000 · y 0~300, 카드 i가 x i×350 − scrollLeft부터 300 · y 0~200이다.
const STEP = 350
const AUTO_MS = 5000

// tokens.css는 ?raw로 읽으면 빈 문자열이라(CSS 처리) 파일로 읽는다
const tokensSource = readFileSync(resolve(cwd(), 'src/styles/tokens.css'), 'utf8')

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

function rect(left, top, width, height) {
  return { left, top, width, height, right: left + width, bottom: top + height, x: left, y: top }
}
// 줄 상자와 카드(줄의 자식) 화면 자리를 가짜로 준다. 그 밖의 요소는 0
function stubRects() {
  vi.spyOn(Element.prototype, 'getBoundingClientRect').mockImplementation(function () {
    if (this.classList.contains('ui-card-rail__track')) return rect(0, 0, 1000, 300)
    const track = this.parentElement
    if (track?.classList.contains('ui-card-rail__track')) {
      const i = Array.from(track.children).indexOf(this)
      return rect(i * STEP - track.scrollLeft, 0, 300, 200)
    }
    return rect(0, 0, 0, 0)
  })
}
// 마우스를 (x, y)로 옮긴다. 브라우저처럼 줄 상자에 들어오는 mouseenter · pointerenter도 함께 보낸다
async function pointAt(x, y) {
  const root = wrapper.find('.ui-card-rail')
  await root.trigger('mouseenter')
  await root.trigger('pointerenter')
  await root.trigger('pointermove', { clientX: x, clientY: y, pointerType: 'mouse' })
}
// FR-BID-01.45: 일시정지 버튼은 원 버튼(.ui-rail-dots__knob), 쪽수 글자는 선 slider의 값 글자다
const pauseButton = () => wrapper.find('.ui-rail-dots__knob')
const dotsText = () => wrapper.find('[role="slider"]').attributes('aria-valuetext')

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

  // FR-BID-01.29 1번: 줄 전체가 아니라 카드 위에서만 멈춘다 (01.20의 「마우스를 올리면 멈춤」을 바꿈)
  it('카드 위에 마우스를 올리면 멈추고, 카드에서 벗어난 뒤 5초가 지나야 다시 넘어간다', async () => {
    vi.useFakeTimers()
    stubRects()
    const { track } = mountRail()

    await pointAt(500, 100)
    await vi.advanceTimersByTimeAsync(AUTO_MS * 4)
    expect(track.scrollTo).not.toHaveBeenCalled()

    // 줄 안의 카드 사이 빈칸으로 (줄 밖으로 나가지 않아도 벗어난 것이다)
    await pointAt(675, 100)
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

  it('원 버튼은 이름이 「자동 넘김 멈춤」 ↔ 「자동 넘김 재생」으로 바뀌고, 멈춘 동안은 넘어가지 않는다', async () => {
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

  it('카드 줄이 초점을 받고, ←/→로 한 장씩 움직이며 선(slider)의 값 글자는 「1 / 4」(맨 왼쪽 카드가 갈 수 있는 4칸)이다', async () => {
    const { track, trackWrapper } = mountRail()
    expect(trackWrapper.attributes('tabindex')).toBe('0')
    expect(trackWrapper.attributes('aria-label')).toBe('테스트 카드 줄')
    expect(dotsText()).toBe('1 / 4')
    expect(wrapper.find('.ui-card-rail__bar, .ui-card-rail__pause').exists()).toBe(false)

    await trackWrapper.trigger('keydown', { key: 'ArrowRight' })
    await trackWrapper.trigger('keydown', { key: 'ArrowRight' })
    expect(lefts(track)).toEqual([STEP, STEP * 2])
    track.scrollLeft = STEP * 2
    await trackWrapper.trigger('scroll')
    expect(dotsText()).toBe('3 / 4')

    await trackWrapper.trigger('keydown', { key: 'ArrowLeft' })
    expect(lefts(track).at(-1)).toBe(STEP)
  })

  // FR-BID-01.45: 선(slider)의 한 자리를 누르면 그 카드가 맨 왼쪽에 오고, 그 뒤 5초를 다시 센다
  it('선에서 칸을 고르면 그 카드 자리로 줄이 옮겨 가고 자동 넘김은 5초를 다시 센다', async () => {
    vi.useFakeTimers()
    const { track } = mountRail()
    await vi.advanceTimersByTimeAsync(AUTO_MS - 1000)

    // 4칸 · 선 폭 150 → 세 번째 칸(index 2) 중심 x = 95.67. 선의 왼쪽을 100으로 가짜로 준다
    vi.spyOn(Element.prototype, 'getBoundingClientRect').mockReturnValue({ left: 100 })
    await wrapper.find('[role="slider"]').trigger('click', { clientX: 196 })
    expect(lefts(track)).toEqual([STEP * 2])

    await vi.advanceTimersByTimeAsync(AUTO_MS - 1)
    expect(lefts(track)).toEqual([STEP * 2])
    await vi.advanceTimersByTimeAsync(1)
    expect(lefts(track)).toEqual([STEP * 2, STEP * 3])
  })
})

// FR-BID-01.50: 진행 막대 이름(dotsLabel, 기본 「카드 위치」) · 끄는 동안 자동 넘김 멈춤(멈춤 버튼 상태는 그대로)
describe('UiCardRail 진행 막대 (FR-BID-01.50)', () => {
  it('막대 이름은 기본 「카드 위치」이고 dotsLabel로 바꾼다', async () => {
    mountRail()
    expect(wrapper.find('[role="slider"]').attributes('aria-label')).toBe('카드 위치')

    await wrapper.setProps({ dotsLabel: '마감 임박 카드 위치' })
    expect(wrapper.find('[role="slider"]').attributes('aria-label')).toBe('마감 임박 카드 위치')
  })

  it('막대를 끄는 동안은 자동으로 넘기지 않고, 놓으면 5초를 다시 센다', async () => {
    vi.useFakeTimers()
    const { track } = mountRail()
    const dots = wrapper.findComponent({ name: 'UiRailDots' })

    dots.vm.$emit('drag-start')
    await vi.advanceTimersByTimeAsync(AUTO_MS * 3)
    expect(track.scrollTo).not.toHaveBeenCalled()

    dots.vm.$emit('drag-end')
    await vi.advanceTimersByTimeAsync(AUTO_MS - 1)
    expect(track.scrollTo).not.toHaveBeenCalled()
    await vi.advanceTimersByTimeAsync(1)
    expect(lefts(track)).toEqual([STEP])
    expect(pauseButton().attributes('aria-label')).toBe('자동 넘김 멈춤')
  })

  it('이미 멈춤이었으면 끌고 놓아도 계속 멈춰 있다', async () => {
    vi.useFakeTimers()
    const { track } = mountRail()
    await pauseButton().trigger('click')
    const dots = wrapper.findComponent({ name: 'UiRailDots' })

    dots.vm.$emit('drag-start')
    dots.vm.$emit('drag-end')
    await vi.advanceTimersByTimeAsync(AUTO_MS * 3)

    expect(track.scrollTo).not.toHaveBeenCalled()
    expect(pauseButton().attributes('aria-label')).toBe('자동 넘김 재생')
  })
})

// 지은 리뷰 #1575: 넘어가는 450ms 동안은 카드 translate 때문에 줄의 scrollWidth가 커진다(쉴 때 2050 → 움직일 때 2400).
// 그때 온 scroll 이벤트로 칸 수가 하나 늘고, 마지막 카드에서도 원이 끝 칸에 닿지 않았다. 칸 수는 한 화면에 보이는 카드 수로 센다
describe('UiCardRail 칸 수 (FR-BID-01.45, 1200 미만)', () => {
  it('움직이는 중에 scrollWidth가 커져도 칸 수는 「카드 수 − 보이는 수 + 1」 그대로이고, 마지막 카드면 마지막 칸이다', async () => {
    vi.useFakeTimers()
    const { track, trackWrapper } = mountRail()
    expect(dotsText()).toBe('1 / 4')

    await vi.advanceTimersByTimeAsync(AUTO_MS)
    expect(lefts(track)).toEqual([STEP])
    define(track, 'scrollWidth', 2400)
    await trackWrapper.trigger('scroll')
    expect(dotsText()).toBe('2 / 4')

    // 움직임이 끝나면 scrollWidth는 돌아온다. 다시 재도 그대로
    define(track, 'scrollWidth', 2050)
    await vi.advanceTimersByTimeAsync(450)
    expect(dotsText()).toBe('2 / 4')

    // 맨 끝(1050)으로 넘어가는 중에 scrollWidth가 커져도 마지막 칸
    await trackWrapper.trigger('keydown', { key: 'ArrowRight' })
    await trackWrapper.trigger('keydown', { key: 'ArrowRight' })
    expect(track.scrollLeft).toBe(1050)
    define(track, 'scrollWidth', 2400)
    await trackWrapper.trigger('scroll')
    expect(dotsText()).toBe('4 / 4')
    expect(wrapper.find('[role="slider"]').attributes('aria-valuemax')).toBe('4')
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
    // loop는 진짜 카드 번호 6칸
    expect(dotsText()).toBe('1 / 6')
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
    // FR-BID-01.29 4번: 브라우저 smooth가 아니라 바로 옮기고 카드를 움직여 보인다
    expect(calls(track).every((c) => c.behavior === 'instant')).toBe(true)

    await wrapper.find('.ui-card-rail__track').trigger('scroll')
    await vi.advanceTimersByTimeAsync(SETTLE_MS)
    expect(calls(track).at(-1)).toEqual({ left: ORIGIN, behavior: 'instant' })
    expect(track.scrollLeft).toBe(ORIGIN)
    expect(dotsText()).toBe('1 / 6')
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
      { left: ORIGIN + STEP, behavior: 'instant' },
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
    expect(dotsText()).toBe('6 / 6')
  })

  // FR-BID-01.45: loop에서 선의 칸은 진짜 카드 번호, 고르면 덧붙인 카드 뒤 그 진짜 카드가 맨 왼쪽에 온다
  it('선에서 네 번째 카드를 고르면 진짜 카드 자리(덧붙인 앞 카드 2장 뒤)로 옮긴다', async () => {
    stubLayout()
    const track = await mountLoop()
    track.scrollTo.mockClear()

    wrapper.findComponent({ name: 'UiRailDots' }).vm.$emit('select', 3)

    expect(calls(track)).toEqual([{ left: ORIGIN + 3 * STEP, behavior: 'instant' }])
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

// FR-BID-01.29 마감 임박 카드 줄: 카드 위에서만 멈춤 · 키보드 초점만 · 한 장 450ms ease-out
describe('UiCardRail 멈춤 · 넘김 움직임 (FR-BID-01.29)', () => {
  const ORIGIN = STEP * 2

  // 01.27 loop 모양(앞 덧붙인 2장 · 진짜 6장 · 뒤 덧붙인 5장), 처음 scrollLeft는 ORIGIN(진짜 첫 카드가 x 0)
  async function mountLoopRail() {
    vi.stubGlobal(
      'matchMedia',
      vi.fn((query) => ({
        matches: /min-width/.test(query),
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
    stubRects()
    wrapper = mount(UiCardRail, {
      props: { label: '테스트 카드 줄', count: 6, loop: true },
      slots: {
        default: Array.from({ length: 6 }, (_, i) => `<div class="card">카드 ${i + 1}</div>`).join(
          '',
        ),
        clone: ({ index }) => `복제 ${index + 1}`,
      },
      attachTo: document.body,
    })
    await flushPromises()
    const track = wrapper.find('.ui-card-rail__track').element
    track.scrollTo.mockClear()
    return track
  }

  afterEach(() => {
    delete Element.prototype.scrollTo
  })

  it.each([
    // 진짜 카드 1 · 2 사이 (x 300~350)
    ['카드 사이 빈칸', 325, 100],
    // 카드 아래 · 진행 막대 쪽 (줄 안, 카드 밖)
    ['카드 아래 여백 · 진행 막대', 500, 260],
    // 왼쪽 양옆: 앞에 덧붙인 꾸밈 카드(마지막 공고, x −350~−50)
    ['왼쪽 양옆 덧붙인 카드', -200, 100],
    // 오른쪽 양옆: 본문 폭(0~1000) 밖에 걸친 진짜 카드 4 (x 1050~1350)
    ['오른쪽 양옆에 걸친 카드', 1100, 100],
  ])('마우스가 %s 위에 있으면 멈추지 않고 5초마다 넘어간다', async (_, x, y) => {
    vi.useFakeTimers()
    const track = await mountLoopRail()

    await pointAt(x, y)
    await vi.advanceTimersByTimeAsync(AUTO_MS)
    expect(track.scrollTo).toHaveBeenCalledTimes(1)
  })

  it('카드 밖에서 마우스를 계속 움직여도 5초를 다시 세지 않는다 (보고만 있어도 넘어간다)', async () => {
    vi.useFakeTimers()
    const track = await mountLoopRail()

    // 카드 사이 빈칸 · 카드 아래 여백을 1초마다 오간다
    for (let t = 0; t < 5; t++) {
      await pointAt(t % 2 ? 325 : 500, t % 2 ? 100 : 260)
      await vi.advanceTimersByTimeAsync(1000)
    }
    expect(track.scrollTo).toHaveBeenCalledTimes(1)
  })

  it('마우스로 누른 뒤 남은 초점(:focus-visible 아님)에는 멈추지 않고, 키보드 초점이면 멈춘다', async () => {
    vi.useFakeTimers()
    const track = await mountLoopRail()
    const card = track.children[3]
    card.setAttribute('tabindex', '0')

    // 브라우저가 정하는 :focus-visible을 흉내 낸다: 마우스로 누른 초점은 아니고, Tab으로 들어온 초점은 맞다
    let keyboard = false
    vi.spyOn(card, 'matches').mockImplementation((selector) =>
      selector === ':focus-visible' ? keyboard : false,
    )
    card.focus()
    await vi.advanceTimersByTimeAsync(AUTO_MS)
    expect(track.scrollTo).toHaveBeenCalledTimes(1)

    card.blur()
    keyboard = true
    card.focus()
    track.scrollTo.mockClear()
    await vi.advanceTimersByTimeAsync(AUTO_MS * 3)
    expect(track.scrollTo).not.toHaveBeenCalled()
  })

  it('마우스로 누른 초점이 남은 채 ←/→를 누르면 그때부터 키보드 초점으로 보고 멈춘다', async () => {
    vi.useFakeTimers()
    const track = await mountLoopRail()
    vi.spyOn(track, 'matches').mockImplementation((selector) => selector !== ':focus-visible')
    track.focus()

    await wrapper.find('.ui-card-rail__track').trigger('keydown', { key: 'ArrowRight' })
    track.scrollTo.mockClear()
    await vi.advanceTimersByTimeAsync(AUTO_MS * 3)
    expect(track.scrollTo).not.toHaveBeenCalled()
  })

  it('한 장 넘김은 바로 옮긴 뒤 카드를 옮기기 전 자리에서 450ms ease-out으로 움직이고, 끝나면 움직임 값을 지운다', async () => {
    vi.useFakeTimers()
    const track = await mountLoopRail()
    const set = vi.spyOn(track.style, 'setProperty')

    await vi.advanceTimersByTimeAsync(AUTO_MS)
    expect(track.scrollTo).toHaveBeenCalledWith({ left: ORIGIN + STEP, behavior: 'instant' })
    // 시작: 옮긴 거리만큼 되돌린 자리(움직임 없이) → 0으로 450ms ease-out. 그동안 스냅은 끈다
    expect(set.mock.calls).toEqual([
      ['scroll-snap-type', 'none'],
      ['--rail-move', 'none'],
      ['--rail-shift', `${STEP}px`],
      ['--rail-move', 'translate 450ms ease-out'],
      ['--rail-shift', '0px'],
    ])

    await vi.advanceTimersByTimeAsync(449)
    expect(track.style.getPropertyValue('--rail-move')).toBe('translate 450ms ease-out')
    await vi.advanceTimersByTimeAsync(1)
    expect(track.style.getPropertyValue('--rail-move')).toBe('')
    expect(track.style.getPropertyValue('--rail-shift')).toBe('')
    expect(track.style.getPropertyValue('scroll-snap-type')).toBe('')
  })

  it('넘어가는 동안 줄을 누르면 움직임을 끝 자리로 바로 마친다', async () => {
    vi.useFakeTimers()
    const track = await mountLoopRail()

    await vi.advanceTimersByTimeAsync(AUTO_MS + 100)
    expect(track.style.getPropertyValue('--rail-move')).toBe('translate 450ms ease-out')
    await wrapper.find('.ui-card-rail').trigger('pointerdown')
    expect(track.style.getPropertyValue('--rail-move')).toBe('')
    expect(track.style.getPropertyValue('--rail-shift')).toBe('')
    expect(track.scrollLeft).toBe(ORIGIN + STEP)
  })

  it('끝에서 처음으로 돌아갈 때(1200 미만)도 거리와 관계없이 같은 450ms이고, 동작 줄이기면 움직임 없이 바로 옮긴다', async () => {
    vi.useFakeTimers()
    const { track } = mountRail()
    track.scrollLeft = 1050
    const set = vi.spyOn(track.style, 'setProperty')

    await vi.advanceTimersByTimeAsync(AUTO_MS)
    expect(lefts(track)).toEqual([0])
    expect(set.mock.calls.slice(2, 4)).toEqual([
      ['--rail-shift', '-1050px'],
      ['--rail-move', 'translate 450ms ease-out'],
    ])
    wrapper.unmount()

    vi.stubGlobal(
      'matchMedia',
      vi.fn(() => ({ matches: true, addEventListener() {}, removeEventListener() {} })),
    )
    const reduced = mountRail()
    const reducedSet = vi.spyOn(reduced.track.style, 'setProperty')
    await reduced.trackWrapper.trigger('keydown', { key: 'ArrowRight' })
    expect(lefts(reduced.track)).toEqual([STEP])
    expect(reducedSet).not.toHaveBeenCalled()
  })
})

// FR-BID-01.33 (배포 검수 3 · 10): 좌우 화살표 · 마우스 끌기(6px 넘으면 끌기, 그 클릭은 무시)
describe('UiCardRail 화살표 · 끌기 (FR-BID-01.33)', () => {
  const mouseAt = (x) => new MouseEvent('pointermove', { clientX: x })

  it('「다음 카드」는 한 장 · 끝 다음은 처음, 「이전 카드」는 처음에서 맨 끝으로 간다', async () => {
    const { track } = mountRail()
    const next = wrapper.find('[data-testid="rail-next"]')
    const prev = wrapper.find('[data-testid="rail-prev"]')
    expect(next.attributes('aria-label')).toBe('다음 카드')
    expect(prev.attributes('aria-label')).toBe('이전 카드')
    expect(next.element.tagName).toBe('BUTTON')

    await next.trigger('click')
    expect(lefts(track)).toEqual([STEP])
    track.scrollLeft = 1050
    await next.trigger('click')
    expect(lefts(track).at(-1)).toBe(0)
    await prev.trigger('click')
    expect(lefts(track).at(-1)).toBe(1050)
  })

  // FR-BID-01.46: 유리 원 버튼 안의 꺾쇠는 SVG이고 글자 ‹ › 는 없다. 버튼 이름은 그대로
  it('화살표 버튼 안에 svg가 있고 글자 ‹ › 가 없다 · 이름 그대로', () => {
    mountRail()
    const prev = wrapper.find('[data-testid="rail-prev"]')
    const next = wrapper.find('[data-testid="rail-next"]')
    for (const button of [prev, next]) {
      const svg = button.find('svg')
      expect(svg.exists()).toBe(true)
      expect(svg.attributes('viewBox')).toBe('0 0 20 20')
      expect(svg.attributes('aria-hidden')).toBe('true')
      expect(button.find('.v-icon').exists()).toBe(false)
      expect(button.text()).not.toMatch(/[‹›]/)
    }
    expect(prev.attributes('aria-label')).toBe('이전 카드')
    expect(next.attributes('aria-label')).toBe('다음 카드')
  })

  it('마우스로 6px 넘게 끌면 줄이 따라 움직이고, 놓으면 가까운 카드 앞에 멈추며 그 클릭(링크)은 무시한다', async () => {
    const { track } = mountRail()
    const card = track.children[1]
    await wrapper
      .find('.ui-card-rail__track > :nth-child(2)')
      .trigger('pointerdown', { pointerType: 'mouse', button: 0, clientX: 500 })
    window.dispatchEvent(mouseAt(380))
    await flushPromises()
    expect(track.scrollLeft).toBe(120)
    expect(wrapper.find('.ui-card-rail').classes()).toContain('ui-card-rail--pulling')

    window.dispatchEvent(mouseAt(250))
    // 브라우저처럼 놓기 바로 뒤(같은 차례)에 그 자리의 클릭이 온다
    window.dispatchEvent(new Event('pointerup'))
    const click = new MouseEvent('click', { bubbles: true, cancelable: true })
    card.dispatchEvent(click)
    expect(click.defaultPrevented).toBe(true)
    await flushPromises()
    expect(lefts(track).at(-1)).toBe(STEP)
    expect(wrapper.find('.ui-card-rail').classes()).not.toContain('ui-card-rail--pulling')

    // 다음 클릭은 그대로 간다
    const next = new MouseEvent('click', { bubbles: true, cancelable: true })
    card.dispatchEvent(next)
    expect(next.defaultPrevented).toBe(false)
  })

  it('6px 이하로 움직이고 놓으면 줄은 그대로이고 클릭은 그대로 간다', async () => {
    const { track } = mountRail()
    const card = track.children[1]
    await wrapper
      .find('.ui-card-rail__track > :nth-child(2)')
      .trigger('pointerdown', { pointerType: 'mouse', button: 0, clientX: 500 })
    window.dispatchEvent(mouseAt(494))
    window.dispatchEvent(new Event('pointerup'))
    await flushPromises()
    expect(track.scrollLeft).toBe(0)
    expect(track.scrollTo).not.toHaveBeenCalled()

    const click = new MouseEvent('click', { bubbles: true, cancelable: true })
    card.dispatchEvent(click)
    expect(click.defaultPrevented).toBe(false)
  })
})

// BUG-1605 (5차 검수 S4): 흰 카드 위에서도 시안 D-3 유리 원으로 보이게, 바탕에 민트 빛(--teal-50 계열)을 섞고 청록 그림자를 쓴다
describe('UiCardRail 화살표 유리 원 (BUG-1605)', () => {
  const rule = (selector) => {
    const start = railSource.indexOf(`${selector} {`)
    expect(start, `${selector} 규칙`).toBeGreaterThanOrEqual(0)
    return railSource.slice(start, railSource.indexOf('}', start))
  }
  const declared = (block, name) => block.match(new RegExp(`${name}:\\s*([^;]+);`))?.[1] ?? ''

  it('바탕은 흰 반투명만이 아니라 --teal-50을 섞은 유리이고 흰 1px 테두리 · 배경 흐림 12가 남는다', () => {
    const arrow = rule('.ui-card-rail__arrow')
    const glass = declared(arrow, '--rail-arrow-glass')
    expect(glass).toContain('color-mix')
    expect(glass).toContain('var(--teal-50)')
    expect(declared(arrow, 'background')).toContain('var(--rail-arrow-glass)')
    expect(declared(arrow, 'border')).toBe('1px solid var(--white)')
    expect(declared(arrow, 'backdrop-filter')).toBe('blur(12px)')
    expect(arrow).not.toContain('rgb(255 255 255 / 0.55)')
  })

  it('그림자는 둘레 청록 그림자 토큰(--shadow-glass)이고 마우스 올림은 더 밝은 민트 유리이다', () => {
    expect(declared(rule('.ui-card-rail__arrow'), 'box-shadow')).toBe('var(--shadow-glass)')
    expect(tokensSource).toMatch(/--shadow-glass:\s*[^;]*rgba\(14,\s*138,\s*156/)
    const hover = rule('.ui-card-rail__arrow:hover')
    expect(declared(hover, '--rail-arrow-glass')).toContain('var(--teal-50)')
    expect(declared(hover, '--rail-arrow-glass')).toContain('var(--white)')
  })

  it('360의 보이는 원(::before 32)도 같은 유리 · 테두리 · 그림자를 쓴다', () => {
    const before = rule('.ui-card-rail__arrow::before')
    expect(declared(before, 'background')).toContain('var(--rail-arrow-glass)')
    expect(declared(before, 'border')).toBe('1px solid var(--white)')
    expect(declared(before, 'box-shadow')).toBe('var(--shadow-glass)')
    expect(declared(before, 'inset')).toBe('6px')
  })
})
