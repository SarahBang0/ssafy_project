import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import HomeHeroVisual from '@/components/home/HomeHeroVisual.vue'

// BUG-1590: 3D가 준비되면 poster가 0.4초 뒤 사라져 [1] 「넓히면 3D를 불러 켠다」의 poster 검사를 기다리게 고쳤다 (확인하는 것은 그대로)

// FR-BID-01.26: 3D 장면(heroScene.js, three · 모델)은 가짜로 바꾼다 (3D 그림 자체는 테스트하지 않는다, D-98 4)
const scene = vi.hoisted(() => ({ start: vi.fn() }))
vi.mock('@/components/home/heroScene.js', () => ({ startHeroScene: scene.start }))

// FR-BID-01.25 홈 히어로 찰떡 영상
describe('FR-BID-01.25 홈 히어로 찰떡 영상', () => {
  let observers
  let play
  let pause

  beforeEach(() => {
    observers = []
    window.IntersectionObserver = class {
      constructor(cb) {
        this.cb = cb
        this.disconnect = vi.fn()
        observers.push(this)
      }
      observe() {}
    }
    play = vi.spyOn(window.HTMLMediaElement.prototype, 'play').mockResolvedValue()
    pause = vi.spyOn(window.HTMLMediaElement.prototype, 'pause').mockImplementation(() => {})
  })

  afterEach(() => {
    delete window.IntersectionObserver
    delete window.matchMedia
    vi.restoreAllMocks()
  })

  it('[2] 영상은 자동 · 소리 없음 · 반복 · 인라인 · metadata 미리 읽기, poster와 mp4 소스 하나', () => {
    const wrapper = mount(HomeHeroVisual)
    const video = wrapper.find('video')
    expect(video.exists()).toBe(true)
    const el = video.element
    expect(el.autoplay).toBe(true)
    expect(el.muted).toBe(true)
    expect(el.loop).toBe(true)
    expect(el.hasAttribute('playsinline')).toBe(true)
    expect(el.getAttribute('preload')).toBe('metadata')
    expect(el.getAttribute('poster')).toBe('/hero/hero-poster.jpg')
    const sources = wrapper.findAll('source')
    expect(sources).toHaveLength(1)
    expect(sources[0].attributes('src')).toBe('/hero/hero-loop.mp4')
    expect(sources[0].attributes('type')).toBe('video/mp4')
    expect(wrapper.attributes('aria-hidden')).toBe('true')
  })

  it('[4] 움직임 줄이기면 영상 없이 poster 그림만', () => {
    window.matchMedia = vi.fn().mockReturnValue({ matches: true })
    const wrapper = mount(HomeHeroVisual)
    expect(wrapper.find('video').exists()).toBe(false)
    const img = wrapper.find('img')
    expect(img.attributes('src')).toBe('/hero/hero-poster.jpg')
    expect(img.attributes('alt')).toBe('')
  })

  it('[4] 화면 밖이면 멈추고 다시 들어오면 재생, 떼면 감시를 끊는다', () => {
    const wrapper = mount(HomeHeroVisual)
    expect(observers).toHaveLength(1)
    const io = observers[0]
    io.cb([{ isIntersecting: false }])
    expect(pause).toHaveBeenCalledTimes(1)
    io.cb([{ isIntersecting: true }])
    expect(play).toHaveBeenCalledTimes(1)
    wrapper.unmount()
    expect(io.disconnect).toHaveBeenCalled()
  })
})

// FR-BID-01.26 홈 히어로 찰떡 3D: 3D를 못 쓰는 분기는 모두 지금 화면(01.25)이다
describe('FR-BID-01.26 3D를 못 쓰면 지금 화면', () => {
  function setMedia({ wide, reduce = false }) {
    window.matchMedia = vi.fn((query) => ({
      matches: query.includes('min-width: 960px')
        ? wide
        : query.includes('prefers-reduced-motion')
          ? reduce
          : false,
    }))
  }
  function setWebGL(ok) {
    if (ok) {
      window.WebGLRenderingContext = function WebGLRenderingContext() {}
      vi.spyOn(window.HTMLCanvasElement.prototype, 'getContext').mockReturnValue({})
    } else {
      delete window.WebGLRenderingContext
    }
  }

  beforeEach(() => {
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
    delete window.IntersectionObserver
    delete window.matchMedia
    delete window.WebGLRenderingContext
    vi.restoreAllMocks()
  })

  it('[1] 960px 미만이면 영상 없이 poster만, three를 부르지 않는다', async () => {
    setMedia({ wide: false })
    setWebGL(true)
    const wrapper = mount(HomeHeroVisual)
    await flushPromises()
    expect(wrapper.find('video').exists()).toBe(false)
    expect(wrapper.find('img').attributes('src')).toBe('/hero/hero-poster.jpg')
    expect(wrapper.find('.hero-visual__stage').exists()).toBe(false)
    expect(scene.start).not.toHaveBeenCalled()
  })

  it('[1] 960px 이상이어도 움직임 줄이기면 poster만, three를 부르지 않는다', async () => {
    setMedia({ wide: true, reduce: true })
    setWebGL(true)
    const wrapper = mount(HomeHeroVisual)
    await flushPromises()
    expect(wrapper.find('video').exists()).toBe(false)
    expect(wrapper.find('img').attributes('src')).toBe('/hero/hero-poster.jpg')
    expect(scene.start).not.toHaveBeenCalled()
  })

  it('[1] 960px 이상이어도 WebGL이 없으면 01.25 영상 그대로, three를 부르지 않는다', async () => {
    setMedia({ wide: true })
    setWebGL(false)
    const wrapper = mount(HomeHeroVisual)
    await flushPromises()
    expect(wrapper.find('video source').attributes('src')).toBe('/hero/hero-loop.mp4')
    expect(wrapper.find('.hero-visual__stage').exists()).toBe(false)
    expect(scene.start).not.toHaveBeenCalled()
  })

  // 지시 10-4: 폭이 바뀌면 따라간다 (처음 연 폭에 묶이지 않는다)
  function setResizableMedia(wide) {
    const state = { wide, listeners: [] }
    window.matchMedia = vi.fn((query) => {
      const isWide = query.includes('min-width: 960px')
      return {
        get matches() {
          return isWide ? state.wide : false
        },
        addEventListener: (type, cb) => isWide && state.listeners.push(cb),
        removeEventListener: vi.fn(),
      }
    })
    return (next) => {
      state.wide = next
      state.listeners.forEach((cb) => cb({ matches: next }))
    }
  }

  it('[1] 960px 미만에서 열었다가 넓히면 3D를 불러 켠다', async () => {
    const resize = setResizableMedia(false)
    setWebGL(true)
    const cleanup = vi.fn()
    scene.start.mockResolvedValue(cleanup)
    const wrapper = mount(HomeHeroVisual)
    await flushPromises()
    expect(scene.start).not.toHaveBeenCalled()
    resize(true)
    await vi.waitFor(() => expect(scene.start).toHaveBeenCalled())
    await flushPromises()
    expect(wrapper.classes()).toContain('hero-visual--3d')
    // BUG-1590: 캔버스가 다 나타날 때(0.4초)까지 poster를 남겼다가 없애 「바로 없다」를 「곧 없어진다」로 고쳤다
    await vi.waitFor(() => expect(wrapper.find('img').exists()).toBe(false))
  })

  it('[1] 3D가 뜬 뒤 960px 미만으로 좁히면 3D를 정리하고 poster만', async () => {
    const resize = setResizableMedia(true)
    setWebGL(true)
    const cleanup = vi.fn()
    scene.start.mockResolvedValue(cleanup)
    const wrapper = mount(HomeHeroVisual)
    await vi.waitFor(() => expect(wrapper.classes()).toContain('hero-visual--3d'))
    resize(false)
    await flushPromises()
    expect(cleanup).toHaveBeenCalledTimes(1)
    expect(wrapper.classes()).not.toContain('hero-visual--3d')
    expect(wrapper.find('.hero-visual__stage').exists()).toBe(false)
    expect(wrapper.find('video').exists()).toBe(false)
    expect(wrapper.find('img').attributes('src')).toBe('/hero/hero-poster.jpg')
  })

  it('[2] 3D를 쓸 수 있는 화면은 불러오는 동안 영상 없이 poster', async () => {
    setMedia({ wide: true })
    setWebGL(true)
    scene.start.mockReturnValue(new Promise(() => {}))
    const wrapper = mount(HomeHeroVisual)
    await vi.waitFor(() => expect(scene.start).toHaveBeenCalled())
    await flushPromises()
    expect(wrapper.find('video').exists()).toBe(false)
    expect(wrapper.find('img').attributes('src')).toBe('/hero/hero-poster.jpg')
    expect(wrapper.classes()).not.toContain('hero-visual--3d')
    expect(wrapper.find('canvas').exists()).toBe(false)
  })

  // BUG-1305: 3D를 불러오는 동안 poster가 멈춘 그림으로 보이지 않게 숨쉰다. 960 미만 · 동작 줄이기 poster(D-98)는 그대로 멈춘 그림
  it('[BUG-1305] 3D를 불러오는 동안 poster는 숨쉬기 클래스가 있다', async () => {
    setMedia({ wide: true })
    setWebGL(true)
    scene.start.mockReturnValue(new Promise(() => {}))
    const wrapper = mount(HomeHeroVisual)
    await vi.waitFor(() => expect(scene.start).toHaveBeenCalled())
    await flushPromises()
    expect(wrapper.find('img').classes()).toContain('hero-visual__media--breathe')
  })

  it('[BUG-1305] 960px 미만 · 동작 줄이기 poster는 숨쉬지 않는다 (D-98)', () => {
    setMedia({ wide: false })
    expect(mount(HomeHeroVisual).find('img').classes()).not.toContain('hero-visual__media--breathe')
    setMedia({ wide: true, reduce: true })
    expect(mount(HomeHeroVisual).find('img').classes()).not.toContain('hero-visual__media--breathe')
  })

  it('[2] 불러오기가 실패하면 poster에서 01.25 영상으로', async () => {
    setMedia({ wide: true })
    setWebGL(true)
    scene.start.mockRejectedValue(new Error('404'))
    const wrapper = mount(HomeHeroVisual)
    await vi.waitFor(() => expect(scene.start).toHaveBeenCalled())
    await flushPromises()
    expect(wrapper.find('video source').attributes('src')).toBe('/hero/hero-loop.mp4')
    expect(wrapper.find('img').exists()).toBe(false)
    expect(wrapper.classes()).not.toContain('hero-visual--3d')
    expect(wrapper.find('.hero-visual__stage').exists()).toBe(false)
    expect(wrapper.attributes('aria-hidden')).toBe('true')
  })

  it('[9] 3D를 못 쓰는 poster 화면에도 뒤 빛 덩어리 셋이 있다', async () => {
    setMedia({ wide: false })
    setWebGL(true)
    const wrapper = mount(HomeHeroVisual)
    await flushPromises()
    expect(wrapper.find('img').exists()).toBe(true)
    expect(wrapper.findAll('.hero-visual__glow .hero-visual__blob')).toHaveLength(3)
  })

  it('[9] 불러오기가 실패해 영상이 되어도 뒤 빛 덩어리 셋이 있다', async () => {
    setMedia({ wide: true })
    setWebGL(true)
    scene.start.mockRejectedValue(new Error('404'))
    const wrapper = mount(HomeHeroVisual)
    await vi.waitFor(() => expect(scene.start).toHaveBeenCalled())
    await flushPromises()
    expect(wrapper.find('video').exists()).toBe(true)
    expect(wrapper.findAll('.hero-visual__glow .hero-visual__blob')).toHaveLength(3)
  })

  it('[9] 화면 밖이거나 탭이 숨겨지면 뒤 빛을 멈추고, 돌아오면 다시 움직인다', async () => {
    let view
    window.IntersectionObserver = class {
      constructor(cb) {
        view = cb
        this.disconnect = vi.fn()
      }
      observe() {}
    }
    setMedia({ wide: false })
    const wrapper = mount(HomeHeroVisual)
    await flushPromises()
    expect(wrapper.classes()).not.toContain('hero-visual--still')
    view([{ isIntersecting: false }])
    await flushPromises()
    expect(wrapper.classes()).toContain('hero-visual--still')
    view([{ isIntersecting: true }])
    await flushPromises()
    expect(wrapper.classes()).not.toContain('hero-visual--still')
    const hidden = vi.spyOn(document, 'hidden', 'get').mockReturnValue(true)
    document.dispatchEvent(new Event('visibilitychange'))
    await flushPromises()
    expect(wrapper.classes()).toContain('hero-visual--still')
    hidden.mockReturnValue(false)
    document.dispatchEvent(new Event('visibilitychange'))
    await flushPromises()
    expect(wrapper.classes()).not.toContain('hero-visual--still')
    wrapper.unmount()
  })
})

// BUG-1694: 창 폭을 넓혀도 히어로 구역 크기를 다시 재지 않아 3D 캔버스 · 뒤 빛 네모 경계가 보였다.
// 원인: section 좌우 여백이 넓은 화면에서 콘텐츠 상자를 1176px로 고정해, content-box 감시(ResizeObserver)에는 신호가 오지 않는다.
// 고친 뒤: section을 border-box로 감시하고, ResizeObserver가 있어도 window resize를 함께 듣는다.
// 신호는 requestAnimationFrame 하나로 묶어 한 프레임에 한 번만 잰다. 언마운트하면 감시 · 리스너 · 예약된 프레임을 정리한다.
describe('BUG-1694 창 폭이 바뀌면 히어로 구역 크기를 다시 잰다', () => {
  let observers
  let section
  let sectionRect
  let rafQueue
  let rafId
  let wrapper

  function setSectionRect(next) {
    sectionRect = { left: 0, top: 0, height: 600, ...next }
  }

  // 한 프레임 진행: 예약된 콜백을 모두 한 번씩 부른다
  function nextFrame() {
    const callbacks = [...rafQueue.values()]
    rafQueue.clear()
    callbacks.forEach((callback) => callback(0))
  }

  function mountInSection() {
    wrapper = mount(HomeHeroVisual, { attachTo: section })
    return wrapper
  }

  function area(name) {
    return wrapper.element.style.getPropertyValue(name)
  }

  beforeEach(() => {
    observers = []
    // jsdom에는 ResizeObserver가 없다: 콜백 · observe 인자를 보관하는 가짜
    window.ResizeObserver = class {
      constructor(cb) {
        this.cb = cb
        this.observed = []
        this.disconnect = vi.fn()
        observers.push(this)
      }
      observe(target, options) {
        this.observed.push({ target, options })
      }
    }
    // requestAnimationFrame은 직접 진행한다 (한 프레임 = nextFrame 한 번)
    rafQueue = new Map()
    rafId = 0
    vi.spyOn(window, 'requestAnimationFrame').mockImplementation((callback) => {
      rafId += 1
      rafQueue.set(rafId, callback)
      return rafId
    })
    vi.spyOn(window, 'cancelAnimationFrame').mockImplementation((id) => {
      rafQueue.delete(id)
    })
    vi.spyOn(window.HTMLMediaElement.prototype, 'play').mockResolvedValue()
    vi.spyOn(window.HTMLMediaElement.prototype, 'pause').mockImplementation(() => {})
    scene.start.mockReset()
    // 히어로 구역(section): 처음 폭 1552
    section = document.createElement('section')
    document.body.appendChild(section)
    setSectionRect({ width: 1552 })
    vi.spyOn(section, 'getBoundingClientRect').mockImplementation(() => ({ ...sectionRect }))
  })

  afterEach(() => {
    wrapper?.unmount()
    wrapper = null
    section.remove()
    delete window.ResizeObserver
    delete window.matchMedia
    delete window.WebGLRenderingContext
    vi.restoreAllMocks()
  })

  it('[1] 마운트하면 section을 border-box 옵션으로 감시한다 (좌우 여백이 커도 크기 변화를 받는다)', () => {
    mountInSection()

    expect(observers).toHaveLength(1)
    const watched = observers[0].observed.find(({ target }) => target === section)
    expect(watched).toBeDefined()
    expect(watched.options).toEqual({ box: 'border-box' })
  })

  it('[2] ResizeObserver가 있어도 창 폭이 바뀌어 resize가 오면 다음 프레임에 새 구역 폭 · 위치를 쓴다', () => {
    mountInSection()
    expect(area('--hero-area-w')).toBe('1552px')

    // 넓은 화면: section 폭 1552 → 2201, 이 컴포넌트는 가운데 정렬이라 왼쪽 위치가 달라진다
    setSectionRect({ width: 2201 })
    vi.spyOn(wrapper.element, 'getBoundingClientRect').mockReturnValue({ left: 512, top: 0 })
    window.dispatchEvent(new Event('resize'))
    nextFrame()

    expect(area('--hero-area-w')).toBe('2201px')
    expect(area('--hero-area-l')).toBe('-512px')
  })

  it('[3] 한 프레임 안에 감시 콜백 · resize 신호가 여러 번 와도 구역은 한 번만 잰다', () => {
    mountInSection()
    section.getBoundingClientRect.mockClear() // 마운트 때 첫 측정은 뺀다

    observers[0].cb([])
    observers[0].cb([])
    observers[0].cb([])
    window.dispatchEvent(new Event('resize'))
    window.dispatchEvent(new Event('resize'))
    nextFrame()

    expect(section.getBoundingClientRect).toHaveBeenCalledTimes(1)
  })

  it('[4] 언마운트하면 감시 · resize 리스너 · 예약된 프레임을 정리하고, 3D 정리도 부른다', async () => {
    window.matchMedia = vi.fn((query) => ({ matches: query.includes('min-width: 960px') }))
    window.WebGLRenderingContext = function WebGLRenderingContext() {}
    vi.spyOn(window.HTMLCanvasElement.prototype, 'getContext').mockReturnValue({})
    const cleanup3d = vi.fn()
    scene.start.mockResolvedValue(cleanup3d)
    const addListener = vi.spyOn(window, 'addEventListener')
    const removeListener = vi.spyOn(window, 'removeEventListener')
    mountInSection()
    await vi.waitFor(() => expect(wrapper.classes()).toContain('hero-visual--3d'))
    const resizeHandler = addListener.mock.calls.find(([type]) => type === 'resize')?.[1]
    window.dispatchEvent(new Event('resize')) // 프레임을 하나 예약해 둔 채 언마운트한다
    const ro = observers[0]

    wrapper.unmount()
    wrapper = null

    expect(resizeHandler).toBeTypeOf('function')
    expect(removeListener).toHaveBeenCalledWith('resize', resizeHandler)
    expect(ro.disconnect).toHaveBeenCalled()
    expect(window.cancelAnimationFrame).toHaveBeenCalledTimes(1)
    expect(rafQueue.size).toBe(0)
    expect(cleanup3d).toHaveBeenCalledTimes(1)
  })
})
