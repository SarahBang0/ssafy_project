import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'

import HomeHeroVisual from '@/components/home/HomeHeroVisual.vue'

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
