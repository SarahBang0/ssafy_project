import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { refresh } from '@/api/auth'
import { requireAuth, waitForAuthRestore } from '@/router'
import { useAuthStore } from '@/stores/auth'
import App from '@/App.vue'
import { drawerOutline, headerRoutes, itemsUnder } from './headerTestUtils'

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
let auth

// AppHeaderWatch.spec.js와 같은 방식: 테스트마다 새 라우터·pinia, 앱과 같은 전역 가드, 화면은 빈 페이지.
async function mountApp({ path = '/', width = 1280, restore = 'guest' } = {}) {
  await setWidth(width)

  const pinia = createPinia()
  setActivePinia(pinia)
  if (restore === 'guest') {
    vi.mocked(refresh).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
  } else {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'tok', member })
  }

  const history = createMemoryHistory()
  history.replace(path)
  const page = { render: () => null }
  router = createRouter({
    history,
    routes: headerRoutes(page),
  })
  router.beforeEach(waitForAuthRestore)
  router.beforeEach(requireAuth)

  wrapper = mount(App, { global: { plugins: [pinia, router] }, attachTo: document.body })
  auth = useAuthStore(pinia)
  await flushPromises()
  await router.isReady()
}

const header = () => wrapper.find('header')
const drawer = () => wrapper.find('.v-navigation-drawer')
// 서랍이 열려 있으면 Vuetify가 --active 클래스를 붙인다
const isDrawerOpen = () => drawer().classes().includes('v-navigation-drawer--active')
const drawerItems = () => drawer().findAll('.v-list-item')
const drawerItem = (title) => drawerItems().find((item) => item.text() === title)

async function openDrawer() {
  await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
  await flushPromises()
}

beforeEach(() => {
  vi.mocked(refresh).mockReset()
})
afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  await setWidth(originalWidth)
})

// PC 글자 메뉴(로고 옆 왼쪽)의 링크
const pcMenuLink = (title) =>
  header()
    .findAll('nav a')
    .find((a) => a.text() === title)

// 01.5가 「입찰 과정 보드」 글자 메뉴를 없애고 「입찰 관리」 묶음으로 옮겼고, FR-MYPAGE-01.6 (D-94)이 이름을 「입찰 진행 보드」로 바꾸고 로그인 전에도 메뉴 4개를 보이게 했다.
// 이름 · 로그인 전 메뉴가 바뀌어 고침. 로그아웃하면 「내 계정」이 빠지고 메뉴 4개는 남는지로 확인한다.
describe('FR-PLAN-01.7 AppHeader 「입찰 진행 보드」 → 「입찰 관리」 메뉴 (FR-MYPAGE-01.6)', () => {
  it('[4] 로그인 PC: 글자 메뉴가 「공고 · 입찰 관리 · 우리 회사 · 커뮤니티」 순서이고 「입찰 진행 보드」 글자 메뉴는 없다', async () => {
    await mountApp({ path: '/', restore: 'member' })

    expect(
      header()
        .findAll('nav a')
        .map((a) => a.text()),
    ).toEqual(['공고', '입찰 관리', '우리 회사', '커뮤니티'])
    expect(header().text()).not.toContain('입찰 진행 보드')
    expect(header().find('a[href="/plans"]').exists()).toBe(false)
  })

  it('[5] 로그인 360: 서랍 소제목 「입찰 관리」 아래 「입찰 현황 · 찜한 공고 · 입찰 진행 보드」 순서이고 「입찰 진행 보드」를 누르면 /plans로 가고 서랍이 닫힌다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'member' })

    await openDrawer()

    expect(isDrawerOpen()).toBe(true)
    expect(itemsUnder(drawerOutline(drawer()), '입찰 관리')).toEqual([
      '입찰 현황',
      '찜한 공고',
      '입찰 진행 보드',
    ])
    await drawerItem('입찰 진행 보드').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/plans'))
    expect(isDrawerOpen()).toBe(false)
  })

  it('[6] 비로그인 PC: 「입찰 진행 보드」 글자는 없고 「입찰 관리」(/me)는 있다', async () => {
    await mountApp({ path: '/', restore: 'guest' })

    expect(header().text()).not.toContain('입찰 진행 보드')
    expect(header().find('a[href="/plans"]').exists()).toBe(false)
    expect(pcMenuLink('입찰 관리').attributes('href')).toBe('/me')
  })

  it('[6] 비로그인 360: 서랍 「입찰 관리」 아래 「입찰 진행 보드」(/plans)가 있다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'guest' })

    await openDrawer()

    expect(itemsUnder(drawerOutline(drawer()), '입찰 관리')).toContain('입찰 진행 보드')
    expect(drawer().find('a[href="/plans"]').exists()).toBe(true)
  })

  it('[7] 로그인 PC: /plans에 있으면 「입찰 관리」가 현재 묶음(aria-current=true)으로 강조된다', async () => {
    await mountApp({ path: '/plans', restore: 'member' })

    const menu = pcMenuLink('입찰 관리')
    expect(menu.exists(), '헤더에 「입찰 관리」 메뉴가 있어야 한다').toBe(true)
    expect(menu.attributes('aria-current')).toBe('true')
  })

  it('[7] 로그인 360: /plans에 있으면 서랍의 「입찰 진행 보드」가 현재 화면(aria-current=page)이다', async () => {
    await mountApp({ path: '/plans', width: 360, restore: 'member' })

    await openDrawer()

    expect(drawer().find('a[href="/plans"]').attributes('aria-current')).toBe('page')
    expect(drawer().find('a[href="/me"]').attributes('aria-current')).toBeUndefined()
  })

  it('[8] 로그인 PC: 로그아웃(clear)하면 계정 버튼이 빠지고 메뉴 4개와 돋보기는 남는다', async () => {
    await mountApp({ path: '/', restore: 'member' })
    expect(header().find('button[aria-label="내 계정"]').exists()).toBe(true)

    auth.clear()
    await flushPromises()

    expect(
      header()
        .findAll('nav a')
        .map((a) => a.text()),
    ).toEqual(['공고', '입찰 관리', '우리 회사', '커뮤니티'])
    expect(header().find('button[aria-label="내 계정"]').exists()).toBe(false)
    expect(header().find('button[aria-label="공고 검색"]').exists()).toBe(true)
  })

  // 요구사항 바뀜(FR-MYPAGE-01.32): 서랍의 「내 계정」 소제목이 없어져 로그인 칸(「내 정보」 · 「로그아웃」)이 빠지는지로 본다
  it('[8] 로그인 360: 로그아웃(clear)하면 서랍에서 「내 정보」 · 「로그아웃」이 빠지고 「입찰 진행 보드」는 남는다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'member' })
    await openDrawer()
    expect(drawer().text(), '로그인 중에는 「로그아웃」이 있어야 한다').toContain('로그아웃')

    auth.clear()
    await flushPromises()

    expect(drawer().text()).not.toContain('내 정보')
    expect(drawer().text()).not.toContain('로그아웃')
    expect(drawer().text()).toContain('입찰 진행 보드')
  })
})
