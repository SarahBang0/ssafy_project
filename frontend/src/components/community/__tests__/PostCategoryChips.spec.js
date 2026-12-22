import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import PostCategoryChips from '@/components/community/PostCategoryChips.vue'

const chips = (active) =>
  ['ALL', 'QUESTION', 'FREE'].map((key) => ({
    key,
    label: key,
    to: `/posts?category=${key}`,
    active: key === active,
  }))

// jsdom은 배치를 계산하지 않아 목록(폭 0~200)과 칩(자리)의 좌표를 정해 준다
const LEFT = { ALL: 4, QUESTION: 80, FREE: 260 }
function fakeLayout() {
  vi.spyOn(Element.prototype, 'getBoundingClientRect').mockImplementation(function () {
    if (this.tagName === 'UL') return { left: 0, right: 200 }
    const left = LEFT[this.textContent.trim()] - this.closest('ul').scrollLeft
    return { left, right: left + 60 }
  })
}

let wrapper
afterEach(() => {
  wrapper?.unmount()
  vi.restoreAllMocks()
})

describe('PostCategoryChips (FR-MYPAGE-01.32 2-2)', () => {
  it('고른 칩이 가로로 가려져 있으면 처음 그릴 때와 고른 칩이 바뀔 때 목록을 밀어 보이게 한다', async () => {
    fakeLayout()
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/posts', component: { render: () => null } }],
    })
    wrapper = mount(PostCategoryChips, {
      props: { chips: chips('FREE') },
      global: { plugins: [router] },
    })
    await flushPromises()
    const list = wrapper.find('ul').element
    expect(list.scrollLeft).toBe(124) // 오른쪽 끝 320 - (200 - 여백 4)

    await wrapper.setProps({ chips: chips('ALL') })
    await flushPromises()
    expect(list.scrollLeft).toBe(0)
  })
})
