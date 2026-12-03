import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { logout, refresh } from '@/api/auth'
import { requireAuth, waitForAuthRestore } from '@/router'
import App from '@/App.vue'

vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '한빛소프트',
}
const USER_BUTTON_TEXT = '한빛소프트 · 내 메뉴'

function deferred() {
  let resolve
  const promise = new Promise((res) => {
    resolve = res
  })
  return { promise, resolve }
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

// AppHeaderProfile.spec.js와 같은 방식: 테스트마다 새 라우터·pinia, 앱과 같은 전역 가드, 화면은 빈 페이지.
// restore: 'guest' 복구 실패 / 'member' 복구 성공 / 'pending' 복구가 안 끝남. role은 복구 성공 때 회원의 역할.
async function mountApp({ path = '/', width = 1280, restore = 'guest', role = 'OWNER' } = {}) {
  await setWidth(width)

  const pinia = createPinia()
  setActivePinia(pinia)
  if (restore === 'guest') {
    vi.mocked(refresh).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
  } else if (restore === 'member') {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'tok', member: { ...member, role } })
  } else {
    vi.mocked(refresh).mockReturnValue(deferred().promise)
  }

  const history = createMemoryHistory()
  history.replace(path)
  const page = { render: () => null }
  router = createRouter({
    history,
    routes: [
      { path: '/', component: page },
      { path: '/bids', component: page },
      { path: '/login', component: page },
      { path: '/signup', component: page },
      { path: '/recommended', component: page },
      { path: '/me', component: page },
      { path: '/me/account', component: page, meta: { requiresAuth: true } },
      { path: '/company', component: page, meta: { requiresAuth: true } },
      { path: '/company/conditions', component: page, meta: { requiresAuth: true } },
    ],
  })
  router.beforeEach(waitForAuthRestore)
  router.beforeEach(requireAuth)

  wrapper = mount(App, { global: { plugins: [pinia, router] }, attachTo: document.body })
  await flushPromises()
  if (restore !== 'pending') await router.isReady()
}

const header = () => wrapper.find('header')
const userButton = () =>
  header()
    .findAll('button')
    .find((b) => b.text().includes('내 메뉴'))
const drawer = () => wrapper.find('.v-navigation-drawer')
const drawerItems = () => drawer().findAll('.v-list-item')
const drawerTitles = () => drawerItems().map((item) => item.text())
const drawerItem = (title) => drawerItems().find((item) => item.text() === title)
const isDrawerOpen = () => drawer().classes().includes('v-navigation-drawer--active')

// 사용자 메뉴(v-menu)는 body 쪽 오버레이에 그려진다. 열려 있는 오버레이의 항목만 본다.
const activeMenuItems = () => [...document.body.querySelectorAll('.v-overlay--active .v-list-item')]
const activeMenuTitles = () => activeMenuItems().map((el) => el.textContent.trim())

async function openUserMenu() {
  expect(userButton(), `「${USER_BUTTON_TEXT}」 버튼이 있어야 한다`).toBeTruthy()
  await userButton().trigger('click')
  await vi.waitFor(() => expect(activeMenuItems().length).toBeGreaterThan(0))
}

async function openDrawer() {
  await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
  await flushPromises()
}

beforeEach(() => {
  // jsdom에는 visualViewport가 없다. v-menu(사용자 메뉴)가 열릴 때 위치를 계산하며 쓰므로 빈 구현으로 채운다.
  vi.stubGlobal('visualViewport', {
    width: window.innerWidth,
    height: window.innerHeight,
    offsetLeft: 0,
    offsetTop: 0,
    scale: 1,
    addEventListener() {},
    removeEventListener() {},
  })
  vi.mocked(refresh).mockReset()
  vi.mocked(logout).mockReset()
  vi.mocked(logout).mockResolvedValue(null)
})
afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
  await setWidth(originalWidth)
})

describe('FR-MYPAGE-01.1 AppHeader 「내 정보 수정」 메뉴', () => {
  it('[6] 로그인 PC: 「내 정보 수정」을 누르면 /me/account로 가고 로그아웃은 부르지 않는다', async () => {
    await mountApp({ path: '/bids', restore: 'member' })
    await openUserMenu()

    const item = activeMenuItems().find((el) => el.textContent.trim() === '내 정보 수정')
    expect(item, '메뉴에 「내 정보 수정」 항목이 있어야 한다').toBeTruthy()
    item.click()

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/me/account'))
    expect(logout).not.toHaveBeenCalled()
  })

  it('[6] 로그인 PC: 「내 정보 수정」은 「맞춤 조건」 바로 뒤, 「로그아웃」 바로 앞이다', async () => {
    await mountApp({ restore: 'member' })

    await openUserMenu()

    const titles = activeMenuTitles()
    expect(titles.indexOf('내 정보 수정')).toBe(titles.indexOf('맞춤 조건') + 1)
    expect(titles.indexOf('내 정보 수정')).toBe(titles.indexOf('로그아웃') - 1)
  })

  it('[6] 로그인 360: 서랍에 「내 정보 수정」이 「맞춤 조건」과 「로그아웃」 사이에 있고, 누르면 /me/account로 가며 서랍이 닫힌다', async () => {
    await mountApp({ path: '/bids', width: 360, restore: 'member' })

    await openDrawer()
    const titles = drawerTitles()
    expect(titles.indexOf('내 정보 수정')).toBe(titles.indexOf('맞춤 조건') + 1)
    expect(titles.indexOf('내 정보 수정')).toBe(titles.indexOf('로그아웃') - 1)
    expect(isDrawerOpen()).toBe(true)
    await drawerItem('내 정보 수정').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/me/account'))
    expect(isDrawerOpen()).toBe(false)
    expect(logout).not.toHaveBeenCalled()
  })

  it('[6] 비로그인 PC: 헤더에 「내 정보 수정」이 없다', async () => {
    await mountApp({ restore: 'guest' })

    expect(header().text()).not.toContain('내 정보 수정')
    expect(header().find('a[href="/me/account"]').exists()).toBe(false)
  })

  it('[6] 비로그인 360: 서랍에 「내 정보 수정」이 없다', async () => {
    await mountApp({ width: 360, restore: 'guest' })

    await openDrawer()

    expect(drawer().text()).not.toContain('내 정보 수정')
    expect(drawer().find('a[href="/me/account"]').exists()).toBe(false)
  })

  it('[6] 복구 중에는 PC 헤더와 360 서랍 모두 「내 정보 수정」이 없다', async () => {
    await mountApp({ restore: 'pending' })
    expect(header().text()).not.toContain('내 정보 수정')
    wrapper.unmount()

    await mountApp({ width: 360, restore: 'pending' })
    await openDrawer()
    expect(drawer().text()).not.toContain('내 정보 수정')
  })
})
