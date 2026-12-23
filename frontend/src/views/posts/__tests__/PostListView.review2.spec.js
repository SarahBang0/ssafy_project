import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import CommunityTitle from '@/components/community/CommunityTitle.vue'
import PostListView from '@/views/posts/PostListView.vue'

// FR-BOARD-02.9 배포 검수 2차 M1~M6 (BOARD.md 수용 기준 8번: 새 테스트 6개 이하).
// http만 목이고 라우터는 메모리 기록의 실제 vue-router다. CSS는 jsdom이 그리지 않아 머리띠 스타일은 소스 글자를 읽는다 (searchReview2.spec.js와 같은 방식).
vi.mock('@/api/http', () => ({ default: { get: vi.fn() } }))

const get = vi.mocked(http.get)
const read = (path) => readFileSync(resolve(cwd(), path), 'utf8')

function post(n) {
  return {
    postId: n,
    category: 'QUESTION',
    title: `글 제목 ${n}`,
    author: { companyId: 3, companyName: '우리정보', withdrawn: false },
    createdAt: '2026-12-03T08:00:00+09:00',
  }
}

let wrapper

async function mountList(response) {
  if (response instanceof Error) get.mockRejectedValue(response)
  else get.mockResolvedValue(response)
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', name: 'posts', component: PostListView },
      { path: '/posts/:postId(\\d+)', name: 'post-detail', component: CommunityTitle },
    ],
  })
  await router.push('/posts')
  wrapper = mount(RouterView, { global: { plugins: [router] } })
  await flushPromises()
}

describe('FR-BOARD-02.9 커뮤니티 목록 2차 검수', () => {
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  // FR-BOARD-02.10 6번: 흰 검색 상자와 상자 아래 간격(mb-8)이 없어지고 검색 칸이 목록 아래로 옮겨 그 기대값을 고침. 검색창 모양 확인은 그대로다.
  it('M2 검색창은 공고 검색과 같은 G2 검색창(hero 아님)이고, 흰 검색 상자는 없다', async () => {
    await mountList({ items: [post(1)], page: 1, size: 8, totalCount: 1 })

    const box = wrapper.find('.post-list-view__search')
    expect(box.classes()).toContain('search-box')
    expect(box.classes()).not.toContain('search-box--hero')
    expect(wrapper.find('.post-list-view__search-card').exists()).toBe(false)
  })

  // FR-BOARD-01.15 4번: 머리띠 그림이 chat-128(흐림) → band-420 + 말풍선 SVG로 바뀌어 첫 두 줄 기대값을 고침. 숨쉬기 확인은 그대로다.
  it('M3 커뮤니티 머리띠 그림은 band-420(+말풍선 SVG)이고 4초에 scale 1↔1.03(transform만) 숨쉬며 동작 줄이기면 멈춘다. 다른 구역 머리띠도 band-420이다', () => {
    const layout = read('src/views/CommunityLayout.vue')
    expect(layout).toContain("@/assets/chaltteok/band-420.jpg'")
    expect(layout).not.toMatch(/import .*chat-128/)
    expect(layout).toMatch(/animation:\s*community-layout-breathe 4s ease-in-out infinite/)
    const keyframes = layout.slice(layout.indexOf('@keyframes community-layout-breathe'))
    expect(keyframes.slice(0, 200)).toContain('transform: scale(1);')
    expect(keyframes.slice(0, 200)).toContain('transform: scale(1.03);')
    expect(keyframes.slice(0, 200)).not.toMatch(/opacity|top|left|width|height/)
    const reduce = layout.slice(layout.indexOf('@media (prefers-reduced-motion: reduce)'))
    expect(reduce.slice(0, 120)).toMatch(/animation:\s*none/)
    expect(read('src/components/layout/SectionShell.vue')).toContain('band-420.jpg')
  })

  // FR-BOARD-02.10 3번: 600 이상의 배지 가운데 정렬이 왼쪽 정렬로 바뀌어 기대값을 고침. 배지 모양 확인은 그대로다.
  it('M4 목록 줄 분류 배지는 공고 목록의 분류 · 협상 칩과 같은 UiChip(soft)이고, 모든 폭에서 줄 왼쪽에 붙는다', async () => {
    await mountList({ items: [post(1)], page: 1, size: 8, totalCount: 1 })

    const cell = wrapper.find('.post-list-view__category')
    expect(cell.classes()).toEqual(expect.arrayContaining(['d-flex', 'justify-start']))
    expect(cell.classes()).not.toContain('justify-sm-center')
    const badge = cell.find('.ui-chip')
    expect(badge.text()).toBe('질문')
    expect(badge.classes()).toContain('ui-chip--soft')
    expect(cell.find('.v-chip').exists()).toBe(false)
  })

  it('M5 쪽 넘김은 총 쪽수가 2 이상일 때만 보이고, 한 쪽(8개 이하)이거나 쪽 초과(빈 목록인데 건수 있음)면 숨는다', async () => {
    await mountList({ items: [post(1)], page: 1, size: 8, totalCount: 17 })
    expect(wrapper.find('nav[aria-label="쪽 넘김"]').exists()).toBe(true)
    wrapper.unmount()

    await mountList({ items: [post(1)], page: 1, size: 8, totalCount: 8 })
    expect(wrapper.find('nav[aria-label="쪽 넘김"]').exists()).toBe(false)
    wrapper.unmount()

    await mountList({ items: [], page: 9, size: 8, totalCount: 17 })
    expect(wrapper.text()).toContain('이 쪽에는 글이 없습니다')
    expect(wrapper.find('nav[aria-label="쪽 넘김"]').exists()).toBe(false)
  })

  it('M6 「글쓰기」는 건수 줄 오른쪽 정렬 칸 옆 검정 버튼 하나이고(/posts/new), 불러오기에 실패해도 보인다', async () => {
    await mountList({ items: [post(1)], page: 1, size: 8, totalCount: 1 })

    const buttons = wrapper.findAll('a[href="/posts/new"]')
    expect(buttons).toHaveLength(1)
    const sort = wrapper.find('[data-testid="post-sort"]')
    expect(buttons[0].element.parentElement).toBe(sort.element.parentElement)
    expect(buttons[0].element.closest('.post-list-view__count-row')).not.toBeNull()
    expect(buttons[0].classes()).toContain('ui-btn--primary')
    expect(buttons[0].text()).toBe('글쓰기')
    wrapper.unmount()

    await mountList(new Error('서버 오류'))
    expect(wrapper.text()).toContain('글 목록을 불러오지 못했습니다')
    expect(wrapper.findAll('a[href="/posts/new"]')).toHaveLength(1)
  })

  it('M6 글 보기(post-detail)의 제목 줄에는 폭이 좁아도 「글쓰기」가 없다', async () => {
    window.innerWidth = 360
    window.dispatchEvent(new Event('resize'))
    await new Promise((resolve) => setTimeout(resolve, 150))
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        {
          path: '/posts/:postId(\\d+)',
          name: 'post-detail',
          component: { render: () => null },
        },
      ],
    })
    await router.push('/posts/3')
    wrapper = mount(CommunityTitle, { props: { title: '게시판' }, global: { plugins: [router] } })
    await flushPromises()

    expect(wrapper.find('h1').text()).toBe('게시판')
    expect(wrapper.text()).not.toContain('글쓰기')
    expect(wrapper.find('a').exists()).toBe(false)
  })

  it('[FR-MYPAGE-01.32][FR-BOARD-02.13] 날짜는 오른쪽 맞춤이고, 960px 미만에서만 공고 칩이 댓글 수 뒤로 간다', () => {
    const style = read('src/components/posts/PostListRow.vue').split('<style scoped>')[1]
    expect(style).toMatch(/\.post-list-view__date \{[^}]*text-align: right/)
    expect(style).toMatch(
      /@media \(max-width: 959\.98px\) \{\s*\.post-list-view__bid \{\s*order: 1;/,
    )
    expect(style.match(/\border:/g)).toHaveLength(1)
    expect(style).not.toMatch(/margin-left: auto/)
  })
})
