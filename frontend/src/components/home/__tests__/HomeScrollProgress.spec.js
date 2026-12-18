import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'

import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { nextTick } from 'vue'

import HomeScrollProgress from '@/components/home/HomeScrollProgress.vue'

// FR-BID-01.60 (6차 지시 S26): 01.53(S13)에서 지운 오른쪽 세로 구역 표시를 되살린다 (D-4 · 01.47 모양: 6px 점, 멀수록 옅게, 지금 구역은 청록 알약 6×28).
// 01.53 전 테스트(FR-BID-01.47 · 01.48)를 되살리고, 자유 스크롤(D-111)에 맞게 바꾼 것: 구역 표시는 data-home-section(home-snap 없음),
// 누르면 고정 헤더 아래로 맞춰 이동(scrollIntoView 대신 scrollTo), 페이지 맨 아래면 마지막 구역이 지금 구역.
const LABELS = ['첫 화면', '마감 임박', '오늘 올라온 공고', '서비스 소개', '']
const HEADER = 72

let wrapper
let sections = []
let scrollY = 0

// jsdom에는 배치가 없어서 구역마다 화면 위에서의 거리(top)를 지어 낸다. 기준선(헤더 아래 화면 가운데)은 72 + (1000 − 72) ÷ 2 = 536
function place(current) {
  sections.forEach((el, i) => {
    el.getBoundingClientRect = () => ({ top: (i - current) * 1000 + HEADER - 1 })
  })
}

async function setup(labels = LABELS, current = 0) {
  document.body.innerHTML = ''
  document.documentElement.style.setProperty('--header-h', `${HEADER}px`)
  Object.defineProperty(window, 'innerHeight', { configurable: true, value: 1000 })
  Object.defineProperty(window, 'scrollY', { configurable: true, get: () => scrollY })
  Object.defineProperty(document.documentElement, 'scrollHeight', {
    configurable: true,
    value: 9000,
  })
  scrollY = current * 1000
  window.scrollTo = vi.fn()
  sections = labels.map((label) => {
    const el = document.createElement('section')
    el.dataset.homeSection = label
    document.body.appendChild(el)
    return el
  })
  place(current)
  wrapper = mount(HomeScrollProgress, { attachTo: document.body })
  await nextTick()
}

function scrollToSection(current, y = current * 1000) {
  scrollY = y
  place(current)
  window.dispatchEvent(new Event('scroll'))
  return new Promise((done) => requestAnimationFrame(() => done(nextTick())))
}

const opacities = () => wrapper.findAll('.home-dots__dot').map((d) => d.element.style.opacity)

afterEach(() => {
  wrapper?.unmount()
  document.body.innerHTML = ''
  vi.unstubAllGlobals()
})

describe('HomeScrollProgress (FR-BID-01.60)', () => {
  it('구역 수만큼 버튼이 있고 nav 이름 · 버튼 이름은 구역 이름(없으면 「구역 n」)이다', async () => {
    await setup()

    expect(wrapper.find('nav').attributes('aria-label')).toBe('홈 구역')
    expect(wrapper.find('nav').attributes('aria-hidden')).toBeUndefined()
    expect(wrapper.findAll('.home-dots__btn').map((b) => b.attributes('aria-label'))).toEqual([
      '첫 화면 구역으로 이동',
      '마감 임박 구역으로 이동',
      '오늘 올라온 공고 구역으로 이동',
      '서비스 소개 구역으로 이동',
      '구역 5 구역으로 이동',
    ])
    expect(wrapper.findAll('.home-dots__tip')[1].text()).toBe('마감 임박')
  })

  it('구역이 없으면 아무것도 그리지 않는다', async () => {
    await setup([])

    expect(wrapper.find('nav').exists()).toBe(false)
  })

  it('지금 구역 버튼만 aria-current이고 그 점만 긴 알약이다', async () => {
    await setup(LABELS, 2)

    const buttons = wrapper.findAll('.home-dots__btn')
    expect(buttons.map((b) => b.attributes('aria-current'))).toEqual([
      undefined,
      undefined,
      'true',
      undefined,
      undefined,
    ])
    expect(wrapper.findAll('.home-dots__dot--now')).toHaveLength(1)
    expect(buttons[2].find('.home-dots__dot').classes()).toContain('home-dots__dot--now')
  })

  it('점 불투명도는 지금 구역과의 거리에 따라 1 · 0.5 · 0.28 · 0.15 · 0.15다', async () => {
    await setup(LABELS, 0)
    expect(opacities()).toEqual(['1', '0.5', '0.28', '0.15', '0.15'])
  })

  it('자유 스크롤로 지금 구역이 바뀌면 알약 · 옅어지는 정도도 따라간다', async () => {
    await setup(LABELS, 0)
    await scrollToSection(3)

    expect(wrapper.findAll('.home-dots__btn')[3].attributes('aria-current')).toBe('true')
    expect(opacities()).toEqual(['0.15', '0.28', '0.5', '1', '0.5'])
  })

  it('페이지 맨 아래까지 내리면 기준선에 닿지 못한 마지막 구역이 지금 구역이다', async () => {
    await setup(LABELS, 0)
    // 마지막 구역 위 끝이 기준선(536)보다 아래인 채로 맨 아래(9000 − 1000)
    scrollY = 8000
    sections.forEach((el, i) => {
      el.getBoundingClientRect = () => ({ top: [-3000, -2000, -1000, 0, 600][i] })
    })
    window.dispatchEvent(new Event('scroll'))
    await new Promise((done) => requestAnimationFrame(() => done(nextTick())))

    expect(wrapper.findAll('.home-dots__btn')[4].attributes('aria-current')).toBe('true')
  })

  it('점을 누르면 그 구역 위 끝이 고정 헤더 바로 밑에 오게 부드럽게 이동한다', async () => {
    await setup(LABELS, 0)
    vi.stubGlobal(
      'matchMedia',
      vi.fn(() => ({ matches: false })),
    )

    await wrapper.findAll('.home-dots__btn')[2].trigger('click')

    // 구역 2의 화면 위치 2000 + 72 − 1, 지금 scrollY 0 → 2071 − 72 = 1999
    expect(window.scrollTo).toHaveBeenCalledWith({ top: 1999, behavior: 'smooth' })
  })

  // S25(01.59) 구역 올라옴과 합친 크롬 실측: 아직 안 본 구역은 translateY(32px)로 내려가 있어, 그 위치로 계산하면 32px 지나친다
  it('아직 올라오지 않아 아래로 내려가 있는 구역도 제자리 위 끝이 헤더 바로 밑에 오게 이동한다', async () => {
    await setup(LABELS, 0)
    vi.stubGlobal(
      'matchMedia',
      vi.fn(() => ({ matches: false })),
    )
    sections[2].style.transform = 'matrix(1, 0, 0, 1, 0, 32)'
    sections[2].getBoundingClientRect = () => ({ top: 2000 + HEADER - 1 + 32 })

    await wrapper.findAll('.home-dots__btn')[2].trigger('click')

    expect(window.scrollTo).toHaveBeenCalledWith({ top: 1999, behavior: 'smooth' })
  })

  it('첫 화면 점은 맨 위로, 동작 줄이기면 바로 이동한다', async () => {
    await setup(LABELS, 3)
    vi.stubGlobal(
      'matchMedia',
      vi.fn(() => ({ matches: true })),
    )

    await wrapper.findAll('.home-dots__btn')[0].trigger('click')

    expect(window.scrollTo).toHaveBeenCalledWith({ top: 0, behavior: 'auto' })
  })
})

// FR-BID-01.48 (지은 리뷰 #1576 약속)을 그대로 따른다: 1000~1270px에서 「마감 임박」 오른쪽 화살표와 겹쳐 1280px 이상에서만 보인다(360 숨김).
// 테스트는 CSS를 그리지 않아 스타일 글자를 직접 읽는다 (homeReview15.spec.js와 같은 방식)
describe('FR-BID-01.60 보이는 폭 (01.48)', () => {
  it('[1] 점 표시는 min-width 1280px에서만 display: flex이고, 그보다 좁으면(360 포함) 숨긴다', () => {
    const css = readFileSync(resolve(cwd(), 'src/components/home/HomeScrollProgress.vue'), 'utf8')
    const shown = css.match(/@media \(min-width: (\d+)px\) \{\s*\.home-dots \{\s*display: flex;/)
    expect(shown?.[1]).toBe('1280')
    expect(css).toMatch(/\.home-dots \{\s*display: none;/)
    expect(css).not.toMatch(/min-width: 960px/)
  })

  it('[2] 점은 6px, 지금 구역 알약은 6×28 청록이다', () => {
    const css = readFileSync(resolve(cwd(), 'src/components/home/HomeScrollProgress.vue'), 'utf8')
    expect(css).toMatch(
      /\.home-dots__dot \{[^}]*width:\s*6px;[^}]*height:\s*6px;[^}]*background:\s*var\(--accent\)/,
    )
    expect(css).toMatch(/\.home-dots__dot--now \{\s*height:\s*28px;/)
  })

  // 7차 지시(12/18): 점이 화면 끝에 너무 붙어 있다(21px). 점 바깥 끝을 1920 이상 40px, 그보다 좁으면 비율대로(1536 32 · 1280 26.7)
  it('[3] 점 바깥 끝은 화면 오른쪽에서 min(40px, 1920 기준 비율)만큼 안쪽이다 (단추 안쪽 여백 9px을 뺀다)', () => {
    const css = readFileSync(resolve(cwd(), 'src/components/home/HomeScrollProgress.vue'), 'utf8')
    expect(css).toMatch(/\.home-dots \{[^}]*right:\s*calc\(min\(40px,\s*2\.0833vw\)\s*-\s*9px\);/)
    expect(css).toMatch(/\.home-dots__btn \{[^}]*padding:\s*4px 9px;/)
  })
})
