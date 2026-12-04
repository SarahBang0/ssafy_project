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

describe('FR-BOARD-01.5 AppHeader 가운데 글자 메뉴와 「커뮤니티」', () => {
  it('[1][2] 로그인 PC: 가운데 글자 메뉴는 「맞춤 공고 · 입찰 관리 · 회사 설정 · 커뮤니티」이고 「기관 리뷰」는 없다. 로고 ─ 빈 칸 ─ 메뉴 ─ 빈 칸 ─ 오른쪽 묶음 순서이고 글자 사이는 28이다', async () => {
    await mountApp({ path: '/' })

    expect(navLinks().map((a) => [a.text(), a.attributes('href')])).toEqual([
      ['맞춤 공고', '/recommended'],
      ['입찰 관리', '/me'],
      ['회사 설정', '/company'],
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
    // 글자와 글자 사이 28 = 버튼 안쪽 여백 8 + 버튼 사이 12 + 8
    expect(nav().classes()).toContain('ga-3')
    for (const a of navLinks()) expect(a.classes()).toContain('px-2')
  })

  it('[3] 비로그인 PC: 글자 메뉴는 「커뮤니티」 하나이고 「로그인」·「회원가입」은 그대로다', async () => {
    await mountApp({ path: '/', restore: 'guest' })

    expect(navLinks().map((a) => [a.text(), a.attributes('href')])).toEqual([
      ['커뮤니티', '/posts'],
    ])
    expect(header().find('a[href="/login"]').text()).toBe('로그인')
    expect(header().find('a[href="/signup"]').text()).toBe('회원가입')
  })

  it('[4] 복구 중 PC: 「커뮤니티」만 보이고(세 메뉴·로그인·회원가입·계정 버튼은 없다), 복구가 끝나면 로그인 상태 영역이 채워진다', async () => {
    await mountApp({ path: '/', restore: 'pending' })

    expect(navLinks().map((a) => a.text())).toEqual(['커뮤니티'])
    expect(header().find('a[href="/login"]').exists()).toBe(false)
    expect(header().find('a[href="/signup"]').exists()).toBe(false)
    expect(header().find('button[aria-label="내 계정"]').exists()).toBe(false)
    expect(header().find('button[aria-label="공고 검색"]').exists()).toBe(true)
  })

  it.each(['/posts', '/posts/7', '/posts/new'])(
    '[5] 로그인 PC: %s에서는 「커뮤니티」만 굵게 + 밑줄 + aria-current="true"다',
    async (path) => {
      await mountApp({ path })

      const seen = navLinks().map((a) => ({
        title: a.text(),
        bold: a.classes().includes('font-weight-bold'),
        underline: a.classes().includes('text-decoration-underline'),
        ariaCurrent: a.attributes('aria-current'),
      }))
      expect(seen).toEqual(
        ['맞춤 공고', '입찰 관리', '회사 설정', '커뮤니티'].map((title) => ({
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
    expect(link('커뮤니티').classes()).not.toContain('text-decoration-underline')
  })

  it('[7] 로그인 360: 서랍에서 세 묶음 뒤 · 「내 계정」 앞에 소제목 없는 「커뮤니티」 하나가 있고, 누르면 서랍이 닫히고 /posts로 간다', async () => {
    await mountApp({ path: '/', width: 360 })
    await openDrawer()

    expect(drawerFlow()).toEqual([
      '맞춤 공고',
      '입찰 공고',
      '사전규격',
      '입찰 관리',
      '요약',
      '찜한 공고',
      '입찰 과정 보드',
      '회사 설정',
      '회사 프로필',
      '맞춤 조건',
      '---',
      '커뮤니티',
      '---',
      '내 계정',
      '내 정보 수정',
      '로그아웃',
    ])
    expect(isDrawerOpen()).toBe(true)

    await drawerItem('커뮤니티').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/posts'))
    expect(isDrawerOpen()).toBe(false)
  })

  it('[7] 로그인 360: /posts/7에서도 서랍의 「커뮤니티」가 현재 화면으로 표시된다 (정확히 같은 주소만이 아니다)', async () => {
    await mountApp({ path: '/posts/7', width: 360 })
    await openDrawer()

    expect(drawerItem('커뮤니티').classes()).toContain('v-list-item--active')
    expect(drawerItem('요약').classes()).not.toContain('v-list-item--active')
  })

  it('[8] 비로그인 360: 서랍은 「커뮤니티」 · 구분선 · 「로그인」 · 「회원가입」이고, 복구 중에는 「커뮤니티」만 보인다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'guest' })
    await openDrawer()

    expect(drawerFlow()).toEqual(['커뮤니티', '---', '로그인', '회원가입'])
    expect(drawerItem('커뮤니티').attributes('href')).toBe('/posts')

    wrapper.unmount()
    await mountApp({ path: '/', width: 360, restore: 'pending' })
    await openDrawer()

    expect(drawerFlow()).toEqual(['커뮤니티'])
  })
})
