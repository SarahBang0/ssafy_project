import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import UiChangedBadge from '../UiChangedBadge.vue'

// FR-BID-03.26 (#1696): 「변경됨」 링크는 보조 배지 모양이고, 글자 · 주소 · aria-label은 그대로다
describe('UiChangedBadge (FR-BID-03.26)', () => {
  it('[e] 변경 내역(#bid-changes)으로 가는 링크이고 글자 · aria-label이 그대로다', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/bids/:bidNo', component: { template: '<div />' } }],
    })
    router.push('/bids/R1')
    await router.isReady()
    const wrapper = mount(UiChangedBadge, {
      props: { bidNo: 'R26BK01774739' },
      global: { plugins: [router] },
    })

    expect(wrapper.element.tagName).toBe('A')
    expect(wrapper.attributes('href')).toBe('/bids/R26BK01774739#bid-changes')
    expect(wrapper.attributes('aria-label')).toBe('변경됨, 변경 내역 보기')
    expect(wrapper.text()).toBe('변경됨')
    expect(wrapper.classes()).toContain('ui-changed-badge')
  })
})
