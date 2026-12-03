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

// AppHeaderAuth.spec.js와 같은 방식: 테스트마다 새 라우터·pinia, 앱과 같은 전역 가드, 화면은 빈 페이지.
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

describe('FR-USER-04.8 AppHeader 「맞춤 조건」 메뉴', () => {
  it('[4] 로그인 PC: 사용자 메뉴가 「마이페이지」·「회사 프로필」·「맞춤 조건」·「내 정보 수정」·「로그아웃」 순서로 펼쳐진다', async () => {
    await mountApp({ restore: 'member' })

    await openUserMenu()

    expect(activeMenuTitles()).toEqual([
      '마이페이지',
      '회사 프로필',
      '맞춤 조건',
      '내 정보 수정',
      '로그아웃',
    ])
  })

  it('[5] 구성원(MEMBER)으로 로그인해도 PC 사용자 메뉴에 「맞춤 조건」이 있다', async () => {
    await mountApp({ restore: 'member', role: 'MEMBER' })

    await openUserMenu()

    expect(activeMenuTitles()).toContain('맞춤 조건')
  })

  it('[6] 로그인 PC: 「맞춤 조건」을 누르면 /company/conditions로 가고 로그아웃은 부르지 않는다', async () => {
    await mountApp({ path: '/bids', restore: 'member' })
    await openUserMenu()

    const item = activeMenuItems().find((el) => el.textContent.trim() === '맞춤 조건')
    expect(item, '메뉴에 「맞춤 조건」 항목이 있어야 한다').toBeTruthy()
    item.click()

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/company/conditions'))
    expect(logout).not.toHaveBeenCalled()
  })

  it('[7] 로그인 360: 서랍에 「마이페이지」 < 「맞춤 조건」 < 「로그아웃」 순서로 있고, 누르면 /company/conditions로 가며 서랍이 닫힌다', async () => {
    await mountApp({ path: '/bids', width: 360, restore: 'member' })

    await openDrawer()
    const titles = drawerTitles()
    expect(titles).toContain('맞춤 조건')
    expect(titles.indexOf('맞춤 조건')).toBeGreaterThan(titles.indexOf('마이페이지'))
    expect(titles.indexOf('맞춤 조건')).toBeLessThan(titles.indexOf('로그아웃'))
    expect(isDrawerOpen()).toBe(true)
    await drawerItem('맞춤 조건').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/company/conditions'))
    expect(isDrawerOpen()).toBe(false)
    expect(logout).not.toHaveBeenCalled()
  })

  it('[8] 비로그인 PC: 헤더에 「맞춤 조건」이 없다', async () => {
    await mountApp({ restore: 'guest' })

    expect(header().text()).not.toContain('맞춤 조건')
    expect(header().find('a[href="/company/conditions"]').exists()).toBe(false)
  })

  it('[8] 비로그인 360: 서랍에 「맞춤 조건」이 없다', async () => {
    await mountApp({ width: 360, restore: 'guest' })

    await openDrawer()

    expect(drawer().text()).not.toContain('맞춤 조건')
    expect(drawer().find('a[href="/company/conditions"]').exists()).toBe(false)
  })

  it('[8] 복구 중 PC: 헤더에 「맞춤 조건」이 없다', async () => {
    await mountApp({ restore: 'pending' })

    expect(header().text()).not.toContain('맞춤 조건')
    expect(header().find('a[href="/company/conditions"]').exists()).toBe(false)
  })

  it('[8] 복구 중 360: 서랍에 「맞춤 조건」이 없다', async () => {
    await mountApp({ width: 360, restore: 'pending' })

    await openDrawer()

    expect(drawer().text()).not.toContain('맞춤 조건')
    expect(drawer().find('a[href="/company/conditions"]').exists()).toBe(false)
  })
})
