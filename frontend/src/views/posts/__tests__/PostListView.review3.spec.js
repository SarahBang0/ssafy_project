import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import PostListView from '@/views/posts/PostListView.vue'

// FR-BOARD-02.10 배포 검수 12/17 커뮤니티: 목록 네 열 · 검색 자리. http만 목이고 라우터는 실제 vue-router다.
// 열 폭 · 360 쌓기는 jsdom이 그리지 않아 캡처로 확인한다.
vi.mock('@/api/http', () => ({ default: { get: vi.fn() } }))

const get = vi.mocked(http.get)
const LONG_NAME = '주식회사 아주아주긴이름의정보통신기술연구소'

const post = {
  postId: 1,
  category: 'INFO',
  title: '글 제목',
  author: { companyId: 3, companyName: LONG_NAME, withdrawn: false },
  createdAt: '2025-12-20T08:00:00+09:00',
  commentCount: 2,
}

let wrapper
let router

async function mountList() {
  get.mockResolvedValue({ items: [post], page: 1, size: 8, totalCount: 1 })
  router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/posts', name: 'posts', component: PostListView }],
  })
  await router.push('/posts')
  wrapper = mount(RouterView, { global: { plugins: [router] } })
  await flushPromises()
}

describe('FR-BOARD-02.10 게시판 목록 네 열 · 검색 자리', () => {
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  it('[1][2] 한 줄은 분류 · 제목 · 글쓴이 · 작성일 칸으로 나뉘고 머리글 줄은 없다. 긴 회사 이름은 title로 전부 보인다', async () => {
    await mountList()

    const rows = wrapper.findAll('.post-list-view__rows > li')
    expect(rows).toHaveLength(1) // 열 이름 줄 없음
    const link = rows[0].find('.post-list-view__link')
    const body = link.find('.post-list-view__body')
    expect(body.text()).toContain('글 제목')
    expect(body.text()).toContain('[2]')
    expect(body.text()).not.toContain(LONG_NAME)
    expect(body.find('time').exists()).toBe(false)
    expect([...link.element.children].map((el) => el.classList[0])).toEqual([
      'post-list-view__category',
      'post-list-view__body',
      'post-list-view__meta',
    ])
    expect(
      [...link.find('.post-list-view__meta').element.children].map((el) => el.classList[0]),
    ).toEqual(['post-list-view__author', 'post-list-view__date'])
    expect(link.find('.post-list-view__author').attributes('title')).toBe(LONG_NAME)
    expect(link.find('.post-list-view__date time').exists()).toBe(true)
  })

  it('[6] 검색 칸은 「게시판」 제목 줄 안에 있고 흰 검색 상자가 없으며, 검색하면 주소에 검색어가 남는다', async () => {
    await mountList()

    expect(wrapper.findAll('h1')).toHaveLength(1)
    const titleRow = wrapper.find('h1').element.parentElement
    const box = wrapper.find('.post-list-view__search')
    expect(titleRow.contains(box.element)).toBe(true)
    expect(box.element.closest('.ui-field-on-page')).not.toBeNull()
    expect(wrapper.find('.post-list-view__search-card').exists()).toBe(false)
    expect(box.element.closest('.ui-card')).toBeNull()

    await box.find('input').setValue(' 지역 ')
    await box.find('.search-box__btn').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.query).toEqual({ keyword: '지역' })
  })
})
