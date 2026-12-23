import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import { getMyComments, getMyPosts, getMyReviews } from '@/api/myActivity'
import MyActivityView from '@/views/posts/MyActivityView.vue'

// FR-MYPAGE-02.4 「내 활동」 화면 (체크리스트 4~10). 로그인·메뉴(1·2번)와 경로 줄(3번)은 views/__tests__/CommunityLayout.mine.spec.js.
// FR-MYPAGE-02.5: 가짜 데이터를 끈 배포에서도 같은 화면인지는 MyActivityView.mockOff.spec.js. api 모듈만 목이고 라우터는 메모리 기록의 실제 vue-router, 시계는 Date만 고정한다.
vi.mock('@/api/myActivity')

const NOW = new Date('2026-12-18T12:00:00+09:00')

const post = (n, overrides = {}) => ({
  postId: n,
  category: 'QUESTION',
  title: `글 제목 ${n}`,
  author: { companyId: 3, companyName: '우리정보', withdrawn: false },
  bid: null,
  createdAt: '2026-12-18T10:00:00+09:00',
  commentCount: 0,
  ...overrides,
})
const comment = (n, overrides = {}) => ({
  commentId: n,
  postId: 40 + n,
  postTitle: `달린 글 ${n}`,
  summaryLine: `댓글 한 줄 ${n}`,
  createdAt: '2026-12-18T10:00:00+09:00',
  updatedAt: '2026-12-18T10:00:00+09:00',
  ...overrides,
})
const review = (n, overrides = {}) => ({
  reviewId: n,
  agencyCode: '1234567',
  agencyName: '조달청',
  ratingChange: 4,
  ratingPayment: 5,
  ratingCommunication: 3,
  summaryLine: `리뷰 한 줄 ${n}`,
  author: { companyId: 3, companyName: '우리정보', withdrawn: false },
  mine: true,
  participation: null,
  createdAt: '2026-12-05T10:00:00+09:00',
  updatedAt: '2026-12-05T10:00:00+09:00',
  ...overrides,
})
const body = (items, totalCount = items.length) => ({ items, page: 1, size: 8, totalCount })

let router
let wrapper
async function mountAt(path = '/posts/mine') {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts/mine', name: 'my-activity', component: MyActivityView },
      { path: '/posts/new', component: { template: '<p />' } },
      { path: '/posts/:postId(\\d+)', component: { template: '<p />' } },
      { path: '/agencies/:agencyCode', component: { template: '<p />' } },
      { path: '/companies/:companyId', component: { template: '<p />' } },
    ],
  })
  await router.push(path)
  wrapper = mount(RouterView, { global: { plugins: [router] } })
  await flushPromises()
}
const tabButton = (key) => wrapper.find(`[data-tab="${key}"]`)
const text = () => wrapper.text().replace(/\s+/g, ' ')

describe('FR-MYPAGE-02.4 내 활동 화면', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(NOW)
    for (const fn of [getMyPosts, getMyComments, getMyReviews]) vi.mocked(fn).mockReset()
    vi.mocked(getMyPosts).mockResolvedValue(body([post(1), post(2)]))
    vi.mocked(getMyComments).mockResolvedValue(body([comment(1)]))
    vi.mocked(getMyReviews).mockResolvedValue(body([review(1)]))
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    vi.useRealTimers()
  })

  it('[4] 처음 열 때 세 목록 1쪽을 불러 탭에 「글 n · 댓글 n · 리뷰 n」을 보이고, 개수를 못 받은 탭은 숫자가 없다', async () => {
    vi.mocked(getMyPosts).mockResolvedValue(body([post(1)], 12))
    vi.mocked(getMyComments).mockResolvedValue(body([comment(1)], 3))
    vi.mocked(getMyReviews).mockRejectedValue(new Error('실패'))
    await mountAt()

    for (const fn of [getMyPosts, getMyComments, getMyReviews]) {
      expect(fn).toHaveBeenCalledWith({ page: 1, size: 8 })
    }
    expect(tabButton('posts').text()).toBe('글 12')
    expect(tabButton('comments').text()).toBe('댓글 3')
    expect(tabButton('reviews').text()).toBe('리뷰')
    expect(wrapper.find('h1').text()).toBe('내 활동')
    // 수정 · 삭제 단추는 없다
    expect(wrapper.text()).not.toMatch(/수정|삭제/)
  })

  it('[5] ?tab=comments로 열면 댓글 탭이다. 탭을 누르면 주소의 tab만 바뀌고(쪽은 빠짐, 글 탭은 주소에서 빠짐), 틀린 값은 글 탭이다', async () => {
    vi.mocked(getMyComments).mockResolvedValue(body([comment(1)], 20))
    await mountAt('/posts/mine?tab=comments&page=2')

    expect(tabButton('comments').attributes('aria-selected')).toBe('true')
    expect(getMyComments).toHaveBeenCalledWith({ page: 2, size: 8 })

    await tabButton('reviews').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.fullPath).toBe('/posts/mine?tab=reviews')
    expect(tabButton('reviews').attributes('aria-selected')).toBe('true')

    await tabButton('posts').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.fullPath).toBe('/posts/mine')

    await router.push('/posts/mine?tab=foo')
    await flushPromises()
    expect(tabButton('posts').attributes('aria-selected')).toBe('true')
  })

  it('[6] 글 줄은 게시판 줄이고(분류 배지·제목·댓글 수·글쓴이·상대 시각) 줄 전체가 /posts/{postId} 링크다', async () => {
    vi.mocked(getMyPosts).mockResolvedValue(body([post(7, { category: 'INFO', commentCount: 3 })]))
    await mountAt()

    const row = wrapper.find('li.post-list-view__row')
    expect(row.find('a').attributes('href')).toBe('/posts/7')
    expect(row.find('.post-list-view__badge').text()).toBe('정보 공유')
    expect(row.text()).toContain('글 제목 7')
    expect(row.find('[data-testid="post-comment-count"]').text()).toContain('[3]')
    expect(row.text()).toContain('우리정보')
    expect(row.text()).toContain('2시간 전')
  })

  it('[7] 댓글 줄은 첫 줄 summaryLine, 둘째 줄 「글: 제목 · 상대 시각」이고 줄 전체가 그 글 /posts/{postId} 링크다', async () => {
    await mountAt('/posts/mine?tab=comments')

    const row = wrapper.find('li.my-activity__comment')
    expect(row.find('a').attributes('href')).toBe('/posts/41')
    expect(row.find('.my-activity__comment-summary').text()).toBe('댓글 한 줄 1')
    expect(row.find('.my-activity__comment-meta').text().replace(/\s+/g, ' ')).toBe(
      '글: 달린 글 1 · 2시간 전',
    )
    const time = row.find('time')
    expect(time.attributes('datetime')).toBe('2026-12-18T10:00:00+09:00')
    expect(time.attributes('title')).toBe('2026.12.18 10:00')
  })

  it('[8] 리뷰 줄은 기관 리뷰 줄이고(한 줄·회사명·날짜·세부 점수 단추) 기관명이 /agencies/{agencyCode} 링크다', async () => {
    vi.mocked(getMyReviews).mockResolvedValue(
      body([review(1, { agencyCode: 'A 1', agencyName: '서울시청' })]),
    )
    await mountAt('/posts/mine?tab=reviews')

    const row = wrapper.find('.review-tab__row')
    expect(row.find('.review-tab__agency a').attributes('href')).toBe('/agencies/A%201')
    expect(row.find('.review-tab__agency a').text()).toContain('서울시청')
    expect(row.text()).toContain('리뷰 한 줄 1')
    expect(row.find('.review-tab__meta a').attributes('href')).toBe('/companies/3')
    expect(row.text()).toContain('2026.12.05')
    expect(row.find('button[aria-label="세부 점수 펼치기"]').exists()).toBe(true)
  })

  it('[9] 빈 탭은 「아직 쓴 글/댓글/리뷰가 없습니다」이고 「첫 글 쓰기」(/posts/new)는 글 탭에만 있다', async () => {
    for (const fn of [getMyPosts, getMyComments, getMyReviews]) {
      vi.mocked(fn).mockResolvedValue(body([]))
    }
    await mountAt()

    expect(text()).toContain('아직 쓴 글이 없습니다')
    const write = wrapper.find('a[href="/posts/new"]')
    expect(write.text()).toBe('첫 글 쓰기')

    await router.push('/posts/mine?tab=comments')
    await flushPromises()
    expect(text()).toContain('아직 쓴 댓글이 없습니다')
    expect(wrapper.find('a[href="/posts/new"]').exists()).toBe(false)

    await router.push('/posts/mine?tab=reviews')
    await flushPromises()
    expect(text()).toContain('아직 쓴 리뷰가 없습니다')
    expect(wrapper.find('a[href="/posts/new"]').exists()).toBe(false)
  })

  it('[9] 불러오기에 실패하면 「내가 쓴 글을 불러오지 못했습니다」와 「다시 시도」가 보이고, 누르면 그 탭만 다시 불러 개수도 채운다', async () => {
    vi.mocked(getMyPosts).mockRejectedValueOnce(new Error('실패'))
    vi.mocked(getMyPosts).mockResolvedValue(body([post(1)], 5))
    await mountAt()

    expect(wrapper.find('[role="alert"]').text()).toBe('내가 쓴 글을 불러오지 못했습니다')
    expect(tabButton('posts').text()).toBe('글')
    expect(wrapper.find('li.post-list-view__row').exists()).toBe(false)
    const commentCalls = vi.mocked(getMyComments).mock.calls.length

    const retry = wrapper.findAll('button').find((button) => button.text() === '다시 시도')
    await retry.trigger('click')
    await flushPromises()

    expect(getMyPosts).toHaveBeenCalledTimes(2)
    expect(getMyComments).toHaveBeenCalledTimes(commentCalls)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    expect(wrapper.find('li.post-list-view__row').exists()).toBe(true)
    expect(tabButton('posts').text()).toBe('글 5')
  })

  it('[10] 한 쪽 8개로 주소의 page를 따라 부르고(틀린 값은 1쪽), 쪽 이동은 page만 바꾸며(1쪽은 뺌), 쪽 넘침은 「첫 쪽으로」로 돌아온다', async () => {
    vi.mocked(getMyPosts).mockResolvedValue(body([post(1)], 20))
    await mountAt('/posts/mine?page=2')
    expect(getMyPosts).toHaveBeenCalledWith({ page: 2, size: 8 })

    await wrapper.find('button[aria-label="3쪽"]').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.fullPath).toBe('/posts/mine?page=3')
    await wrapper.find('button[aria-label="1쪽"]').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.fullPath).toBe('/posts/mine')

    await router.push('/posts/mine?page=abc')
    await flushPromises()
    expect(getMyPosts).toHaveBeenLastCalledWith({ page: 1, size: 8 })

    vi.mocked(getMyPosts).mockResolvedValue({ items: [], page: 9, size: 8, totalCount: 17 })
    await router.push('/posts/mine?page=9')
    await flushPromises()
    expect(text()).toContain('이 쪽에는 글이 없습니다')
    expect(wrapper.find('nav[aria-label="쪽 넘김"]').exists()).toBe(false)
    vi.mocked(getMyPosts).mockResolvedValue(body([post(1)], 17))
    const first = wrapper.findAll('button').find((button) => button.text() === '첫 쪽으로')
    await first.trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.fullPath).toBe('/posts/mine')
  })

  // 테스트는 CSS를 그리지 않아 스타일 글자를 직접 읽는다. 게시판 분류 칩과 값이 같은지 본다
  it('[FR-MYPAGE-01.32] 960px 미만에서만 탭이 게시판 분류 칩 모양이고, 목록 위 선은 목록 칸이 하나만 그린다', async () => {
    await mountAt()
    expect(wrapper.find('.ui-tabs').classes()).toContain('my-activity__tabs')
    const read = (path) => readFileSync(resolve(cwd(), path), 'utf8')
    const style = read('src/views/posts/MyActivityView.vue').split('<style scoped>')[1]
    const [wide, narrow] = style.split('@media (max-width: 959.98px)')
    const chips = read('src/components/community/PostCategoryChips.vue')
    const rule = (source, selector) =>
      source.slice(source.indexOf(`${selector} {`)).match(/\{([^}]*)\}/)[1]

    expect(wide).not.toContain('my-activity__tabs')
    for (const [mine, board] of [
      [':deep(.ui-tabs__tab)', '.post-category-chips__chip'],
      [':deep(.ui-tabs__tab--active)', '.post-category-chips__chip--active'],
    ]) {
      const looks = rule(chips, board)
        .split('\n')
        .map((text) => text.trim())
        .filter((text) => /^(border|color|background|font-weight)/.test(text))
      expect(looks.length).toBeGreaterThan(0)
      for (const line of looks) expect(rule(narrow, mine)).toContain(line)
    }
    expect(rule(narrow, '.my-activity__tabs.ui-tabs')).toContain('border-bottom: 0')
    // FR-NOTI-02.12: 칩 모양에는 밑줄 선이 없다
    expect(rule(narrow, ':deep(.ui-tabs__tab)::after')).toContain('display: none')
    expect(rule(narrow, '.my-activity__panel')).toContain('border-top: 1px solid var(--line)')
    expect(rule(wide, '.my-activity__rows')).toContain('border-top: 0')
  })
})
