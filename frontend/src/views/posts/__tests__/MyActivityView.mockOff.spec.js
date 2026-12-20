import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import { getMyComments, getMyPosts, getMyReviews } from '@/api/myActivity'
import MyActivityView from '@/views/posts/MyActivityView.vue'

// FR-MYPAGE-02.5 3번: 가짜 데이터를 끈 배포(VITE_USE_MOCK=false)에서도 「준비 중입니다」 없이 탭 · 목록을 보이고 세 API를 부른다.
// (02.4 때의 「준비 중입니다만 보이고 API를 부르지 않는다」는 02.5에서 요구사항이 바뀌어 지웠다)
vi.mock('@/utils/mockMode', () => ({ USE_MOCK: false, isMockEnabled: () => false }))
vi.mock('@/api/myActivity')

let wrapper
afterEach(() => wrapper?.unmount())

describe('FR-MYPAGE-02.5 내 활동 (가짜 데이터 끔)', () => {
  it('[3] 「준비 중입니다」 · 예시 표시 없이 탭과 글 목록을 보이고 세 API를 1쪽으로 부른다', async () => {
    const empty = { items: [], page: 1, size: 8, totalCount: 0 }
    vi.mocked(getMyPosts).mockResolvedValue({
      ...empty,
      totalCount: 1,
      items: [
        {
          postId: 18,
          category: 'QUESTION',
          title: '협상 계약 제안서 분량 질문',
          author: { companyId: 3, companyName: '우리정보', withdrawn: false },
          bid: null,
          createdAt: '2026-12-18T10:00:00+09:00',
          commentCount: 0,
        },
      ],
    })
    vi.mocked(getMyComments).mockResolvedValue(empty)
    vi.mocked(getMyReviews).mockResolvedValue(empty)
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/posts/mine', name: 'my-activity', component: MyActivityView },
        { path: '/posts/:postId(\\d+)', component: { template: '<p />' } },
      ],
    })
    await router.push('/posts/mine')
    wrapper = mount(RouterView, { global: { plugins: [router] } })
    await flushPromises()

    expect(wrapper.find('[data-testid="not-ready"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="mock-note"]').exists()).toBe(false)
    expect(wrapper.find('[role="tablist"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('협상 계약 제안서 분량 질문')
    for (const fn of [getMyPosts, getMyComments, getMyReviews]) {
      expect(fn).toHaveBeenCalledWith({ page: 1, size: 8 })
    }
  })
})
