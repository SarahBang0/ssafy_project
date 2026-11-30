import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'

import AppFooter from '../AppFooter.vue'

describe('AppFooter', () => {
  it('서비스 이름과 데이터 출처·수집 시각 기준 문구를 보여 준다', () => {
    const wrapper = mount({ components: { AppFooter }, template: '<v-app><AppFooter /></v-app>' })

    const text = wrapper.find('footer').text()
    expect(text).toContain('공공입찰 알리미')
    expect(text).toContain(
      '데이터 출처: 조달청 나라장터 공공데이터 API · 실시간이 아니라 수집 시각 기준이에요',
    )
  })
})
