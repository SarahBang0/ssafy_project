import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { RouterView } from 'vue-router'

import { refresh } from '@/api/auth'
import { getMyComments, getMyPosts, getMyReviews } from '@/api/myActivity'
import router from '@/router'
import { useAuthStore } from '@/stores/auth'

// FR-MYPAGE-02.4 「내 활동」: 1번(로그인 필요 주소)·2번(메뉴 길) + 3번(경로 줄·제목). CommunityLayout.spec.js와 같은 방식(실제 router · 실제 틀 · 실제 화면)
vi.mock('@/api/auth')
vi.mock('@/api/myActivity')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

const originalWidth = window.innerWidth
// Vuetify display는 창 너비와 resize 이벤트를 따른다 (CommunityLayout.spec.js와 같은 방식).
async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

let wrapper
async function mountAt(path, width = 1280) {
  await setWidth(width)
  await router.push(path)
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const lnb = () => wrapper.find('nav[aria-label="커뮤니티"]')
const tabs = () => wrapper.find('nav[aria-label="커뮤니티 메뉴"]')
const crumbs = () => wrapper.find('nav[aria-label="경로"]')
const guide = () => wrapper.find('.community-layout__guide')
const mineLink = (root) => root.findAll('a').find((a) => a.text() === '내 활동')
const categoryLinks = (root) =>
  root
    .findAll('a')
    .filter((a) => ['전체', '질문', '정보 공유', '입찰 후기', '자유'].includes(a.text()))

describe('FR-MYPAGE-02.4 내 활동: 틀 · 길', () => {
  beforeEach(() => {
    const empty = { items: [], page: 1, size: 8, totalCount: 0 }
    vi.mocked(getMyPosts).mockResolvedValue(empty)
    vi.mocked(getMyComments).mockResolvedValue(empty)
    vi.mocked(getMyReviews).mockResolvedValue(empty)
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })
  })
  afterEach(async () => {
    wrapper?.unmount()
    wrapper = undefined
    await router.replace('/')
    await setWidth(originalWidth)
  })

  it('[1] 라우트(실제 router): 로그인 상태 /posts/mine은 my-activity 화면이고, 비로그인이면 /login?redirect=/posts/mine으로 간다', async () => {
    await router.push('/posts/mine?tab=reviews')
    expect(router.currentRoute.value.name).toBe('my-activity')
    expect(router.currentRoute.value.meta.requiresAuth).toBe(true)

    useAuthStore().clear() // 로그아웃 상태
    await router.replace('/')
    await router.push('/posts/mine?tab=reviews')
    expect(router.currentRoute.value.path).toBe('/login')
    expect(router.currentRoute.value.query.redirect).toBe('/posts/mine?tab=reviews')
  })

  it('[2] 960px 이상: LNB 맨 끝(기관 리뷰 아래)에 「내 활동」 묶음이 로그인했을 때만 있고, 그 화면에서는 이 묶음만 지금 항목이다', async () => {
    await mountAt('/posts')

    const names = lnb()
      .findAll('.side-nav__group-title')
      .map((el) => el.text())
    expect(names).toEqual(['게시판', '기관 리뷰', '내 활동'])
    expect(mineLink(lnb()).attributes('href')).toBe('/posts/mine')
    expect(mineLink(lnb()).attributes('aria-current')).toBeUndefined()
    expect(guide().text()).toContain('글에는 회사명이 보입니다')

    await mineLink(lnb()).trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.fullPath).toBe('/posts/mine')
    expect(mineLink(lnb()).attributes('aria-current')).toBe('page')
    expect(lnb().find('.side-nav__group--selected').text()).toBe('내 활동')
    expect(categoryLinks(lnb()).filter((a) => a.attributes('aria-current'))).toHaveLength(0)
    // 이용 안내는 내 활동에서만 수정·삭제 위치를 알린다 (게시판 문구는 빠진다)
    expect(guide().text()).toContain('글과 댓글은 글 화면에서 수정·삭제할 수 있습니다')
    expect(guide().text()).not.toContain('글에는 회사명이 보입니다')

    // 비로그인에게는 이 묶음이 없다 (로그아웃은 새로 마운트해서 확인)
    wrapper.unmount()
    useAuthStore().clear()
    await router.replace('/')
    await mountAt('/posts')
    expect(mineLink(lnb())).toBeUndefined()
  })

  it('[2] 960px 미만: 위쪽 탭 셋째가 「내 활동」(로그인만)이고, 그 화면에서는 이 탭만 활성이며 분류 칩 줄이 없다', async () => {
    await mountAt('/posts', 600)

    expect(
      tabs()
        .findAll('.community-tabs__tab')
        .map((a) => a.text()),
    ).toEqual(['게시판', '기관 리뷰', '내 활동'])
    // 요구사항 바뀜(FR-MYPAGE-01.32): 분류 칩은 탭 안이 아니라 게시판 목록 제목 아래에 있다
    const chips = () => wrapper.find('nav[aria-label="게시판 분류"]')
    expect(categoryLinks(chips())).toHaveLength(5)

    await mineLink(tabs()).trigger('click')
    await flushPromises()
    expect(mineLink(tabs()).attributes('aria-current')).toBe('true')
    expect(mineLink(tabs()).classes()).toContain('community-tabs__tab--active')
    const board = tabs()
      .findAll('a')
      .find((a) => a.text() === '게시판')
    expect(board.classes()).not.toContain('community-tabs__tab--active')
    expect(board.attributes('aria-current')).toBeUndefined()
    expect(chips().exists()).toBe(false)

    wrapper.unmount()
    useAuthStore().clear()
    await router.replace('/')
    await mountAt('/posts', 600)
    expect(mineLink(tabs())).toBeUndefined()
  })

  it('[3] 경로 줄은 「홈 > 커뮤니티 > 내 활동」(홈·커뮤니티 링크, 내 활동은 지금 화면 글자)이고 제목 h1은 「내 활동」 하나다', async () => {
    await mountAt('/posts/mine')

    expect(crumbs().text()).toBe('홈>커뮤니티>내 활동')
    expect(
      crumbs()
        .findAll('a')
        .map((a) => [a.text(), a.attributes('href')]),
    ).toEqual([
      ['홈', '/'],
      ['커뮤니티', '/posts'],
    ])
    expect(crumbs().find('[aria-current="page"]').text()).toBe('내 활동')
    expect(wrapper.findAll('h1').map((h) => h.text())).toEqual(['내 활동'])
  })
})
