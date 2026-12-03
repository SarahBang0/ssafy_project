import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { logout, refresh } from '@/api/auth'
import { requireAuth, waitForAuthRestore } from '@/router'
import { useAuthStore } from '@/stores/auth'
import App from '@/App.vue'

// 복구(refresh)와 로그아웃(logout)을 목으로 바꿔 응답 시점을 테스트가 정한다 (FR-USER-02.10).
vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '한빛소프트',
}
const loginResult = { accessToken: 'tok', member }
const USER_BUTTON_TEXT = '한빛소프트 · 내 메뉴'

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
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

// 앱의 실제 라우터(@/router)는 모듈 하나라 복구가 첫 이동에서 한 번만 돌고 테스트 사이에 상태가 남는다.
// 그래서 테스트마다 메모리 기록(createMemoryHistory)으로 새 라우터를 만들고, 앱과 같은 전역 가드
// (waitForAuthRestore·requireAuth)만 그대로 가져와 단다. 화면은 속이 빈 페이지로 바꾼다.
// restore: 'guest' 복구 실패 / 'member' 복구 성공 / 'pending' 복구가 안 끝남 (refreshCall로 직접 끝냄)
async function mountApp({ path = '/', width = 1280, restore = 'guest' } = {}) {
  await setWidth(width)

  const pinia = createPinia()
  setActivePinia(pinia)
  const refreshCall = deferred()
  if (restore === 'guest') {
    vi.mocked(refresh).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
  } else if (restore === 'member') {
    vi.mocked(refresh).mockResolvedValue(loginResult)
  } else {
    vi.mocked(refresh).mockReturnValue(refreshCall.promise)
  }

  const history = createMemoryHistory()
  history.replace(path) // 첫 이동(앱 시작)이 이 주소로 가게 한다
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
    ],
  })
  router.beforeEach(waitForAuthRestore)
  router.beforeEach(requireAuth)

  wrapper = mount(App, { global: { plugins: [pinia, router] }, attachTo: document.body })
  auth = useAuthStore(pinia)
  await flushPromises()
  if (restore !== 'pending') await router.isReady()
  return { refreshCall }
}

const header = () => wrapper.find('header')
const loginLink = () => header().find('a[href="/login"]')
const signupLink = () => header().find('a[href="/signup"]')
const expectGuestLinks = () => {
  expect(loginLink().exists(), '헤더에 「로그인」 링크가 있어야 한다').toBe(true)
  expect(signupLink().exists(), '헤더에 「회원가입」 링크가 있어야 한다').toBe(true)
}
const userButton = () =>
  header()
    .findAll('button')
    .find((b) => b.text().includes('내 메뉴'))
const drawer = () => wrapper.find('.v-navigation-drawer')
const drawerItems = () => drawer().findAll('.v-list-item')
const drawerItem = (title) => drawerItems().find((item) => item.text() === title)
const squash = (text) => text.replace(/\s+/g, ' ').trim()

// 사용자 메뉴(v-menu)는 body 쪽 오버레이에 그려진다. 열려 있는 오버레이의 항목만 본다.
const activeMenuItems = () => [...document.body.querySelectorAll('.v-overlay--active .v-list-item')]

async function openUserMenu() {
  expect(userButton(), '「내 메뉴」 버튼이 있어야 한다').toBeTruthy()
  await userButton().trigger('click')
  await vi.waitFor(() => expect(activeMenuItems().length).toBeGreaterThan(0))
}

// 메뉴가 닫혀 있으면 열고, 「로그아웃」 항목을 누른다
async function pressMenuLogout() {
  if (activeMenuItems().length === 0) await openUserMenu()
  const item = activeMenuItems().find((el) => el.textContent.trim() === '로그아웃')
  expect(item, '메뉴에 「로그아웃」 항목이 있어야 한다').toBeTruthy()
  item.click()
  await flushPromises()
}

async function openDrawer() {
  await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
  await flushPromises()
}

const isDrawerOpen = () => drawer().classes().includes('v-navigation-drawer--active')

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

describe('AppHeader 로그인 상태·로그아웃 (FR-USER-02.10)', () => {
  it('[1] 비로그인 PC: 오른쪽에 「로그인」(/login, 쿼리 없음)·「회원가입」(/signup)이 있고 사용자 메뉴는 없다', async () => {
    await mountApp({ path: '/' })

    expectGuestLinks()
    expect(loginLink().text()).toBe('로그인')
    expect(loginLink().attributes('href')).toBe('/login')
    expect(signupLink().text()).toBe('회원가입')
    expect(signupLink().attributes('href')).toBe('/signup')
    expect(userButton()).toBeUndefined()
  })

  it('[2] 비로그인 PC: /bids?keyword=a에서 「로그인」을 누르면 redirect 없이 /login으로 간다', async () => {
    await mountApp({ path: '/bids?keyword=a' })
    expect(router.currentRoute.value.fullPath).toBe('/bids?keyword=a')

    expectGuestLinks()
    await loginLink().trigger('click')

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/login'))
  })

  it('[3] 로그인 PC: 오른쪽에 「회사명 · 내 메뉴」 버튼이 있고 「로그인」·「회원가입」은 없다', async () => {
    await mountApp({ restore: 'member' })

    expect(userButton(), '「내 메뉴」 버튼이 있어야 한다').toBeTruthy()
    expect(squash(userButton().text())).toBe(USER_BUTTON_TEXT)
    expect(header().text()).not.toContain('로그인')
    expect(header().text()).not.toContain('회원가입')
  })

  it('[4] 로그인 PC: 「내 메뉴」 버튼을 누르면 「마이페이지」·「회사 프로필」·「맞춤 조건」·「내 정보 수정」·「로그아웃」이 이 순서로 펼쳐진다', async () => {
    await mountApp({ restore: 'member' })

    await openUserMenu()

    expect(activeMenuItems().map((el) => el.textContent.trim())).toEqual([
      '마이페이지',
      '회사 프로필',
      '맞춤 조건',
      '내 정보 수정',
      '로그아웃',
    ])
  })

  it('[5] 로그아웃 성공: API 한 번, 스토어가 비워지고 홈(/)으로 가며 헤더에 「로그인」이 보인다', async () => {
    await mountApp({ path: '/bids?keyword=a', restore: 'member' })
    expect(auth.isLoggedIn).toBe(true)

    await pressMenuLogout()

    await vi.waitFor(() => expect(auth.isLoggedIn).toBe(false))
    expect(logout).toHaveBeenCalledTimes(1)
    expect(auth.member).toBeNull()
    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/'))
    expectGuestLinks()
    expect(loginLink().text()).toBe('로그인')
  })

  it.each([
    ['500 ApiError', new ApiError({ code: 'INTERNAL_ERROR', status: 500 })],
    ['네트워크 오류', new ApiError({ code: 'NETWORK_ERROR' })],
  ])(
    '[6] 로그아웃 API가 %s로 실패해도 스토어를 비우고 홈(/)으로 가며 「로그인」이 보인다',
    async (_label, error) => {
      vi.mocked(logout).mockRejectedValue(error)
      await mountApp({ path: '/bids?keyword=a', restore: 'member' })

      await pressMenuLogout()

      await vi.waitFor(() => expect(auth.isLoggedIn).toBe(false))
      expect(logout).toHaveBeenCalledTimes(1)
      expect(auth.member).toBeNull()
      await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/'))
      expect(loginLink().text()).toBe('로그인')
    },
  )

  it('[6] 이미 홈(/)에 있을 때 로그아웃이 실패해도 비워지고 홈에 머문다', async () => {
    vi.mocked(logout).mockRejectedValue(new ApiError({ code: 'INTERNAL_ERROR', status: 500 }))
    await mountApp({ path: '/', restore: 'member' })

    await pressMenuLogout()

    await vi.waitFor(() => expect(auth.isLoggedIn).toBe(false))
    expect(logout).toHaveBeenCalledTimes(1)
    expect(router.currentRoute.value.fullPath).toBe('/')
    expectGuestLinks()
    expect(loginLink().text()).toBe('로그인')
  })

  it('[8] 로그아웃 응답을 기다리는 중에 「로그아웃」을 다시 눌러도 API는 한 번만 부른다', async () => {
    const response = deferred()
    vi.mocked(logout).mockReturnValue(response.promise)
    await mountApp({ path: '/bids?keyword=a', restore: 'member' })

    await pressMenuLogout()
    await pressMenuLogout()

    expect(logout).toHaveBeenCalledTimes(1)
    response.resolve(null)
    await vi.waitFor(() => expect(auth.isLoggedIn).toBe(false))
    expect(logout).toHaveBeenCalledTimes(1)
  })

  it('[9] 복구가 안 끝난 동안 오른쪽이 비어 있다가, 복구가 성공하면 사용자 메뉴가 나온다', async () => {
    const { refreshCall } = await mountApp({ restore: 'pending' })
    expect(auth.isRestoring).toBe(true)

    refreshCall.resolve(loginResult)
    await router.isReady()
    await flushPromises()

    expect(userButton(), '「내 메뉴」 버튼이 있어야 한다').toBeTruthy()
    expect(squash(userButton().text())).toBe(USER_BUTTON_TEXT)
    expect(loginLink().exists()).toBe(false)
    expect(signupLink().exists()).toBe(false)
  })

  it('[9] 복구 중에는 로그인·회원가입·사용자 메뉴가 모두 없고, 복구가 실패하면 로그인·회원가입이 나온다', async () => {
    const { refreshCall } = await mountApp({ restore: 'pending' })
    expect(auth.isRestoring).toBe(true)
    expect(loginLink().exists()).toBe(false)
    expect(signupLink().exists()).toBe(false)
    expect(userButton()).toBeUndefined()

    refreshCall.reject(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
    await router.isReady()
    await flushPromises()

    expectGuestLinks()
    expect(loginLink().text()).toBe('로그인')
    expect(signupLink().text()).toBe('회원가입')
    expect(userButton()).toBeUndefined()
  })

  it('[11] 비로그인 360: 서랍의 메뉴 아래에 「로그인」·「회원가입」이 있고 헤더 바에는 ☰만 있다', async () => {
    await mountApp({ width: 360 })

    await openDrawer()

    const text = drawer().text()
    expect(drawer().find('a[href="/login"]').text()).toBe('로그인')
    expect(drawer().find('a[href="/signup"]').text()).toBe('회원가입')
    expect(text.indexOf('로그인')).toBeGreaterThan(text.indexOf('공고 검색'))
    expect(text.indexOf('회원가입')).toBeGreaterThan(text.indexOf('로그인'))
    expect(wrapper.find('[aria-label="메뉴 열기"]').exists()).toBe(true)
    expect(header().text()).not.toContain('로그인')
    expect(header().text()).not.toContain('회원가입')
  })

  it('[12] 로그인 360: 서랍에 회사명이 보이고 「로그아웃」을 누르면 비워지고 홈으로 가며 서랍이 닫힌다', async () => {
    await mountApp({ path: '/bids?keyword=a', width: 360, restore: 'member' })

    await openDrawer()
    expect(drawer().text()).toContain('한빛소프트')
    expect(drawerItem('로그아웃'), '서랍에 「로그아웃」 항목이 있어야 한다').toBeTruthy()
    await drawerItem('로그아웃').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(auth.isLoggedIn).toBe(false))
    expect(logout).toHaveBeenCalledTimes(1)
    expect(auth.member).toBeNull()
    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/'))
    expect(isDrawerOpen()).toBe(false)
  })

  it('[13] 로그인 직후: 새로고침 없이 setLogin만으로 헤더가 로그인 상태로 바뀐다', async () => {
    await mountApp({ path: '/', restore: 'guest' })
    expectGuestLinks()

    auth.setLogin(loginResult)
    await flushPromises()

    expect(userButton(), '「내 메뉴」 버튼이 있어야 한다').toBeTruthy()
    expect(squash(userButton().text())).toBe(USER_BUTTON_TEXT)
    expect(loginLink().exists()).toBe(false)
    expect(signupLink().exists()).toBe(false)
  })
})

describe('AppHeader 마이페이지 메뉴 (FR-USER-05.7)', () => {
  it('[4] 로그인 PC: 사용자 메뉴의 「마이페이지」를 누르면 /me로 간다', async () => {
    await mountApp({ path: '/bids', restore: 'member' })
    await openUserMenu()

    const item = activeMenuItems().find((el) => el.textContent.trim() === '마이페이지')
    expect(item, '메뉴에 「마이페이지」 항목이 있어야 한다').toBeTruthy()
    item.click()

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/me'))
    expect(logout).not.toHaveBeenCalled()
  })

  it('[5] 로그인 360: 서랍에 「마이페이지」가 「로그아웃」 위에 있고, 누르면 /me로 가며 서랍이 닫힌다', async () => {
    await mountApp({ path: '/bids', width: 360, restore: 'member' })

    await openDrawer()
    const titles = drawerItems().map((item) => item.text())
    expect(titles).toContain('마이페이지')
    expect(titles.indexOf('마이페이지')).toBeLessThan(titles.indexOf('로그아웃'))
    expect(isDrawerOpen()).toBe(true)
    await drawerItem('마이페이지').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/me'))
    expect(isDrawerOpen()).toBe(false)
    expect(logout).not.toHaveBeenCalled()
  })

  it('[6] 비로그인 PC: 헤더에 「마이페이지」가 없다', async () => {
    await mountApp({ restore: 'guest' })

    expect(header().text()).not.toContain('마이페이지')
    expect(header().find('a[href="/me"]').exists()).toBe(false)
  })

  it('[6] 비로그인 360: 서랍에 「마이페이지」가 없다', async () => {
    await mountApp({ width: 360, restore: 'guest' })

    await openDrawer()

    expect(drawer().text()).not.toContain('마이페이지')
    expect(drawer().find('a[href="/me"]').exists()).toBe(false)
  })

  it('[6] 복구 중에는 PC 헤더와 360 서랍 모두 「마이페이지」가 없다', async () => {
    await mountApp({ restore: 'pending' })
    expect(auth.isRestoring).toBe(true)
    expect(header().text()).not.toContain('마이페이지')
    wrapper.unmount()

    await mountApp({ width: 360, restore: 'pending' })
    expect(auth.isRestoring).toBe(true)
    await openDrawer()

    expect(drawer().text()).not.toContain('마이페이지')
  })
})
