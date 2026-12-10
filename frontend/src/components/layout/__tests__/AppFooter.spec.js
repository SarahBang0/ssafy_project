import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'

import AppFooter from '../AppFooter.vue'

describe('AppFooter', () => {
  // 문구는 디자인 시안 v2 푸터(377:4383)를 따른다 (FR-MYPAGE-01.9, 하십시오체 · 끝 온점 없음). 출처 · 수집 시각 기준을 알리는 뜻은 같다.
  it('서비스 이름과 데이터 출처·수집 시각 기준 문구를 보여 준다', () => {
    const wrapper = mount({ components: { AppFooter }, template: '<v-app><AppFooter /></v-app>' })

    const text = wrapper.find('footer').text()
    expect(text).toContain('입찰떡')
    expect(text).toContain(
      '데이터 출처: 조달청 나라장터 공공데이터 API · 실시간이 아닌 수집 시각 기준',
    )
  })

  it('[#978] 글은 본문과 같은 좌우 여백 칸(app-footer__inner) 안에 있고 v-container를 쓰지 않는다', () => {
    const wrapper = mount({ components: { AppFooter }, template: '<v-app><AppFooter /></v-app>' })

    const inner = wrapper.find('footer .app-footer__inner')
    expect(inner.exists()).toBe(true)
    expect(inner.text()).toContain('입찰떡')
    expect(wrapper.find('footer .v-container').exists()).toBe(false)
  })
})
