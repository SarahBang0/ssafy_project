import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import { getMyComments, getMyPosts, getMyReviews } from '@/api/myActivity'
import MyActivityView from '@/views/posts/MyActivityView.vue'

// FR-MYPAGE-02.4 11번: 가짜 데이터를 끈 배포(VITE_USE_MOCK=false)에서는 「준비 중입니다」만 보이고 API를 부르지 않는다
vi.mock('@/utils/mockMode', () => ({ USE_MOCK: false, isMockEnabled: () => false }))
vi.mock('@/api/myActivity')

let wrapper
afterEach(() => wrapper?.unmount())

describe('FR-MYPAGE-02.4 내 활동 (가짜 데이터 끔)', () => {
  it('[11] 「준비 중입니다」만 보이고 탭 · 예시 표시가 없으며 세 API 모두 부르지 않는다', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/posts/mine', name: 'my-activity', component: MyActivityView }],
    })
    await router.push('/posts/mine')
    wrapper = mount(RouterView, { global: { plugins: [router] } })
    await flushPromises()

    expect(wrapper.find('h1').text()).toBe('내 활동')
    expect(wrapper.find('[data-testid="not-ready"]').text()).toBe('준비 중입니다')
    expect(wrapper.find('[data-testid="mock-note"]').exists()).toBe(false)
    expect(wrapper.find('[role="tablist"]').exists()).toBe(false)
    for (const fn of [getMyPosts, getMyComments, getMyReviews]) expect(fn).not.toHaveBeenCalled()
  })
})
