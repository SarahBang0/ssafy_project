// FR-BID-01.59 (7차 지시 12/18, D-112): 홈 첫 화면 아래 구역은 화면에 15%쯤 들어오면 아래에서 떠올라 오며 나타난다.
// 제목이 먼저, 내용이 0.1~0.15초 뒤에. 동작 줄이기면 효과 없이 바로 보인다.
// jsdom은 레이아웃 · IntersectionObserver가 없어 getBoundingClientRect · IntersectionObserver를 흉내 내고, CSS는 글자로 읽는다
import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { defineComponent, h, nextTick } from 'vue'

import { useHomeReveal } from '@/composables/useHomeReveal'
import homeViewSource from '@/views/HomeView.vue?raw'

let wrapper
let observed
let callback
let options

beforeEach(() => {
  observed = []
  options = null
  window.IntersectionObserver = class {
    constructor(cb, opts) {
      callback = cb
      options = opts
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
  window.matchMedia = vi.fn((query) => ({ matches: !query.includes(': reduce'), media: query }))
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = null
  document.body.innerHTML = ''
  delete window.IntersectionObserver
})

function section(cls, top) {
  const el = document.createElement('section')
  el.className = cls
  el.getBoundingClientRect = () => ({ top, bottom: top + 600 })
  document.body.appendChild(el)
  return el
}
async function mountReveal() {
  const Host = defineComponent({
    setup() {
      useHomeReveal()
      return () => h('div')
    },
  })
  wrapper = mount(Host, { attachTo: document.body })
  await nextTick()
  await nextTick()
}

// HomeView.vue <style> 안에서 선택자 글자가 든 규칙 본문들
function rulesWith(selectorPart) {
  const style = homeViewSource.slice(homeViewSource.indexOf('<style'))
  return [...style.matchAll(/([^{}]+)\{([^{}]*)\}/g)]
    .filter(([, selector]) => selector.includes(selectorPart))
    .map(([, selector, body]) => ({ selector, body }))
}
const seconds = (text) =>
  [...text.matchAll(/(\d*\.?\d+)(m?s)\b/g)].map(([, n, u]) => (u === 'ms' ? n / 1000 : +n))

describe('홈 구역 떠오르기 (FR-BID-01.59)', () => {
  it('[1] 화면 아래 구역은 숨겨 두었다가 들어오면 나타나고, 이미 보이는 구역은 숨기지 않는다', async () => {
    const visible = section('home-matched', 600)
    const below = section('home-sections__band', 1800)
    const intro = section('home-intro', 3000)
    await mountReveal()

    expect(visible.classList.contains('home-reveal')).toBe(false)
    expect(below.classList.contains('home-reveal')).toBe(true)
    expect(intro.classList.contains('home-reveal')).toBe(true)
    expect(observed).toEqual([below, intro])

    callback([{ target: below, isIntersecting: true }])
    expect(below.classList.contains('home-reveal--in')).toBe(true)
    expect(intro.classList.contains('home-reveal--in')).toBe(false)
    expect(observed).toEqual([intro])
  })

  it('[2] 구역이 화면 아래에서 15% 높이만큼 들어왔을 때 시작한다', async () => {
    section('home-intro', 3000)
    await mountReveal()

    expect(options).toEqual({ rootMargin: '0px 0px -15% 0px' })
  })

  it('[3] 동작 줄이기면 숨기지 않고 바로 보인다 (CSS도 효과 없음)', async () => {
    window.matchMedia = vi.fn((query) => ({ matches: query.includes(': reduce'), media: query }))
    const below = section('home-sections__band', 1800)
    await mountReveal()

    expect(below.classList.contains('home-reveal')).toBe(false)
    expect(observed).toEqual([])
    const reduce = homeViewSource.slice(homeViewSource.indexOf('prefers-reduced-motion: reduce'))
    expect(reduce).toMatch(/opacity:\s*1;[^}]*transform:\s*none;[^}]*transition:\s*none;/)
  })

  // FR-BID-01.63 (8차 지시 ② S29): 0.8~1초 · 0.1~0.15초 → 1.3초 · 0.18초로 요구사항이 바뀌어 기대를 고침. 거리 72px 그대로
  it('[4] 제목 · 내용은 아래 72px에서 1.3초 cubic-bezier(0.16, 1, 0.3, 1)로 떠오르고, 내용은 0.18초 늦게 시작한다', () => {
    const hidden = rulesWith('.home-reveal :is(')
    expect(hidden.length).toBeGreaterThan(0)
    const lift = hidden.map((r) => r.body.match(/translateY\((\d+)px\)/)?.[1]).find(Boolean)
    expect(Number(lift)).toBe(72)
    const motion = hidden.map((r) => r.body).join('\n')
    const transition = motion.match(/transition:[^;]*;/)?.[0] ?? ''
    const durations = seconds(transition)
    expect(durations.length).toBeGreaterThan(0)
    for (const d of durations) expect(d).toBe(1.3)
    expect(transition).not.toMatch(/0\.9s/)
    const curves = [...transition.matchAll(/cubic-bezier\(([^)]*)\)/g)].map(([, c]) =>
      c.replace(/\s+/g, ''),
    )
    expect(curves.length).toBeGreaterThan(0)
    for (const c of curves) expect(c).toBe('0.16,1,0.3,1')

    // 제목: 구역 머리 · HOW IT WORKS 제목. 내용: 그 뒤 형제들
    const title = rulesWith('.home-sections__head')
      .map((r) => r.selector)
      .join(' ')
    expect(title).toMatch(/home-matched__head/)
    expect(title).toMatch(/home-intro__title/)
    const delayed = hidden.find((r) => /~ \*/.test(r.selector) && /transition-delay/.test(r.body))
    expect(delayed).toBeTruthy()
    const [delay] = seconds(delayed.body.match(/transition-delay:[^;]*;/)[0])
    expect(delay).toBe(0.18)
  })

  it('[5] 홈을 떠나면 더 보지 않는다', async () => {
    section('home-intro', 3000)
    await mountReveal()
    wrapper.unmount()
    wrapper = null

    expect(observed).toEqual([])
  })

  // FR-BID-01.63 3번: 맨 아래로 건너뛰었다(End 키 · 진행 막대) 올라와도 숨은 채 남는 내용이 없다
  it('[6] 맨 아래로 건너뛰면 지나친 구역은 계속 지켜보다가, 다시 올라와 들어오면 나타나 숨은 구역이 남지 않는다', async () => {
    const second = section('home-matched', 820)
    const band = section('home-sections__band', 1520)
    const intro = section('home-intro', 2220)
    await mountReveal()
    expect(observed).toEqual([second, band, intro])

    // 맨 아래로 건너뜀: 마지막 구역만 들어오고, 지나친 구역은 들어오지 않았다고 알려 온다
    callback([
      { target: second, isIntersecting: false },
      { target: band, isIntersecting: false },
      { target: intro, isIntersecting: true },
    ])
    expect(intro.classList.contains('home-reveal--in')).toBe(true)
    expect(observed).toEqual([second, band])

    // 다시 올라옴
    callback([{ target: band, isIntersecting: true }])
    callback([{ target: second, isIntersecting: true }])
    const stillHidden = [second, band, intro].filter(
      (el) => el.classList.contains('home-reveal') && !el.classList.contains('home-reveal--in'),
    )
    expect(stillHidden).toEqual([])
    expect(observed).toEqual([])
  })
})
