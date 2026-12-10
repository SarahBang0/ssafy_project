import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import AgencyRow from '../AgencyRow.vue'

// FR-FOLLOW-03.10 관심 기관 한 줄 (목록 화면에서의 동작은 FollowingView.spec)
describe('AgencyRow (FR-FOLLOW-03.10)', () => {
  it('팔로우한 날짜를 읽을 수 없으면 「팔로우」 날짜 줄이 없다', () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/:any(.*)*', component: { render: () => null } }],
    })
    const wrapper = mount(AgencyRow, {
      props: { agency: { agencyCode: 'A1', agencyName: '기관1', followedAt: null } },
      global: { plugins: [router] },
    })

    expect(wrapper.text()).toContain('기관1')
    expect(wrapper.find('.text-caption').exists()).toBe(false)
  })
})
