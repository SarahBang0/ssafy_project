// FR-MYPAGE-01.10 (디자인 시안 v2): D-3 이내 칩 색이 빨강(error)에서 청록(secondary)으로 바뀌어 기대 클래스를 bg-secondary로 고침. 날수 경계 확인은 그대로다.
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import DdayChip from '@/components/DdayChip.vue'

// FR-WATCH-03.6 공통 마감 날수 칩 (docs/tdd/FR-WATCH-03/FR-WATCH-03.6.md 케이스 13번 정한 것, BidCard와 같은 색 규칙)

const NOW = new Date('2026-12-03T10:00:00+09:00')

function mountChip(props = {}) {
  return mount(DdayChip, { props: { closeAt: '2026-12-04T10:00:00+09:00', now: NOW, ...props } })
}

describe('FR-WATCH-03.6 DdayChip', () => {
  it('[D-1] 마감이 내일이면 「D-1」 글자를 그린다', () => {
    const wrapper = mountChip()

    expect(wrapper.text()).toBe('D-1')
  })

  it('[D-2] prefix를 주면 「의견 D-1」처럼 앞에 붙인다', () => {
    const wrapper = mountChip({ prefix: '의견 ' })

    expect(wrapper.text()).toBe('의견 D-1')
  })

  it('[D-3] 마감이 지났으면 「마감」을 그린다', () => {
    const wrapper = mountChip({ closeAt: '2026-12-03T09:59:00+09:00' })

    expect(wrapper.text()).toBe('마감')
  })

  it.each([
    ['null', null],
    ['읽을 수 없는 글자', 'abc'],
  ])('[D-4] closeAt이 %s이면 칩을 그리지 않는다', (_label, closeAt) => {
    const wrapper = mountChip({ closeAt, prefix: '의견 ' })

    expect(wrapper.find('.v-chip').exists()).toBe(false)
    expect(wrapper.text()).toBe('')
  })

  it.each([
    ['2026-12-03T17:00:00+09:00', 'D-day', 'bg-secondary'],
    ['2026-12-06T10:00:00+09:00', 'D-3', 'bg-secondary'],
    ['2026-12-07T10:00:00+09:00', 'D-4', 'text-primary'],
    ['2026-12-03T09:59:00+09:00', '마감', 'text-grey'],
  ])(
    '[D-5] 마감 %s이면 「%s」 칩에 %s 클래스가 붙는다 (D-3 이내만 청록)',
    (closeAt, label, cls) => {
      const wrapper = mountChip({ closeAt })

      const chip = wrapper.find('.v-chip')
      expect(chip.text()).toBe(label)
      expect(chip.classes()).toContain(cls)
    },
  )
})
