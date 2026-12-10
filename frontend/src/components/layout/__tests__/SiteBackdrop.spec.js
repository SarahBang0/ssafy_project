import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { nextTick } from 'vue'

import SiteBackdrop from '@/components/layout/SiteBackdrop.vue'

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
