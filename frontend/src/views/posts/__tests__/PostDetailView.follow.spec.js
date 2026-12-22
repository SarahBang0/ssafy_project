import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getCompanyCard } from '@/api/companyCards'
import { getPost } from '@/api/posts'
import { useAuthStore } from '@/stores/auth'
import PostDetailView from '@/views/posts/PostDetailView.vue'

// FR-FOLLOW-01.7 글 보기의 팔로우 버튼 처음 상태.
// 글쓴이 회사 카드(GET /companies/{id})의 following으로 시작한다. 비로그인 · 내 회사 · 탈퇴한 글쓴이는 카드를 부르지 않는다.
vi.mock('@/api/posts')
vi.mock('@/api/companyCards')

const post = (postId, companyId, extra = {}) => ({
  postId,
  category: 'QUESTION',
  title: `글 ${postId}`,
  content: '본문',
  author: { companyId, companyName: `회사${companyId}`, withdrawn: false },
  mine: false,
  createdAt: '2026-12-04T14:20:00+09:00',
  updatedAt: '2026-12-04T14:20:00+09:00',
  ...extra,
})
// 07 「회사 카드」 응답 모양 (키 11개, 서버 01.9). following은 보는 회원 개인 기준이다.
const card = (companyId, following) => ({
  companyId,
  companyName: `회사${companyId}`,
  industry: 'SW 유지보수',
  regionName: '서울특별시',
  scale: 'SME',
  directProduction: null,
  licenses: [],
  joinedAt: '2026-11-03T10:00:00+09:00',
  followerCount: 1,
  followingCount: 0,
  following,
})
const member = (companyId) => ({
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId,
  companyName: `회사${companyId}`,
})

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

let router
let wrapper
async function mountAt(path, { login = true } = {}) {
  if (login) useAuthStore().setLogin({ accessToken: 'a', member: member(99) })
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', name: 'posts', component: { template: '<p>목록</p>' } },
      { path: '/posts/:postId(\\d+)', name: 'post-detail', component: PostDetailView },
      { path: '/login', name: 'login', component: { template: '<p />' } },
    ],
  })
  await router.push(path)
  wrapper = mount(RouterView, { global: { plugins: [router], stubs: { PostComments: true } } })
  await flushPromises()
}
const followButton = () => wrapper.find('.follow__button')

beforeEach(() => {
  vi.mocked(getPost).mockReset()
  vi.mocked(getPost).mockImplementation(async (id) => post(Number(id), 3))
  vi.mocked(getCompanyCard).mockReset()
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('FR-FOLLOW-01.7 글 보기 팔로우 버튼 처음 상태', () => {
  it('로그인했고 남의 회사 글이면 글쓴이 회사 카드를 불러 following=true면 「팔로잉」으로 시작한다', async () => {
    vi.mocked(getCompanyCard).mockResolvedValue(card(3, true))
    await mountAt('/posts/7')

    expect(getCompanyCard).toHaveBeenCalledTimes(1)
    expect(getCompanyCard).toHaveBeenCalledWith(3)
    expect(followButton().attributes('aria-pressed')).toBe('true')
    expect(followButton().text()).toContain('팔로잉')
  })

  // FR-BOARD-01.14 C5: 팔로우 전에도 검정 채움이 아니라 작은 보조(G3) 버튼이다
  it('[01.14 C5] 팔로우 버튼은 팔로우 전 · 후 모두 작고 연한 보조(G3) 버튼이다', async () => {
    vi.mocked(getCompanyCard).mockResolvedValue(card(3, false))
    await mountAt('/posts/7')

    expect(followButton().classes()).toContain('ui-btn--line')
    expect(followButton().classes()).not.toContain('ui-btn--primary')
    expect(followButton().classes()).toContain('v-btn--size-small')
  })

  it('FR-BOARD-02.10 [8] 글쓴이 줄은 왼쪽 글자 다음 맨 끝이 팔로우 버튼이고, 줄이 접히지 않는다', async () => {
    vi.mocked(getCompanyCard).mockResolvedValue(card(3, false))
    await mountAt('/posts/7')

    const row = wrapper.find('.post-detail-view__meta-row')
    expect(row.classes()).not.toContain('flex-wrap')
    expect(row.element.firstElementChild.className).toContain('post-detail-view__meta')
    expect(row.element.lastElementChild.contains(followButton().element)).toBe(true)
  })

  it('카드 following=false면 「팔로우」로 시작한다', async () => {
    vi.mocked(getCompanyCard).mockResolvedValue(card(3, false))
    await mountAt('/posts/7')

    expect(followButton().attributes('aria-pressed')).toBe('false')
    expect(followButton().text()).toContain('팔로우')
  })

  it('카드 답이 오기 전에는 버튼을 그리지 않는다 (글은 먼저 보인다)', async () => {
    const pending = deferred()
    vi.mocked(getCompanyCard).mockReturnValue(pending.promise)
    await mountAt('/posts/7')

    expect(wrapper.text()).toContain('글 7')
    expect(followButton().exists()).toBe(false)

    pending.resolve(card(3, true))
    await flushPromises()
    expect(followButton().attributes('aria-pressed')).toBe('true')
  })

  it.each([
    ['서버 오류', new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 })],
    ['회사 없음 404', new ApiError({ code: 'COMPANY_NOT_FOUND', message: 'x', status: 404 })],
  ])('카드를 못 불러오면(%s) 「팔로우」로 시작하고 글 화면은 그대로다', async (_, error) => {
    vi.mocked(getCompanyCard).mockRejectedValue(error)
    await mountAt('/posts/7')

    expect(wrapper.text()).toContain('글 7')
    expect(followButton().attributes('aria-pressed')).toBe('false')
  })

  it('비로그인이면 카드를 부르지 않고 「팔로우」로 시작한다', async () => {
    await mountAt('/posts/7', { login: false })

    expect(getCompanyCard).not.toHaveBeenCalled()
    expect(followButton().attributes('aria-pressed')).toBe('false')
  })

  it('내 회사 글이면 카드를 부르지 않고 버튼도 없다', async () => {
    vi.mocked(getPost).mockResolvedValue(post(7, 99, { mine: true }))
    await mountAt('/posts/7')

    expect(getCompanyCard).not.toHaveBeenCalled()
    expect(followButton().exists()).toBe(false)
  })

  it('탈퇴한 글쓴이면 카드를 부르지 않고 버튼도 없다', async () => {
    vi.mocked(getPost).mockResolvedValue(
      post(7, null, { author: { companyId: null, companyName: null, withdrawn: true } }),
    )
    await mountAt('/posts/7')

    expect(getCompanyCard).not.toHaveBeenCalled()
    expect(followButton().exists()).toBe(false)
  })

  it('다른 글로 옮기면 그 글쓴이 카드로 다시 정하고, 앞 글의 늦은 답은 버린다', async () => {
    const first = deferred()
    vi.mocked(getPost).mockImplementation(async (id) => post(Number(id), Number(id) === 7 ? 3 : 4))
    vi.mocked(getCompanyCard).mockImplementation((id) =>
      id === 3 ? first.promise : Promise.resolve(card(4, false)),
    )
    await mountAt('/posts/7')

    await router.push('/posts/8')
    await flushPromises()
    first.resolve(card(3, true))
    await flushPromises()

    expect(getCompanyCard).toHaveBeenLastCalledWith(4)
    expect(followButton().attributes('aria-pressed')).toBe('false')
    expect(followButton().attributes('aria-label')).toContain('회사4')
  })
})
