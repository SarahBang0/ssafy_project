import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import UiStatGrid from '@/components/ui/UiStatGrid.vue'

// 정보 요약 칸: 값은 그대로 보이고, 「 · 」로 나눈 조각마다 한 덩어리(조각 사이에서만 줄바꿈, FR-USER-03.17)
describe('UiStatGrid', () => {
  it('이름과 값을 보이고, 값의 「 · 」 조각은 각각 한 덩어리다', () => {
    const wrapper = mount(UiStatGrid, {
      props: {
        items: [
          { label: '기준 시각', value: '12월 8일 10:00 기준 · 실시간 아님', small: true },
          { label: '배정예산', value: '15억 5,356만원' },
        ],
      },
    })

    const dds = wrapper.findAll('dd')
    expect(wrapper.findAll('dt').map((dt) => dt.text())).toEqual(['기준 시각', '배정예산'])
    expect(dds[0].text()).toBe('12월 8일 10:00 기준 · 실시간 아님')
    expect(dds[0].findAll('.ui-stats__part').map((p) => p.text())).toEqual([
      '12월 8일 10:00 기준',
      '실시간 아님',
    ])
    expect(dds[0].classes()).toContain('ui-stats__value--small')
    expect(dds[1].findAll('.ui-stats__part').map((p) => p.text())).toEqual(['15억 5,356만원'])
  })
})
