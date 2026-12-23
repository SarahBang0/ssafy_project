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

async function mountList(overrides = {}, path = '/posts') {
  get.mockResolvedValue({ items: [post], page: 1, size: 8, totalCount: 1, ...overrides })
  router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/posts', name: 'posts', component: PostListView }],
  })
  await router.push(path)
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
    vi.restoreAllMocks()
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

  // 12/22 예진: 검색 자리를 제목 줄 오른쪽에서 목록 아래 오른쪽으로 바꿔 자리 기대값을 고침
  it('[6] 검색 칸은 쪽 번호 다음 줄에 하나 있고(제목 줄 · 흰 상자 아님), 검색하면 주소에 검색어가 남고 화면을 위로 올린다', async () => {
    const scrollTo = vi.spyOn(window, 'scrollTo').mockImplementation(() => {})
    await mountList({ totalCount: 17 })

    const box = wrapper.find('.post-list-view__search')
    expect(wrapper.findAll('.search-box')).toHaveLength(1)
    expect(wrapper.find('h1').element.parentElement.contains(box.element)).toBe(false)
    const pages = wrapper.find('nav[aria-label="쪽 넘김"]').element
    expect(pages.compareDocumentPosition(box.element)).toBe(Node.DOCUMENT_POSITION_FOLLOWING)
    expect(box.element.closest('.ui-field-on-page')).not.toBeNull()
    expect(wrapper.find('.post-list-view__search-card').exists()).toBe(false)
    expect(box.element.closest('.ui-card')).toBeNull()

    await box.find('input').setValue(' 지역 ')
    await box.find('.search-box__btn').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.query).toEqual({ keyword: '지역' })
    expect(scrollTo).toHaveBeenCalledTimes(1)
    expect(scrollTo).toHaveBeenCalledWith({ top: 0 })

    // 같은 검색어로 다시 눌러도 결과가 보이게 올린다 (이동은 없다)
    await box.find('.search-box__btn').trigger('click')
    await flushPromises()
    expect(scrollTo).toHaveBeenCalledTimes(2)
  })

  it("[6] 결과 0건이면 검색 칸은 「조건에 맞는 글이 없습니다」 아래에 있고, 건수는 「'검색어' 검색 결과 0 건」이다. 분류만 고르면 문구는 그대로다", async () => {
    await mountList({ items: [], totalCount: 0 }, '/posts?keyword=없는말')

    const count = () => wrapper.find('.post-list-view__count')
    expect(count().text().replace(/\s+/g, ' ')).toBe("'없는말' 검색 결과 0 건")
    expect(wrapper.find('.post-list-view__keyword').attributes('title')).toBe('없는말')
    const message = wrapper.findAll('p').find((el) => el.text() === '조건에 맞는 글이 없습니다')
    expect(
      message.element.compareDocumentPosition(wrapper.find('.post-list-view__search').element),
    ).toBe(Node.DOCUMENT_POSITION_FOLLOWING)

    // 긴 검색어는 줄이고, 「…」 바로 뒤에 닫는 따옴표가 붙는다. 전체는 title에 있다
    const long = '협상에 의한 계약으로 진행한 정보시스템 구축'
    await router.push({ path: '/posts', query: { keyword: long } })
    await flushPromises()
    expect(count().text().replace(/\s+/g, ' ')).toBe(
      "'협상에 의한 계약으로 진행한…' 검색 결과 0 건",
    )
    expect(wrapper.find('.post-list-view__keyword').attributes('title')).toBe(long)

    await router.push('/posts?category=INFO')
    await flushPromises()
    expect(count().text().replace(/\s+/g, ' ')).toBe('검색 결과 0 건')
  })
})
