import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'

import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { nextTick } from 'vue'

import HomeScrollProgress from '@/components/home/HomeScrollProgress.vue'

// FR-BID-01.47 (3차 시안 Z17): 오른쪽 세로 구역 표시. 왼쪽 막대 채움 높이 · aria-hidden을 보던 검사는 점 표시로 바뀌어 아래 검사로 대신한다.
const LABELS = ['첫 화면', '마감 임박', '오늘 올라온 공고', '맞춤 공고', undefined]

let wrapper
let sections = []

// jsdom에는 배치가 없어서 구역마다 화면 위에서의 거리(top)를 지어 낸다. probe(화면 가운데)는 innerHeight ÷ 2
async function setup(labels = LABELS, current = 0) {
  document.body.innerHTML = ''
  sections = labels.map((label, i) => {
    const el = document.createElement('section')
    el.className = 'home-snap'
    if (label) el.dataset.snapLabel = label
    el.scrollIntoView = vi.fn()
    document.body.appendChild(el)
    el.getBoundingClientRect = () => ({ top: (i - current) * 1000 - 1 })
    return el
  })
  wrapper = mount(HomeScrollProgress, { attachTo: document.body })
  await nextTick()
}

function scrollTo(current) {
  sections.forEach((el, i) => {
    el.getBoundingClientRect = () => ({ top: (i - current) * 1000 - 1 })
  })
  window.dispatchEvent(new Event('scroll'))
  return new Promise((resolve) => requestAnimationFrame(() => resolve(nextTick())))
}

const opacities = () => wrapper.findAll('.home-dots__dot').map((d) => d.element.style.opacity)

afterEach(() => {
  wrapper?.unmount()
  document.body.innerHTML = ''
  vi.unstubAllGlobals()
})

describe('HomeScrollProgress', () => {
  it('구역 수만큼 버튼이 있고 nav 이름 · 버튼 이름은 구역 이름(없으면 「구역 n」)이다', async () => {
    await setup()

    expect(wrapper.find('nav').attributes('aria-label')).toBe('홈 구역')
    expect(wrapper.find('nav').attributes('aria-hidden')).toBeUndefined()
    expect(wrapper.findAll('.home-dots__btn').map((b) => b.attributes('aria-label'))).toEqual([
      '첫 화면 구역으로 이동',
      '마감 임박 구역으로 이동',
      '오늘 올라온 공고 구역으로 이동',
      '맞춤 공고 구역으로 이동',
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

  it('스크롤해서 지금 구역이 바뀌면 옅어지는 정도도 함께 옮겨 간다', async () => {
    await setup(LABELS, 0)
    await scrollTo(3)

    expect(wrapper.findAll('.home-dots__btn')[3].attributes('aria-current')).toBe('true')
    expect(opacities()).toEqual(['0.15', '0.28', '0.5', '1', '0.5'])
  })

  it('점을 누르면 그 구역으로 부드럽게 스크롤한다', async () => {
    await setup()
    vi.stubGlobal(
      'matchMedia',
      vi.fn(() => ({ matches: false })),
    )

    await wrapper.findAll('.home-dots__btn')[1].trigger('click')

    expect(sections[1].scrollIntoView).toHaveBeenCalledWith({ behavior: 'smooth' })
  })

  it('동작 줄이기면 바로 이동한다', async () => {
    await setup()
    vi.stubGlobal(
      'matchMedia',
      vi.fn(() => ({ matches: true })),
    )

    await wrapper.findAll('.home-dots__btn')[3].trigger('click')

    expect(sections[3].scrollIntoView).toHaveBeenCalledWith({ behavior: 'auto' })
  })
})

// FR-BID-01.48 (지은 리뷰 #1576 약속): 1000~1270px에서 「마감 임박」 오른쪽 화살표와 겹쳐 1280px 이상에서만 보인다.
// 테스트는 CSS를 그리지 않아 스타일 글자를 직접 읽는다 (homeReview15.spec.js와 같은 방식)
describe('FR-BID-01.48 보이는 폭', () => {
  it('[1] 점 표시는 min-width 1280px에서만 display: flex이고, 960 규칙은 없다', () => {
    const css = readFileSync(resolve(cwd(), 'src/components/home/HomeScrollProgress.vue'), 'utf8')
    const shown = css.match(/@media \(min-width: (\d+)px\) \{\s*\.home-dots \{\s*display: flex;/)
    expect(shown?.[1]).toBe('1280')
    expect(css).not.toMatch(/min-width: 960px/)
  })
})
