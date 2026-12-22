import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { refresh } from '@/api/auth'
import { requireAuth, waitForAuthRestore } from '@/router'
import App from '@/App.vue'
import { headerRoutes } from './headerTestUtils'

vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '한빛소프트',
}

const originalWidth = window.innerWidth

// Vuetify display는 창 너비와 resize 이벤트를 따른다.
async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

let wrapper
let router

// AppHeaderMenu.spec.js와 같은 방식: 테스트마다 새 라우터·pinia, 앱과 같은 전역 가드, 화면은 빈 페이지.
// restore: 'guest' 복구 실패 / 'member' 복구 성공 / 'pending' 복구가 안 끝남 (끝내지 않고 둔다)
async function mountApp({ path = '/', width = 1280, restore = 'member' } = {}) {
  await setWidth(width)

  const pinia = createPinia()
  setActivePinia(pinia)
  if (restore === 'guest') {
    vi.mocked(refresh).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
  } else if (restore === 'member') {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'tok', member })
  } else {
    vi.mocked(refresh).mockReturnValue(new Promise(() => {}))
  }

  const history = createMemoryHistory()
  history.replace(path)
  router = createRouter({ history, routes: headerRoutes() })
  router.beforeEach(waitForAuthRestore)
  router.beforeEach(requireAuth)

  wrapper = mount(App, { global: { plugins: [pinia, router] }, attachTo: document.body })
  await flushPromises()
  if (restore !== 'pending') await router.isReady()
}

const header = () => wrapper.find('header')
const nav = () => header().find('nav')
const navLinks = () => nav().findAll('a')
const link = (title) => navLinks().find((a) => a.text() === title)
const drawer = () => wrapper.find('.v-navigation-drawer')
const isDrawerOpen = () => drawer().classes().includes('v-navigation-drawer--active')
// 서랍 안의 항목과 구분선을 위에서 아래로 훑는다. 구분선은 '---'로 나타낸다.
const drawerFlow = () =>
  [...drawer().element.querySelectorAll('.v-list-subheader, .v-list-item, .v-divider')].map((el) =>
    el.classList.contains('v-divider') ? '---' : el.textContent.trim(),
  )
async function openDrawer() {
  await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
  await flushPromises()
}
const drawerItem = (title) =>
  drawer()
    .findAll('.v-list-item')
    .find((item) => item.text() === title)

beforeEach(() => {
  vi.mocked(refresh).mockReset()
})
afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  await setWidth(originalWidth)
})

// FR-MYPAGE-01.6 (D-94 1절): 메뉴 이름 · 로그인 전 메뉴 4개 · 글자 사이 56 · 강조 모양(밑줄 → 아래 굵은 선) · 서랍 「커뮤니티」 묶음(게시판 · 기관 리뷰)이 바뀌어 고침.
// 가운데 배치 구조 · 강조 주소 범위 · 이동 · 서랍 닫힘은 그대로 확인한다.
// FR-MYPAGE-01.9 (디자인 시안 v2, D-95 2절): 글자 사이가 1440 기준 두 단계(67 · 56)가 되어 Vuetify 간격 글자(ga-10 · px-2) 대신
// tokens.css의 --menu-gap을 쓰는 app-header__nav · 안쪽 여백 0(px-0)을 확인하도록 고침. 메뉴 · 순서 · 구조 확인은 그대로다.
describe('FR-BOARD-01.5 AppHeader 가운데 글자 메뉴와 「커뮤니티」 (FR-MYPAGE-01.6)', () => {
  it('[1][2] 로그인 PC: 가운데 글자 메뉴는 「공고 · 입찰 관리 · 우리 회사 · 커뮤니티」이고 「기관 리뷰」는 없다. 로고 ─ 빈 칸 ─ 메뉴 ─ 빈 칸 ─ 오른쪽 묶음 순서이고 글자 사이는 56이다', async () => {
    await mountApp({ path: '/' })

    expect(navLinks().map((a) => [a.text(), a.attributes('href')])).toEqual([
      ['공고', '/bids'],
      ['입찰 관리', '/me'],
      ['우리 회사', '/company'],
      ['커뮤니티', '/posts'],
    ])
    expect(header().text()).not.toContain('기관 리뷰')

    // 구조: 로고 → v-spacer → nav → v-spacer → 오른쪽 묶음 (왼쪽에 붙이는 ms-6은 없다)
    const element = nav().element
    expect(element.previousElementSibling.classList.contains('v-spacer')).toBe(true)
    expect(element.nextElementSibling.classList.contains('v-spacer')).toBe(true)
    expect(element.previousElementSibling.previousElementSibling.textContent.trim()).toBe('입찰떡')
    expect(
      element.nextElementSibling.nextElementSibling.querySelector('[aria-label="공고 검색"]'),
    ).not.toBeNull()
    expect(nav().classes()).not.toContain('ms-6')
    // 글자와 글자 사이는 버튼 안쪽 여백 없이 nav의 gap(--menu-gap: 1440 이상 67, 미만 56)
    expect(nav().classes()).toContain('app-header__nav')
    for (const a of navLinks()) expect(a.classes()).toContain('px-0')
  })

  it('[3] 비로그인 PC: 글자 메뉴 4개가 그대로이고 「로그인」·「회원가입」은 그대로다', async () => {
    await mountApp({ path: '/', restore: 'guest' })

    expect(navLinks().map((a) => [a.text(), a.attributes('href')])).toEqual([
      ['공고', '/bids'],
      ['입찰 관리', '/me'],
      ['우리 회사', '/company'],
      ['커뮤니티', '/posts'],
    ])
    expect(header().find('a[href="/login"]').text()).toBe('로그인')
    expect(header().find('a[href="/signup"]').text()).toBe('회원가입')
  })

  it('[4] 복구 중 PC: 메뉴 4개는 보이고 로그인·회원가입·계정 버튼은 없다, 복구가 끝나면 로그인 상태 영역이 채워진다', async () => {
    await mountApp({ path: '/', restore: 'pending' })

    expect(navLinks().map((a) => a.text())).toEqual(['공고', '입찰 관리', '우리 회사', '커뮤니티'])
    expect(header().find('a[href="/login"]').exists()).toBe(false)
    expect(header().find('a[href="/signup"]').exists()).toBe(false)
    expect(header().find('button[aria-label="내 계정"]').exists()).toBe(false)
    expect(header().find('button[aria-label="공고 검색"]').exists()).toBe(true)
  })

  it.each(['/posts', '/posts/7', '/posts/new'])(
    '[5] 로그인 PC: %s에서는 「커뮤니티」만 굵게 + 아래 굵은 선 + aria-current="true"다',
    async (path) => {
      await mountApp({ path })

      const seen = navLinks().map((a) => ({
        title: a.text(),
        bold: a.classes().includes('font-weight-bold'),
        underline: a.classes().includes('app-header__menu--current'),
        ariaCurrent: a.attributes('aria-current'),
      }))
      expect(seen).toEqual(
        ['공고', '입찰 관리', '우리 회사', '커뮤니티'].map((title) => ({
          title,
          bold: title === '커뮤니티',
          underline: title === '커뮤니티',
          ariaCurrent: title === '커뮤니티' ? 'true' : undefined,
        })),
      )
    },
  )

  it('[5] 로그인 PC: /me에서는 「입찰 관리」만 강조되고 「커뮤니티」는 강조되지 않는다', async () => {
    await mountApp({ path: '/me' })

    expect(link('입찰 관리').attributes('aria-current')).toBe('true')
    expect(link('커뮤니티').attributes('aria-current')).toBeUndefined()
    expect(link('커뮤니티').classes()).not.toContain('font-weight-bold')
    expect(link('커뮤니티').classes()).not.toContain('app-header__menu--current')
  })

  // 서랍 네 묶음 (FR-MYPAGE-01.6). 「커뮤니티」는 이제 소제목이고 그 아래 「게시판」·「기관 리뷰」다
  // 요구사항 바뀜(FR-MYPAGE-01.32): 묶음 사이마다 구분선. 「내 정보」는 맨 위, 「로그인」 · 「회원가입」은 항목이 아닌 버튼이다
  const GROUPS = [
    '공고',
    '전체 공고',
    '맞춤 공고',
    '---',
    '입찰 관리',
    '입찰 현황',
    '찜한 공고',
    '입찰 진행 보드',
    '---',
    '우리 회사',
    '회사 프로필',
    '맞춤 조건',
    '관심 기업',
    '---',
    '커뮤니티',
    '게시판',
    '기관 리뷰',
  ]
  // 요구사항 바뀜(BUG-1735): 로그인하면 「커뮤니티」 끝에 「내 활동」이 붙는다. 비로그인은 위 GROUPS 그대로
  const MEMBER_GROUPS = [...GROUPS, '내 활동']

  it('[7] 로그인 360: 서랍에서 세 묶음 뒤 · 「내 계정」 앞에 「커뮤니티」 묶음이 있고, 「게시판」을 누르면 서랍이 닫히고 /posts로 간다', async () => {
    await mountApp({ path: '/', width: 360 })
    await openDrawer()

    // 요구사항 바뀜(FR-MYPAGE-01.32): 「내 계정」 묶음이 없어지고 「내 정보」가 맨 위로 갔다
    expect(drawerFlow()).toEqual(['내 정보', '---', ...MEMBER_GROUPS, '---', '로그아웃'])
    expect(drawerItem('기관 리뷰').attributes('href')).toBe('/posts?tab=reviews')
    expect(isDrawerOpen()).toBe(true)

    await drawerItem('게시판').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/posts'))
    expect(isDrawerOpen()).toBe(false)
  })

  it('[7] 로그인 360: /posts/7에서도 서랍의 「게시판」이 현재 화면으로 표시된다 (정확히 같은 주소만이 아니다)', async () => {
    await mountApp({ path: '/posts/7', width: 360 })
    await openDrawer()

    expect(drawerItem('게시판').classes()).toContain('v-list-item--active')
    expect(drawerItem('기관 리뷰').classes()).not.toContain('v-list-item--active')
    expect(drawerItem('입찰 현황').classes()).not.toContain('v-list-item--active')
  })

  it('[7] 로그인 360: /posts?tab=reviews에서는 「기관 리뷰」만 현재 화면이다', async () => {
    await mountApp({ path: '/posts?tab=reviews', width: 360 })
    await openDrawer()

    expect(drawerItem('기관 리뷰').classes()).toContain('v-list-item--active')
    expect(drawerItem('게시판').classes()).not.toContain('v-list-item--active')
  })

  // BUG-1735: 서랍 「커뮤니티」 셋째 항목 「내 활동」 (로그인했을 때만)
  it('BUG-1735 로그인 360: 서랍의 「내 활동」을 누르면 서랍이 닫히고 /posts/mine으로 간다', async () => {
    await mountApp({ path: '/', width: 360 })
    await openDrawer()

    expect(drawerItem('내 활동').attributes('href')).toBe('/posts/mine')
    expect(isDrawerOpen()).toBe(true)

    await drawerItem('내 활동').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/posts/mine'))
    expect(isDrawerOpen()).toBe(false)
  })

  it('BUG-1735 로그인 360: /posts/mine에서는 서랍의 「내 활동」만 현재 화면이다', async () => {
    await mountApp({ path: '/posts/mine', width: 360 })
    await openDrawer()

    expect(drawerItem('내 활동').classes()).toContain('v-list-item--active')
    expect(drawerItem('게시판').classes()).not.toContain('v-list-item--active')
    expect(drawerItem('기관 리뷰').classes()).not.toContain('v-list-item--active')
  })

  // 요구사항 바뀜(FR-MYPAGE-01.32): 「로그인」 · 「회원가입」은 묶음 위의 버튼 두 개다
  it('[8] 비로그인 360: 서랍은 「로그인」 · 「회원가입」 · 구분선 · 네 묶음이고, 복구 중에는 네 묶음만 보인다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'guest' })
    await openDrawer()

    expect(drawerFlow()).toEqual(['---', ...GROUPS])
    expect(drawer().find('a[href="/login"]').text()).toBe('로그인')
    expect(drawer().find('a[href="/signup"]').text()).toBe('회원가입')
    expect(drawerItem('게시판').attributes('href')).toBe('/posts')

    wrapper.unmount()
    await mountApp({ path: '/', width: 360, restore: 'pending' })
    await openDrawer()

    expect(drawerFlow()).toEqual(GROUPS)
  })
})
