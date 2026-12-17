import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'

import BidQualificationHelp from '@/components/biddetail/BidQualificationHelp.vue'

// FR-BID-03.22 5번(3차 검수 Z1): 「자격 검사」 제목 옆 물음표 아이콘 → 작은 안내 창
let wrapper
const button = () => wrapper.find('[data-testid="qualification-help-button"]')
const pop = () => wrapper.find('[data-testid="qualification-help-pop"]')

function mountHelp(props = { collectedText: '12월 7일 10:00 기준' }) {
  wrapper = mount(BidQualificationHelp, { props, attachTo: document.body })
}

beforeEach(() => vi.useFakeTimers())
afterEach(() => {
  wrapper?.unmount()
  vi.useRealTimers()
})

describe('BidQualificationHelp', () => {
  it('아이콘을 누르면 안내 두 줄이 보이고, 다시 누르면 닫힌다 (aria-expanded가 따라간다)', async () => {
    mountHelp()
    expect(button().attributes('aria-label')).toBe('자격 검사 안내')
    expect(button().attributes('aria-expanded')).toBe('false')
    expect(pop().exists()).toBe(false)

    await button().trigger('click')
    expect(button().attributes('aria-expanded')).toBe('true')
    expect(
      pop()
        .findAll('p')
        .map((p) => p.text()),
    ).toEqual([
      '나라장터 제한 조건 · 12월 7일 10:00 기준',
      '지역 · 면허는 나라장터 조건으로 판정합니다',
    ])

    await button().trigger('click')
    expect(button().attributes('aria-expanded')).toBe('false')
    expect(pop().exists()).toBe(false)
  })

  it('기준 시각이 없으면 첫 줄 없이 둘째 줄만 보인다', async () => {
    mountHelp({ collectedText: '' })
    await button().trigger('click')
    expect(
      pop()
        .findAll('p')
        .map((p) => p.text()),
    ).toEqual(['지역 · 면허는 나라장터 조건으로 판정합니다'])
  })

  it('연 지 60초가 지나면 저절로 닫히고(59초에는 열려 있다), 열어 둔 채 사라지면 시계도 지운다', async () => {
    mountHelp()
    await button().trigger('click')

    await vi.advanceTimersByTimeAsync(59_000)
    expect(pop().exists()).toBe(true)
    await vi.advanceTimersByTimeAsync(1_000)
    expect(pop().exists()).toBe(false)
    expect(button().attributes('aria-expanded')).toBe('false')
    expect(vi.getTimerCount()).toBe(0)

    // 열어 둔 채 사라지면 60초 시계도 지운다
    await button().trigger('click')
    expect(vi.getTimerCount()).toBe(1)
    wrapper.unmount()
    wrapper = undefined
    expect(vi.getTimerCount()).toBe(0)
  })

  it('Esc로 닫히고 초점이 아이콘으로 돌아온다', async () => {
    mountHelp()
    await button().trigger('click')
    expect(pop().exists()).toBe(true)

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))
    await wrapper.vm.$nextTick()

    expect(pop().exists()).toBe(false)
    expect(document.activeElement).toBe(button().element)
  })
})
