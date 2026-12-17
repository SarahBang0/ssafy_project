// FR-BID-01.59 (6차 지시 S25, D-111 보완): 홈 첫 화면에서 조금만 내려도 두 번째 구역 시작으로 한 번 이동해 멈추고,
// 두 번째 구역 맨 위에서 위로 올리면 히어로로 한 번에 돌아간다. 그 아래는 자유 스크롤. 구역은 화면에 들어올 때 아래에서 올라온다.
// jsdom은 스크롤 · 레이아웃이 없어 scrollY · scrollTo · getBoundingClientRect · matchMedia · IntersectionObserver를 흉내 낸다.
import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { defineComponent, h } from 'vue'

import { useHomeHeroSnap, useHomeReveal } from '@/composables/useHomeScroll'

const HEADER = 72
const HERO_H = 928 // 「화면 1000 − 헤더 72」 높이 히어로 → 두 번째 구역 시작 scrollY = 928
const SECOND = HERO_H

let wrapper
let hero
let scrollY
let mediaMatches
let now

function setScroll(y) {
  scrollY = y
}

function fixture() {
  document.documentElement.style.setProperty('--header-h', `${HEADER}px`)
  hero = document.createElement('section')
  hero.className = 'home-hero'
  // 히어로 아래 끝(문서 기준 헤더 72 + 928 = 1000)에서 지금 스크롤만큼 올라간 화면 위치
  hero.getBoundingClientRect = () => ({ top: HEADER - scrollY, bottom: HEADER + HERO_H - scrollY })
  document.body.appendChild(hero)
}

function mountSnap() {
  const Host = defineComponent({
    setup() {
      useHomeHeroSnap()
      return () => h('div')
    },
  })
  wrapper = mount(Host, { attachTo: document.body })
}

const wheel = (deltaY, init = {}, target = window) => {
  const event = new WheelEvent('wheel', { deltaY, cancelable: true, bubbles: true, ...init })
  target.dispatchEvent(event)
  return event
}
const key = (k, init = {}, target = document.body) => {
  const event = new KeyboardEvent('keydown', { key: k, cancelable: true, bubbles: true, ...init })
  target.dispatchEvent(event)
  return event
}
const touch = (type, y) => {
  const event = new Event(type, { cancelable: true, bubbles: true })
  event.touches = [{ clientY: y }]
  window.dispatchEvent(event)
  return event
}

beforeEach(() => {
  vi.useFakeTimers()
  now = 0
  vi.setSystemTime(0)
  scrollY = 0
  mediaMatches = true
  Object.defineProperty(window, 'scrollY', { configurable: true, get: () => scrollY })
  window.scrollTo = vi.fn()
  window.matchMedia = vi.fn((query) => ({ matches: mediaMatches, media: query }))
  fixture()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = null
  hero?.remove()
  vi.useRealTimers()
  delete window.matchMedia
})

// 시간을 ms만큼 보낸다 (잠금 풀기 확인 타이머)
const advance = (ms) => {
  now += ms
  vi.advanceTimersByTime(ms)
}

describe('홈 첫 화면 → 두 번째 구역 한 번 걸림 (FR-BID-01.59)', () => {
  it('[1] 히어로에서 아래로 조금만 휠을 굴려도 두 번째 구역 시작으로 부드럽게 한 번 이동하고 브라우저 기본 스크롤은 막는다', () => {
    mountSnap()
    const event = wheel(4)

    expect(event.defaultPrevented).toBe(true)
    expect(window.scrollTo).toHaveBeenCalledTimes(1)
    expect(window.scrollTo).toHaveBeenCalledWith({ top: SECOND, behavior: 'smooth' })
  })

  it('[2] 트랙패드 관성처럼 이동 중 휠이 이어져도 한 번만 이동하고(건너뛰지 않음), 휠이 멎고 도착하면 그 아래는 자유 스크롤이다', () => {
    mountSnap()
    wheel(4)
    for (let i = 0; i < 40; i++) {
      advance(16)
      if (i === 20) setScroll(SECOND) // 이동 끝
      expect(wheel(30 - i * 0.5).defaultPrevented).toBe(true)
    }
    expect(window.scrollTo).toHaveBeenCalledTimes(1)

    advance(400) // 관성이 멎는다
    const free = wheel(6)
    expect(free.defaultPrevented).toBe(false)
    expect(window.scrollTo).toHaveBeenCalledTimes(1)
  })

  // 크롬 실측(관성 휠 70번이 2초 넘게 이어짐)에서 잠금이 먼저 풀려 209px 더 내려간 것을 막는다
  it('[2] 관성이 3초 동안 이어져도 도착한 뒤 휠이 멎을 때까지 잠가 두 번째 구역에서 멈춘다', () => {
    mountSnap()
    wheel(4)
    setScroll(SECOND)
    for (let i = 0; i < 100; i++) {
      advance(30)
      expect(wheel(2).defaultPrevented).toBe(true)
    }
    expect(window.scrollTo).toHaveBeenCalledTimes(1)
    advance(400)
    expect(wheel(2).defaultPrevented).toBe(false)
  })

  it('[3] 두 번째 구역 맨 위에서 위로 올리면 히어로(맨 위)로 한 번에 돌아간다', () => {
    setScroll(SECOND)
    mountSnap()
    const event = wheel(-3)

    expect(event.defaultPrevented).toBe(true)
    expect(window.scrollTo).toHaveBeenCalledWith({ top: 0, behavior: 'smooth' })
  })

  it('[4] 두 번째 구역 아래에서는 위 · 아래 모두 자유 스크롤이다', () => {
    setScroll(SECOND + 400)
    mountSnap()

    expect(wheel(5).defaultPrevented).toBe(false)
    expect(wheel(-5).defaultPrevented).toBe(false)
    expect(key('ArrowUp').defaultPrevented).toBe(false)
    expect(window.scrollTo).not.toHaveBeenCalled()
  })

  it('[5] 키: 히어로에서 ↓ · PageDown · Space는 두 번째 구역으로, 두 번째 구역 맨 위에서 ↑ · PageUp은 히어로로', () => {
    mountSnap()
    for (const k of ['ArrowDown', 'PageDown', ' ']) {
      window.scrollTo.mockClear()
      advance(2000)
      setScroll(0)
      expect(key(k).defaultPrevented).toBe(true)
      expect(window.scrollTo).toHaveBeenCalledWith({ top: SECOND, behavior: 'smooth' })
    }
    for (const k of ['ArrowUp', 'PageUp']) {
      window.scrollTo.mockClear()
      advance(2000)
      setScroll(SECOND)
      expect(key(k).defaultPrevented).toBe(true)
      expect(window.scrollTo).toHaveBeenCalledWith({ top: 0, behavior: 'smooth' })
    }
  })

  it('[5] 글 입력 칸(히어로 검색창)에서 누른 키 · 조합 키는 건드리지 않는다', () => {
    const input = document.createElement('input')
    hero.appendChild(input)
    mountSnap()

    expect(key('ArrowDown', {}, input).defaultPrevented).toBe(false)
    expect(key(' ', {}, input).defaultPrevented).toBe(false)
    expect(key('ArrowDown', { altKey: true }).defaultPrevented).toBe(false)
    expect(window.scrollTo).not.toHaveBeenCalled()
  })

  it('[6] 터치: 히어로에서 손가락을 조금 올리면(아래로 스크롤) 두 번째 구역으로 한 번 이동한다', () => {
    mountSnap()
    touch('touchstart', 500)
    const move = touch('touchmove', 470)

    expect(move.defaultPrevented).toBe(true)
    expect(window.scrollTo).toHaveBeenCalledTimes(1)
    expect(window.scrollTo).toHaveBeenCalledWith({ top: SECOND, behavior: 'smooth' })
    expect(touch('touchmove', 300).defaultPrevented).toBe(true)
    expect(window.scrollTo).toHaveBeenCalledTimes(1)
  })

  it('[7] 조건 밖(360 같은 작은 화면 · 동작 줄이기)이면 걸림 없이 자유 스크롤이다', () => {
    mediaMatches = false
    mountSnap()

    expect(wheel(4).defaultPrevented).toBe(false)
    expect(key('ArrowDown').defaultPrevented).toBe(false)
    touch('touchstart', 500)
    expect(touch('touchmove', 470).defaultPrevented).toBe(false)
    expect(window.scrollTo).not.toHaveBeenCalled()
    expect(window.matchMedia).toHaveBeenCalledWith(
      '(min-width: 960px) and (min-height: 700px) and (prefers-reduced-motion: no-preference)',
    )
  })

  it('[8] 가로 휠 · 확대(ctrl) · 안에서 스크롤되는 상자(챗봇 목록 등) 위의 휠은 건드리지 않는다', () => {
    const box = document.createElement('div')
    box.style.overflowY = 'auto'
    Object.defineProperty(box, 'scrollHeight', { value: 500 })
    Object.defineProperty(box, 'clientHeight', { value: 200 })
    const inner = document.createElement('p')
    box.appendChild(inner)
    document.body.appendChild(box)
    mountSnap()

    expect(wheel(2, { deltaX: 30 }).defaultPrevented).toBe(false)
    expect(wheel(4, { ctrlKey: true }).defaultPrevented).toBe(false)
    expect(wheel(4, {}, inner).defaultPrevented).toBe(false)
    expect(window.scrollTo).not.toHaveBeenCalled()
    box.remove()
  })

  // reviewer 제안(#1655): 폭 960 이상 터치 화면에서 챗봇 목록을 밀거나 두 손가락으로 확대할 때 페이지가 걸리지 않게
  it('[8] 안에서 스크롤되는 상자 위 터치 · 두 손가락 터치는 건드리지 않는다', () => {
    const box = document.createElement('div')
    box.style.overflowY = 'auto'
    Object.defineProperty(box, 'scrollHeight', { value: 500 })
    Object.defineProperty(box, 'clientHeight', { value: 200 })
    const inner = document.createElement('p')
    box.appendChild(inner)
    document.body.appendChild(box)
    mountSnap()
    const touchOn = (type, ys, target = window) => {
      const event = new Event(type, { cancelable: true, bubbles: true })
      event.touches = ys.map((clientY) => ({ clientY }))
      target.dispatchEvent(event)
      return event
    }

    touchOn('touchstart', [500], inner)
    expect(touchOn('touchmove', [470], inner).defaultPrevented).toBe(false)
    touchOn('touchend', [])
    touchOn('touchstart', [500, 300])
    expect(touchOn('touchmove', [470, 330]).defaultPrevented).toBe(false)
    expect(window.scrollTo).not.toHaveBeenCalled()
    box.remove()
  })

  it('[9] 홈을 떠나면 휠 · 키 · 터치를 더 듣지 않는다', () => {
    mountSnap()
    wrapper.unmount()
    wrapper = null

    expect(wheel(4).defaultPrevented).toBe(false)
    expect(key('ArrowDown').defaultPrevented).toBe(false)
    expect(window.scrollTo).not.toHaveBeenCalled()
  })
})

describe('홈 구역 들어올 때 올라옴 (FR-BID-01.59)', () => {
  let observed
  let callback
  beforeEach(() => {
    observed = []
    window.IntersectionObserver = class {
      constructor(cb) {
        callback = cb
      }
      observe(el) {
        observed.push(el)
      }
      unobserve(el) {
        observed = observed.filter((x) => x !== el)
      }
      disconnect() {
        observed = []
      }
    }
    Object.defineProperty(window, 'innerHeight', { configurable: true, value: 1000 })
    // 동작 줄이기는 고르지 않았다
    window.matchMedia = vi.fn((query) => ({ matches: !query.includes('reduce'), media: query }))
  })
  afterEach(() => {
    delete window.IntersectionObserver
  })

  function section(cls, top) {
    const el = document.createElement('section')
    el.className = cls
    el.getBoundingClientRect = () => ({ top, bottom: top + 600 })
    document.body.appendChild(el)
    return el
  }
  function mountReveal() {
    const Host = defineComponent({
      setup() {
        useHomeReveal()
        return () => h('div')
      },
    })
    wrapper = mount(Host, { attachTo: document.body })
  }

  it('[10] 화면 아래에 있는 구역은 숨겨 두었다가 화면에 들어오면 올라오며 나타난다, 이미 보이는 구역은 숨기지 않는다', async () => {
    const visible = section('home-matched', 600)
    const below = section('home-sections__band', 1800)
    const intro = section('home-intro', 3000)
    mountReveal()
    await vi.runAllTimersAsync()

    expect(visible.classList.contains('home-reveal')).toBe(false)
    expect(below.classList.contains('home-reveal')).toBe(true)
    expect(intro.classList.contains('home-reveal')).toBe(true)
    expect(observed).toEqual([below, intro])

    callback([{ target: below, isIntersecting: true }])
    expect(below.classList.contains('home-reveal--in')).toBe(true)
    expect(intro.classList.contains('home-reveal--in')).toBe(false)
    expect(observed).toEqual([intro])
    for (const el of [visible, below, intro]) el.remove()
  })

  it('[10] 동작 줄이기면 숨기지 않고 바로 보인다', async () => {
    window.matchMedia = vi.fn((query) => ({ matches: query.includes('reduce'), media: query }))
    const below = section('home-sections__band', 1800)
    mountReveal()
    await vi.runAllTimersAsync()

    expect(below.classList.contains('home-reveal')).toBe(false)
    expect(observed).toEqual([])
    below.remove()
  })
})
