import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { nextTick } from 'vue'

import HomeHeroVisual from '@/components/home/HomeHeroVisual.vue'

// BUG-1590 홈 첫 열기: 3D가 준비되면 poster가 바로 사라지는데 캔버스는 0.4초에 걸쳐 나타나 그사이 찰떡 자리가 빈다.
// 고친 뒤: 3D가 준비돼도 캔버스가 다 나타날 때(0.4초)까지 poster를 멈춘 채 남겼다가 없앤다.
const scene = vi.hoisted(() => ({ start: vi.fn() }))
vi.mock('@/components/home/heroScene.js', () => ({ startHeroScene: scene.start }))

function setWide3d() {
  window.matchMedia = vi.fn((query) => ({ matches: query.includes('min-width: 960px') }))
  window.WebGLRenderingContext = function WebGLRenderingContext() {}
  vi.spyOn(window.HTMLCanvasElement.prototype, 'getContext').mockReturnValue({})
}

describe('BUG-1590 3D로 바뀔 때 찰떡 빈자리', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] })
    window.IntersectionObserver = class {
      constructor() {
        this.disconnect = vi.fn()
      }
      observe() {}
    }
    scene.start.mockReset()
    setWide3d()
  })

  afterEach(() => {
    vi.useRealTimers()
    delete window.IntersectionObserver
    delete window.matchMedia
    delete window.WebGLRenderingContext
    vi.restoreAllMocks()
  })

  it('[1] 3D가 준비된 직후에도 poster가 남아 있고(숨쉬기는 멈춤), 캔버스가 다 나타난 0.4초 뒤 사라진다', async () => {
    scene.start.mockResolvedValue(vi.fn())
    const wrapper = mount(HomeHeroVisual)
    await flushPromises()
    await flushPromises()

    expect(wrapper.classes()).toContain('hero-visual--3d')
    const img = wrapper.find('img')
    expect(img.exists()).toBe(true)
    expect(img.classes()).not.toContain('hero-visual__media--breathe')

    vi.advanceTimersByTime(399)
    await nextTick()
    expect(wrapper.find('img').exists()).toBe(true)

    vi.advanceTimersByTime(1)
    await nextTick()
    expect(wrapper.find('img').exists()).toBe(false)
  })

  it('[2] 0.4초 안에 960px 미만으로 좁혀 3D를 끄면 poster는 그대로 남는다 (늦은 타이머가 지우지 않는다)', async () => {
    const state = { wide: true, listeners: [] }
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
    scene.start.mockResolvedValue(vi.fn())
    const wrapper = mount(HomeHeroVisual)
    await flushPromises()
    await flushPromises()
    expect(wrapper.classes()).toContain('hero-visual--3d')

    state.wide = false
    state.listeners.forEach((cb) => cb({ matches: false }))
    await flushPromises()
    vi.advanceTimersByTime(400)
    await nextTick()

    expect(wrapper.find('img').exists()).toBe(true)
    expect(wrapper.find('img').attributes('src')).toBe('/hero/hero-poster.jpg')
  })
})
