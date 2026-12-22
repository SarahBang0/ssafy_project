// BUG-1747: 960px 미만에서는 홈 히어로 찰떡(poster)을 터치해도 반응이 없었다 (누름 처리가 없고 루트가 pointer-events: none).
// 고친 뒤: 찰떡 자리의 투명한 .hero-visual__touch를 누르면 poster img가 transform만으로 눌렸다가 한 번 출렁이고 멈춘다.
// jsdom에는 element.animate()가 없어 가짜를 넣고 부른 값만 본다. 실제 모양과 터치 스크롤은 브라우저 캡처로 본다.
// 추가: multiply로 뒤 빛이 찰떡 몸에 물들지 않게 poster 바로 뒤에 윤곽 모양 흰 바탕(svg .hero-visual__body)을 깔고 함께 누른다.
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import HomeHeroVisual from '@/components/home/HomeHeroVisual.vue'

const scene = vi.hoisted(() => ({ start: vi.fn() }))
vi.mock('@/components/home/heroScene.js', () => ({ startHeroScene: scene.start }))

const TOUCH = '.hero-visual__touch'
const BODY = '.hero-visual__body'

let animations // animate()를 부를 때마다 { target, keyframes, options, animation }
let wrappers
let originalAnimate

function setMedia({ wide, reduce = false }) {
  const state = { wide, listeners: new Set() }
  window.matchMedia = vi.fn((query) => {
    const isWide = query.includes('min-width: 960px')
    return {
      get matches() {
        if (isWide) return state.wide
        return query.includes('prefers-reduced-motion') ? reduce : false
      },
      addEventListener: (type, cb) => isWide && state.listeners.add(cb),
      removeEventListener: (type, cb) => state.listeners.delete(cb),
    }
  })
  // 창 폭 바꾸기
  return async (next) => {
    state.wide = next
    state.listeners.forEach((cb) => cb({ matches: next }))
    await flushPromises()
  }
}

function setWebGL(ok) {
  if (ok) {
    window.WebGLRenderingContext = function WebGLRenderingContext() {}
    vi.spyOn(window.HTMLCanvasElement.prototype, 'getContext').mockReturnValue({})
  } else {
    delete window.WebGLRenderingContext
  }
}

async function mountVisual() {
  const wrapper = mount(HomeHeroVisual)
  wrappers.push(wrapper)
  await flushPromises()
  return wrapper
}

async function tap(wrapper) {
  const touch = wrapper.find(TOUCH)
  expect(touch.exists(), '찰떡 터치 자리(.hero-visual__touch)가 있어야 한다').toBe(true)
  await touch.trigger('click')
}

async function loadPoster(wrapper) {
  await wrapper.find('img').trigger('load')
  await flushPromises()
}

// 960px 미만에서 poster가 다 온 화면
async function mountLoaded() {
  const wrapper = await mountVisual()
  await loadPoster(wrapper)
  expect(wrapper.find(BODY).exists(), '찰떡 흰 바탕(.hero-visual__body)이 있어야 한다').toBe(true)
  return wrapper
}

// 누름은 poster img와 흰 바탕 svg만 움직인다. 다른 요소(frame 등)를 움직이면 실패시키고 고른 것만 돌려준다
function animationsOn(selector) {
  for (const { target } of animations) {
    expect(target.matches('img.hero-visual__media, svg.hero-visual__body')).toBe(true)
  }
  return animations.filter(({ target }) => target.matches(selector))
}
const imgAnimations = () => animationsOn('img')
const bodyAnimations = () => animationsOn(BODY)

beforeEach(() => {
  animations = []
  wrappers = []
  originalAnimate = Object.getOwnPropertyDescriptor(window.Element.prototype, 'animate')
  window.Element.prototype.animate = vi.fn(function animate(keyframes, options) {
    const animation = {
      cancel: vi.fn(),
      finish: vi.fn(),
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
      finished: new Promise(() => {}),
      playState: 'running',
      onfinish: null,
      oncancel: null,
    }
    animations.push({ target: this, keyframes, options, animation })
    return animation
  })
  window.IntersectionObserver = class {
    constructor() {
      this.disconnect = vi.fn()
    }
    observe() {}
  }
  vi.spyOn(window.HTMLMediaElement.prototype, 'play').mockResolvedValue()
  vi.spyOn(window.HTMLMediaElement.prototype, 'pause').mockImplementation(() => {})
  scene.start.mockReset()
})

afterEach(() => {
  wrappers.forEach((wrapper) => wrapper.unmount())
  if (originalAnimate) {
    Object.defineProperty(window.Element.prototype, 'animate', originalAnimate)
  } else {
    delete window.Element.prototype.animate
  }
  delete window.IntersectionObserver
  delete window.matchMedia
  delete window.WebGLRenderingContext
  vi.restoreAllMocks()
})

// keyframe의 transform 글자 → 가로 · 세로 배율. 크기 변화가 아닌 transform(이동 등)은 바닥이 움직이므로 실패시킨다
function scaleOf(transform) {
  const text = String(transform).trim()
  if (text === 'none' || text === '') return { x: 1, y: 1 }
  const result = { x: 1, y: 1 }
  const rest = text.replace(/([a-zA-Z0-9]+)\(([^)]*)\)/g, (whole, name, body) => {
    const args = body.split(',').map((value) => Number(value.trim()))
    if (name === 'scale' || name === 'scale3d') {
      result.x *= args[0]
      result.y *= args.length > 1 ? args[1] : args[0]
    } else if (name === 'scaleX') {
      result.x *= args[0]
    } else if (name === 'scaleY') {
      result.y *= args[0]
    } else if (name === 'matrix' && [1, 2, 4, 5].every((i) => args[i] === 0)) {
      result.x *= args[0]
      result.y *= args[3]
    } else {
      return whole
    }
    return ''
  })
  expect(rest.trim(), `크기 변화만 있어야 하는 transform: ${text}`).toBe('')
  expect(Number.isFinite(result.x) && Number.isFinite(result.y), `배율을 읽지 못함: ${text}`).toBe(
    true,
  )
  return result
}

const EPS = 0.001

describe('BUG-1747 960px 미만 찰떡 터치', () => {
  beforeEach(() => {
    setMedia({ wide: false })
    setWebGL(true)
  })

  it('[T1] 찰떡을 누르면 poster img에서 400~600ms 애니메이션이 한 번 재생된다', async () => {
    // Given
    const wrapper = await mountVisual()

    // When
    await tap(wrapper)

    // Then
    expect(imgAnimations()).toHaveLength(1)
    expect(imgAnimations()[0].target).toBe(wrapper.find('img').element)
    const { options } = imgAnimations()[0]
    const duration = typeof options === 'number' ? options : options.duration
    expect(duration).toBeGreaterThanOrEqual(400)
    expect(duration).toBeLessThanOrEqual(600)
    expect(options.iterations ?? 1).toBe(1)
  })

  it('[T1] 누름 애니메이션은 transform만 바꾼다', async () => {
    const wrapper = await mountVisual()

    await tap(wrapper)

    expect(imgAnimations()).toHaveLength(1)
    const { keyframes } = imgAnimations()[0]
    expect(Array.isArray(keyframes)).toBe(true)
    for (const keyframe of keyframes) {
      const props = Object.keys(keyframe).filter((key) => key !== 'offset' && key !== 'easing')
      expect(props).toEqual(['transform'])
    }
  })

  it('[T1] 가로로 퍼지며 눌렸다가 반대로 한 번 작게 출렁이고 제자리에서 멈춘다', async () => {
    const wrapper = await mountVisual()

    await tap(wrapper)

    expect(imgAnimations()).toHaveLength(1)
    const { keyframes } = imgAnimations()[0]
    const frames = keyframes.map((keyframe) => scaleOf(keyframe.transform))
    // 「살짝」: 가로 · 세로 변화 15% 이내
    for (const { x, y } of frames) {
      expect(Math.abs(x - 1)).toBeLessThanOrEqual(0.15 + EPS)
      expect(Math.abs(y - 1)).toBeLessThanOrEqual(0.15 + EPS)
    }
    // 가장 눌린 순간: 가로는 퍼지고 세로는 눌린다
    const minY = Math.min(...frames.map(({ y }) => y))
    const pressedAt = frames.findIndex(({ y }) => y === minY)
    const pressed = frames[pressedAt]
    expect(pressed.y).toBeLessThan(1 - EPS)
    expect(pressed.x).toBeGreaterThan(1 + EPS)
    // 반대 방향(세로 > 1) 출렁임은 눌린 뒤에 정확히 한 번 (이어진 keyframe은 한 번으로 센다)
    const reboundStarts = frames
      .map((frame, i) => (frame.y > 1 + EPS && !(frames[i - 1]?.y > 1 + EPS) ? i : -1))
      .filter((i) => i >= 0)
    expect(reboundStarts).toHaveLength(1)
    expect(reboundStarts[0]).toBeGreaterThan(pressedAt)
    // 출렁임은 첫 눌림보다 작다
    const maxY = Math.max(...frames.map(({ y }) => y))
    expect(maxY - 1).toBeLessThan(1 - pressed.y)
    // 출렁인 뒤에는 다시 눌리지 않는다
    for (const { y } of frames.slice(reboundStarts[0])) expect(y).toBeGreaterThanOrEqual(1 - EPS)
    // 마지막은 제자리
    const last = String(keyframes.at(-1).transform).trim()
    expect(last).not.toBe('')
    expect(scaleOf(last)).toEqual({ x: 1, y: 1 })
  })

  it('[T2] 빠르게 두 번 누르면 새로 재생하면서 앞 애니메이션을 취소한다', async () => {
    const wrapper = await mountVisual()

    await tap(wrapper)
    await tap(wrapper)

    expect(imgAnimations()).toHaveLength(2)
    expect(imgAnimations()[0].animation.cancel).toHaveBeenCalled()
    expect(imgAnimations()[1].animation.cancel).not.toHaveBeenCalled()
  })

  it('[T2] 다시 누르면 그때 화면에 보이는 모양에서 이어서 시작한다', async () => {
    const wrapper = await mountVisual()
    await tap(wrapper)
    expect(imgAnimations()).toHaveLength(1)
    const first = imgAnimations()[0].animation
    // 재생 중인 모양. 브라우저처럼 앞 애니메이션을 취소한 뒤에는 none으로 읽힌다
    const middle = 'matrix(1.04, 0, 0, 0.94, 0, 0)'
    const img = wrapper.find('img').element
    const original = window.getComputedStyle.bind(window)
    vi.spyOn(window, 'getComputedStyle').mockImplementation((element, pseudo) => {
      if (element !== img) return original(element, pseudo)
      const transform = first.cancel.mock.calls.length ? 'none' : middle
      return { transform, getPropertyValue: (name) => (name === 'transform' ? transform : '') }
    })

    await tap(wrapper)

    expect(imgAnimations()).toHaveLength(2)
    expect(imgAnimations()[1].keyframes[0].transform).toBe(middle)
  })

  it('[T3] 동작 줄이기면 눌러도 움직이지 않고 poster는 그대로 보인다', async () => {
    setMedia({ wide: false, reduce: true })
    const wrapper = await mountVisual()

    await tap(wrapper)

    expect(animations).toHaveLength(0)
    expect(wrapper.find('img').attributes('src')).toBe('/hero/hero-poster.jpg')
  })

  it('[T6] 누른 채 밀어 화면이 스크롤되면(pointercancel) 움직이지 않는다', async () => {
    const wrapper = await mountVisual()
    const touch = wrapper.find(TOUCH)
    expect(touch.exists(), '찰떡 터치 자리(.hero-visual__touch)가 있어야 한다').toBe(true)

    await touch.trigger('pointerdown', { pointerType: 'touch' })
    await touch.trigger('pointercancel', { pointerType: 'touch' })

    expect(animations).toHaveLength(0)
  })
})

describe('BUG-1747 960px 이상은 터치 자리가 없다', () => {
  // 헛통과를 막으려고, 같은 조건의 960px 미만에는 터치 자리가 있는지 먼저 본다
  async function expectTouchWhenNarrow() {
    setMedia({ wide: false })
    const narrow = await mountVisual()
    expect(narrow.find(TOUCH).exists(), '960px 미만에는 터치 자리가 있어야 한다').toBe(true)
  }

  it('[T4] WebGL이 없어 영상이 보이는 넓은 화면에는 터치 자리가 없다', async () => {
    setWebGL(false)
    await expectTouchWhenNarrow()

    setMedia({ wide: true })
    const wrapper = await mountVisual()

    expect(wrapper.find('video').exists()).toBe(true)
    expect(wrapper.find(TOUCH).exists()).toBe(false)
  })

  it('[T4] 동작 줄이기 poster가 보이는 넓은 화면에는 터치 자리가 없다', async () => {
    setWebGL(true)
    await expectTouchWhenNarrow()

    setMedia({ wide: true, reduce: true })
    const wrapper = await mountVisual()

    expect(wrapper.find('img').exists()).toBe(true)
    expect(wrapper.find(TOUCH).exists()).toBe(false)
  })

  it('[T4] 3D가 뜬 넓은 화면에는 터치 자리가 없다', async () => {
    setWebGL(true)
    await expectTouchWhenNarrow()
    scene.start.mockResolvedValue(vi.fn())

    setMedia({ wide: true })
    const wrapper = await mountVisual()
    await vi.waitFor(() => expect(wrapper.classes()).toContain('hero-visual--3d'))

    expect(wrapper.find(TOUCH).exists()).toBe(false)
  })
})

describe('BUG-1747 폭이 바뀌거나 화면을 떠날 때', () => {
  let resize

  beforeEach(() => {
    resize = setMedia({ wide: false })
    setWebGL(true)
    // 넓힌 뒤 3D를 불러오는 중에 머문다: poster img는 남아 있다
    scene.start.mockReturnValue(new Promise(() => {}))
  })

  it('[T5] 누른 뒤 960px 이상으로 넓히면 터치 자리를 없애고 재생 중 애니메이션을 취소한다', async () => {
    const wrapper = await mountVisual()
    await tap(wrapper)
    expect(imgAnimations()).toHaveLength(1)

    await resize(true)

    expect(wrapper.find(TOUCH).exists()).toBe(false)
    expect(imgAnimations()[0].animation.cancel).toHaveBeenCalled()
  })

  it('[T5] 넓혔다가 다시 960px 미만으로 좁히면 터치 자리가 다시 생긴다', async () => {
    const wrapper = await mountVisual()
    expect(wrapper.find(TOUCH).exists(), '960px 미만에는 터치 자리가 있어야 한다').toBe(true)
    await resize(true)
    expect(wrapper.find(TOUCH).exists()).toBe(false)

    await resize(false)

    expect(wrapper.find(TOUCH).exists()).toBe(true)
  })

  it('[T5] 누른 뒤 화면을 떠나면(unmount) 재생 중 애니메이션을 취소한다', async () => {
    const wrapper = await mountVisual()
    await tap(wrapper)
    expect(imgAnimations()).toHaveLength(1)

    wrappers.splice(wrappers.indexOf(wrapper), 1)
    wrapper.unmount()

    expect(imgAnimations()[0].animation.cancel).toHaveBeenCalled()
  })
})

// <style> 원문의 규칙 목록. 960px 이상 · 동작 줄이기 미디어쿼리와 @keyframes 안은 뺀다
function narrowRules() {
  const source = readFileSync(resolve(cwd(), 'src/components/home/HomeHeroVisual.vue'), 'utf8')
  const css = source
    .slice(source.indexOf('>', source.indexOf('<style')) + 1, source.lastIndexOf('</style>'))
    .replace(/\/\*[\s\S]*?\*\//g, '')
  const rules = []
  const walk = (text) => {
    let from = 0
    for (let open = text.indexOf('{', from); open >= 0; open = text.indexOf('{', from)) {
      let depth = 1
      let end = open + 1
      for (; end < text.length && depth > 0; end += 1) {
        if (text[end] === '{') depth += 1
        else if (text[end] === '}') depth -= 1
      }
      const prelude = text.slice(from, open).trim()
      const body = text.slice(open + 1, end - 1)
      if (prelude.startsWith('@media')) {
        if (!/min-width:\s*960px|prefers-reduced-motion/.test(prelude)) walk(body)
      } else if (!prelude.startsWith('@')) {
        rules.push({ selectors: prelude.split(',').map((s) => s.trim()), body })
      }
      from = end
    }
  }
  walk(css)
  return rules
}

// 고른 규칙들에서 마지막으로 선언한 값 (없으면 undefined)
const declared = (rules, property) =>
  rules
    .flatMap(({ body }) => body.split(';'))
    .map((line) => line.split(':'))
    .filter(([name]) => name.trim() === property)
    .map(([, ...value]) => value.join(':').trim())
    .at(-1)

const touchRules = () =>
  narrowRules().filter(({ selectors }) =>
    selectors.some((s) => /\.hero-visual__touch(?![\w-])/.test(s)),
  )

describe('BUG-1747 터치를 받는 자리 (CSS)', () => {
  it('[T7] 터치는 .hero-visual__touch만 받고 루트 .hero-visual은 계속 통과시킨다', () => {
    const root = narrowRules().filter(({ selectors }) => selectors.includes('.hero-visual'))

    expect(declared(touchRules(), 'pointer-events')).toBe('auto')
    expect(declared(root, 'pointer-events')).toBe('none')
  })

  it('[T7] 터치 자리 위에서 밀어도 화면이 세로로 스크롤된다 (touch-action이 막지 않는다)', () => {
    const rules = touchRules()
    expect(rules.length, '.hero-visual__touch 규칙이 있어야 한다').toBeGreaterThan(0)

    const touchAction = declared(rules, 'touch-action') ?? 'auto'

    expect(touchAction).toMatch(/^(auto|manipulation)$|pan-y/)
  })

  it('[T7] poster img의 눌림 기준점 세로는 찰떡 바닥(78~79.5%)이다', async () => {
    setMedia({ wide: false })
    const wrapper = await mountVisual()
    const img = wrapper.find('img').element
    const applied = narrowRules().filter(({ selectors }) =>
      selectors.some((s) => !s.includes(':') && img.matches(s)),
    )

    const origin = declared(applied, 'transform-origin')

    expect(origin, 'poster img에 transform-origin이 있어야 한다').toBeDefined()
    const vertical = origin.split(/\s+/)[1]
    expect(vertical).toMatch(/^[\d.]+%$/)
    expect(parseFloat(vertical)).toBeGreaterThanOrEqual(78)
    expect(parseFloat(vertical)).toBeLessThanOrEqual(79.5)
  })
})

describe('BUG-1747 960px 미만 찰떡 흰 바탕', () => {
  beforeEach(() => {
    setMedia({ wide: false })
    setWebGL(true)
  })

  it('[T8] 흰 바탕은 poster가 다 온(load) 뒤에만 생기고 터치 자리는 load 전에도 있다', async () => {
    // Given
    const wrapper = await mountVisual()
    expect(wrapper.find(BODY).exists(), 'load 전에는 흰 바탕이 없어야 한다').toBe(false)
    expect(wrapper.find(TOUCH).exists(), 'load 전에도 터치 자리는 있어야 한다').toBe(true)

    // When
    await loadPoster(wrapper)

    // Then
    expect(wrapper.find(BODY).exists(), 'load 뒤에는 흰 바탕이 있어야 한다').toBe(true)
    expect(wrapper.find(TOUCH).exists()).toBe(true)
  })

  it('[T8] 흰 바탕은 frame 안에서 poster img보다 앞에 놓인 윤곽 path 하나짜리 svg다', async () => {
    const wrapper = await mountLoaded()

    const body = wrapper.find(BODY).element
    const img = wrapper.find('img').element
    expect(body.tagName).toBe('svg')
    expect(body.getAttribute('viewBox')).toBe('0 0 1600 900')
    expect(body.querySelectorAll('path')).toHaveLength(1)
    expect(body.parentElement).toBe(wrapper.find('.hero-visual__frame').element)
    expect(img.parentElement).toBe(body.parentElement)
    expect(body.compareDocumentPosition(img) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
  })

  it('[T9] 누르면 흰 바탕도 poster img와 같은 keyframes · options로 한 번씩 움직인다', async () => {
    const wrapper = await mountLoaded()

    await tap(wrapper)

    expect(imgAnimations()).toHaveLength(1)
    expect(bodyAnimations()).toHaveLength(1)
    expect(bodyAnimations()[0].target).toBe(wrapper.find(BODY).element)
    expect(bodyAnimations()[0].keyframes).toEqual(imgAnimations()[0].keyframes)
    expect(bodyAnimations()[0].options).toEqual(imgAnimations()[0].options)
  })

  it('[T9] 연타하면 img와 흰 바탕 모두 앞 애니메이션을 취소하고 같은 모양에서 이어 간다', async () => {
    const wrapper = await mountLoaded()
    await tap(wrapper)
    expect(imgAnimations()).toHaveLength(1)
    expect(bodyAnimations()).toHaveLength(1)
    // 재생 중인 모양. 둘 다 자기 애니메이션이 취소된 뒤에는 none으로 읽힌다
    const middle = 'matrix(1.04, 0, 0, 0.94, 0, 0)'
    const playing = new Map([
      [wrapper.find('img').element, imgAnimations()[0].animation],
      [wrapper.find(BODY).element, bodyAnimations()[0].animation],
    ])
    const original = window.getComputedStyle.bind(window)
    vi.spyOn(window, 'getComputedStyle').mockImplementation((element, pseudo) => {
      const first = playing.get(element)
      if (!first) return original(element, pseudo)
      const transform = first.cancel.mock.calls.length ? 'none' : middle
      return { transform, getPropertyValue: (name) => (name === 'transform' ? transform : '') }
    })

    await tap(wrapper)

    expect(imgAnimations()).toHaveLength(2)
    expect(bodyAnimations()).toHaveLength(2)
    for (const [first, second] of [imgAnimations(), bodyAnimations()]) {
      expect(first.animation.cancel).toHaveBeenCalled()
      expect(second.animation.cancel).not.toHaveBeenCalled()
    }
    expect(imgAnimations()[1].keyframes[0].transform).toBe(middle)
    expect(bodyAnimations()[1].keyframes).toEqual(imgAnimations()[1].keyframes)
  })

  it('[T10] 동작 줄이기면 흰 바탕은 보이고 눌러도 아무것도 움직이지 않는다', async () => {
    setMedia({ wide: false, reduce: true })
    const wrapper = await mountLoaded()

    await tap(wrapper)

    expect(animations).toHaveLength(0)
    expect(wrapper.find(BODY).exists()).toBe(true)
  })
})

describe('BUG-1747 흰 바탕: 폭이 바뀌거나 화면을 떠날 때', () => {
  let resize

  beforeEach(() => {
    resize = setMedia({ wide: false })
    setWebGL(true)
    // 넓힌 뒤 3D를 불러오는 중에 머문다: poster img는 남아 있다
    scene.start.mockReturnValue(new Promise(() => {}))
  })

  it('[T10] 누른 뒤 960px 이상으로 넓히면 흰 바탕을 없애고 둘 다 애니메이션을 취소한다', async () => {
    const wrapper = await mountLoaded()
    await tap(wrapper)
    expect(imgAnimations()).toHaveLength(1)
    expect(bodyAnimations()).toHaveLength(1)
    const [img] = imgAnimations()
    const [body] = bodyAnimations()

    await resize(true)

    expect(wrapper.find(BODY).exists()).toBe(false)
    expect(img.animation.cancel).toHaveBeenCalled()
    expect(body.animation.cancel).toHaveBeenCalled()
  })

  it('[T10] 누른 뒤 화면을 떠나면(unmount) 둘 다 애니메이션을 취소한다', async () => {
    const wrapper = await mountLoaded()
    await tap(wrapper)
    expect(imgAnimations()).toHaveLength(1)
    expect(bodyAnimations()).toHaveLength(1)
    const [img] = imgAnimations()
    const [body] = bodyAnimations()

    wrappers.splice(wrappers.indexOf(wrapper), 1)
    wrapper.unmount()

    expect(img.animation.cancel).toHaveBeenCalled()
    expect(body.animation.cancel).toHaveBeenCalled()
  })
})

describe('BUG-1747 960px 이상은 흰 바탕이 없다', () => {
  // 헛통과를 막으려고, 같은 조건의 960px 미만에는 흰 바탕이 있는지 먼저 본다
  async function expectBodyWhenNarrow() {
    setMedia({ wide: false })
    await mountLoaded()
  }

  it('[T11] WebGL이 없어 영상이 보이는 넓은 화면에는 흰 바탕이 없다', async () => {
    setWebGL(false)
    await expectBodyWhenNarrow()

    setMedia({ wide: true })
    const wrapper = await mountVisual()
    await wrapper.find('video').trigger('load')

    expect(wrapper.find('video').exists()).toBe(true)
    expect(wrapper.find(BODY).exists()).toBe(false)
  })

  it('[T11] 동작 줄이기 poster가 보이는 넓은 화면에는 load 뒤에도 흰 바탕이 없다', async () => {
    setWebGL(true)
    await expectBodyWhenNarrow()

    setMedia({ wide: true, reduce: true })
    const wrapper = await mountVisual()
    await loadPoster(wrapper)

    expect(wrapper.find('img').exists()).toBe(true)
    expect(wrapper.find(BODY).exists()).toBe(false)
  })

  it('[T11] 3D를 쓰는 넓은 화면에는 poster load 뒤에도, 3D가 뜬 뒤에도 흰 바탕이 없다', async () => {
    setWebGL(true)
    await expectBodyWhenNarrow()
    let showScene
    scene.start.mockReturnValue(new Promise((done) => (showScene = done)))

    setMedia({ wide: true })
    const wrapper = await mountVisual()
    await loadPoster(wrapper)
    expect(wrapper.find(BODY).exists()).toBe(false)

    await vi.waitFor(() => expect(scene.start).toHaveBeenCalled())
    showScene(vi.fn())
    await vi.waitFor(() => expect(wrapper.classes()).toContain('hero-visual--3d'))

    expect(wrapper.find(BODY).exists()).toBe(false)
  })
})

describe('BUG-1747 흰 바탕 (CSS, 960px 미만)', () => {
  let wrapper

  beforeEach(async () => {
    setMedia({ wide: false })
    wrapper = await mountVisual()
    await loadPoster(wrapper)
  })

  // 그 요소에 걸리는 960px 미만 규칙 (:hover 같은 상태 선택자는 뺀다)
  function rulesFor(selector) {
    const found = wrapper.find(selector)
    expect(found.exists(), `${selector}가 있어야 한다`).toBe(true)
    return narrowRules().filter(({ selectors }) =>
      selectors.some((s) => !s.includes(':') && found.element.matches(s)),
    )
  }

  it('[T12] 흰 바탕의 눌림 기준점은 poster img와 같다', () => {
    const body = declared(rulesFor(BODY), 'transform-origin')

    expect(body, '흰 바탕에 transform-origin이 있어야 한다').toBeDefined()
    expect(body).toBe(declared(rulesFor('img.hero-visual__media'), 'transform-origin'))
  })

  it('[T12] 흰 바탕에는 mix-blend-mode를 주지 않는다', () => {
    const rules = rulesFor(BODY)

    expect(rules.length, '.hero-visual__body 규칙이 있어야 한다').toBeGreaterThan(0)
    expect(declared(rules, 'mix-blend-mode')).toBeUndefined()
  })

  it('[T12] frame은 img의 multiply가 끊기는 속성을 갖지 않는다', () => {
    // 흰 바탕이 없는 화면에서 헛통과하지 않게 먼저 본다
    expect(wrapper.find(BODY).exists(), '흰 바탕(.hero-visual__body)이 있어야 한다').toBe(true)

    const rules = rulesFor('.hero-visual__frame')

    for (const property of ['transform', 'opacity', 'filter', 'isolation', 'z-index']) {
      expect(declared(rules, property), `.hero-visual__frame의 ${property}`).toBeUndefined()
    }
  })
})
