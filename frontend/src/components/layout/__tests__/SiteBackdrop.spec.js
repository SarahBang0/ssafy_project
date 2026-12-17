import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { nextTick } from 'vue'

import SiteBackdrop from '@/components/layout/SiteBackdrop.vue'
import backdropSource from '@/components/layout/SiteBackdrop.vue?raw'

// FR-MYPAGE-01.18 사이트 전체 배경 그래픽: 꾸밈 그림이라 읽기 프로그램에서 감추고, 빛 덩어리 3 · 궤도 선 4 · 빛 점 20을 그린다.
// 움직임 · 마스크 · 동작 줄이기는 CSS라 캡처 · 대비 측정으로 확인한다 (jsdom은 CSS를 계산하지 않는다).
describe('SiteBackdrop', () => {
  it('[1] 읽기 프로그램에서 감춘 꾸밈 그림이다', () => {
    const wrapper = mount(SiteBackdrop)

    expect(wrapper.attributes('aria-hidden')).toBe('true')
    expect(wrapper.find('svg').attributes('focusable')).toBe('false')
    expect(wrapper.find('a, button, input, [tabindex]').exists()).toBe(false)
  })

  it('[2] 빛 덩어리 3개 · 궤도 선 4개 · 빛 점 20개를 그린다', () => {
    const wrapper = mount(SiteBackdrop)

    expect(wrapper.findAll('.site-backdrop__blob')).toHaveLength(3)
    expect(wrapper.findAll('ellipse.site-backdrop__orbit')).toHaveLength(4)
    expect(wrapper.findAll('circle.site-backdrop__dot')).toHaveLength(20)
  })
})

// FR-BID-01.32 4(배포 검수 26 · 34 · 56): 페이지 전체 높이에 한 장. 칸 수 = 페이지 높이 ÷ 화면 높이 올림(최소 1), 짝수 번째 칸은 좌우 뒤집기
describe('SiteBackdrop 페이지 전체 한 장 (FR-BID-01.32)', () => {
  let resizeCb
  beforeEach(() => {
    window.ResizeObserver = class {
      constructor(cb) {
        resizeCb = cb
      }
      observe() {}
      disconnect() {}
    }
    Object.defineProperty(window, 'innerHeight', { configurable: true, value: 1000 })
  })
  afterEach(() => {
    delete window.ResizeObserver
    vi.restoreAllMocks()
  })

  it('페이지가 화면 2.3배 높이면 칸 3개, 짝수 번째(2번째) 칸만 뒤집는다. 높이가 줄면 다시 센다', async () => {
    let height = 2300
    vi.spyOn(HTMLElement.prototype, 'getBoundingClientRect').mockImplementation(() => ({ height }))
    const wrapper = mount(SiteBackdrop)
    await nextTick()

    const tiles = wrapper.findAll('[data-testid="site-backdrop-tile"]')
    expect(tiles).toHaveLength(3)
    expect(tiles.map((t) => t.classes().includes('site-backdrop__tile--flip'))).toEqual([
      false,
      true,
      false,
    ])
    expect(wrapper.findAll('ellipse.site-backdrop__orbit')).toHaveLength(12)

    height = 900
    resizeCb()
    await nextTick()
    expect(wrapper.findAll('[data-testid="site-backdrop-tile"]')).toHaveLength(1)
    wrapper.unmount()
  })
})

// FR-MYPAGE-01.24: 본문 양끝에서 바깥으로 화면 폭 9.9%까지 4%, 그 바깥 약 8vw에 걸쳐 원래 진하기로 (jsdom은 CSS를 계산하지 않아 스타일 문자열로 본다)
describe('SiteBackdrop 본문 양옆 덮개 마스크 (FR-MYPAGE-01.24)', () => {
  const style = backdropSource.slice(backdropSource.indexOf('<style'))
  const maskDecl = style.match(/(?<!-webkit-)mask-image:\s*([^;]+);/)?.[1] ?? ''
  const gradient = maskDecl.startsWith('var(')
    ? (style.match(new RegExp(`${maskDecl.slice(4, -1)}:\\s*([^;]+);`))?.[1] ?? '')
    : maskDecl

  // [1]~[3](9.9vw 4% 덮개 구간 + 8vw 페이드)은 FR-MYPAGE-01.27이 「덮개 구간 없이 본문 끝에서 바로 넓은 페이드」로 바꿈 → 01.27 [1]~[3]이 대신 본다
  it('[2] 마스크가 본문 가장자리 + 페이드 위치를 쓰고 옛 ±80px 위치는 쓰지 않는다', () => {
    expect(gradient).toContain('var(--backdrop-half)')
    expect(gradient).toContain('var(--backdrop-fade)')
    expect(gradient).toContain('var(--backdrop-inner)')
    expect(gradient).not.toContain('80px')
  })

  it('[4] 중간 정지점이 있어 끊긴 경계 없이 부드럽게 이어진다', () => {
    const stops = gradient.split(/,\s*(?![^(]*\))/).slice(1)
    const mids = stops.filter((st) => /rgb\(0 0 0 \/ 0?\.\d+\)/.test(st))
    expect(mids.length).toBeGreaterThanOrEqual(2)
  })
})

// FR-MYPAGE-01.27 (5차 검수 S21): 4% 평평한 구간 + 직선 페이드의 꺾이는 곳이 세로 선으로 보여, 본문 끝에서 바로 넓고 부드럽게 올라가는 한 구간으로
describe('SiteBackdrop 양옆 덮개 한 구간 그라데이션 (FR-MYPAGE-01.27)', () => {
  const style = backdropSource.slice(backdropSource.indexOf('<style'))
  const maskDecl = style.match(/(?<!-webkit-)mask-image:\s*([^;]+);/)?.[1] ?? ''
  const gradient = maskDecl.startsWith('var(')
    ? (style.match(new RegExp(`${maskDecl.slice(4, -1)}:\\s*([^;]+);`))?.[1] ?? '')
    : maskDecl
  // 마지막 정지점 뒤에 붙어 오는 linear-gradient의 닫는 괄호는 뗀다
  const stops = gradient
    .replace(/\s*\)\s*$/, '')
    .split(/,\s*(?![^(]*\))/)
    .slice(1)
  const alpha = (st) =>
    st.startsWith('#000')
      ? 1
      : st.startsWith('var(--backdrop-inner)')
        ? 0.04
        : Number(st.match(/rgb\(0 0 0 \/ (0?\.\d+)\)/)?.[1])

  it('[1] 평평한 덮개 구간 없이, 페이드 폭은 max(240px, 16vw)', () => {
    expect(style).not.toMatch(/--backdrop-cover/)
    expect(style).toMatch(/--backdrop-fade:\s*max\(240px,\s*16vw\)\s*;/)
  })

  it('[2] 4%는 본문 양끝에서만 시작하고, 그 바깥 페이드 폭 끝에서 불투명 #000', () => {
    const inner = stops.filter((st) => st.startsWith('var(--backdrop-inner)'))
    expect(inner).toEqual([
      'var(--backdrop-inner) calc(50% - var(--backdrop-half))',
      'var(--backdrop-inner) calc(50% + var(--backdrop-half))',
    ])
    expect(stops[0]).toBe('#000 calc(50% - var(--backdrop-half) - var(--backdrop-fade))')
    expect(stops[stops.length - 1]).toBe(
      '#000 calc(50% + var(--backdrop-half) + var(--backdrop-fade))',
    )
  })

  it('[3] 한쪽 정지점 9개(중간 7개)로 여러 단계, 바깥에서 안쪽으로 진하기가 줄곧 줄었다가 다시 늘어난다', () => {
    expect(stops).toHaveLength(18)
    const values = stops.map(alpha)
    values.forEach((v) => expect(Number.isFinite(v)).toBe(true))
    for (let i = 1; i < 9; i += 1) expect(values[i]).toBeLessThan(values[i - 1])
    for (let i = 10; i < 18; i += 1) expect(values[i]).toBeGreaterThan(values[i - 1])
    expect(values.slice(9)).toEqual(values.slice(0, 9).reverse())
  })
})

// FR-MYPAGE-01.27 5번(6차 지시 S21 보완): 홈 「마감 임박」 · 「오늘 올라온 공고」 목록 뒤 화면 폭 흰 판(.home-sections__board::before,
// inset … calc(50% - 50vw))이 2560 · 1920에서 가로 흰 띠로 보였다. 홈 구역도 이 공통 배경 한 장만 쓴다.
describe('홈 구역은 공통 배경만 쓴다 (FR-MYPAGE-01.27 5번)', () => {
  it('[5] 홈 아래 구역에 화면 폭(50vw · 100vw) 흰 판이 없다', async () => {
    const { default: sections } = await import('@/components/HomeSections.vue?raw')
    const style = sections.slice(sections.indexOf('<style'))

    expect(style).not.toMatch(/\.home-sections__board::before/)
    expect(style).not.toMatch(/50vw|100vw/)
    expect(style).not.toMatch(/--board-white/)
  })
})
