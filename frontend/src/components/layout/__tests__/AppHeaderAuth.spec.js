import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { logout, refresh } from '@/api/auth'
import { requireAuth, waitForAuthRestore } from '@/router'
import { useAuthStore } from '@/stores/auth'
import App from '@/App.vue'
import { drawerOutline, headerRoutes } from './headerTestUtils'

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
    routes: headerRoutes(page),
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
// 계정 버튼: 사람 아이콘이라 글자가 없고 접근 이름·툴팁이 「내 계정」이다 (D-76, FR-MYPAGE-01.5)
const userButton = () => header().find('button[aria-label="내 계정"]')
const drawer = () => wrapper.find('.v-navigation-drawer')
const drawerItems = () => drawer().findAll('.v-list-item')
const drawerItem = (title) => drawerItems().find((item) => item.text() === title)

// 사용자 메뉴(v-menu)는 body 쪽 오버레이에 그려진다. 열려 있는 오버레이의 항목만 본다.
const activeMenuItems = () => [...document.body.querySelectorAll('.v-overlay--active .v-list-item')]

async function openUserMenu() {
  expect(userButton().exists(), '「내 계정」 버튼이 있어야 한다').toBe(true)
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
    expect(userButton().exists()).toBe(false)
  })

  it('[2] 비로그인 PC: /bids?keyword=a에서 「로그인」을 누르면 redirect 없이 /login으로 간다', async () => {
    await mountApp({ path: '/bids?keyword=a' })
    expect(router.currentRoute.value.fullPath).toBe('/bids?keyword=a')

    expectGuestLinks()
    await loginLink().trigger('click')

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/login'))
  })

  it('[3] 로그인 PC: 오른쪽에 계정 버튼(「내 계정」)이 있고 「회사명 · 내 메뉴」 버튼, 「로그인」·「회원가입」은 없다', async () => {
    await mountApp({ restore: 'member' })

    expect(userButton().exists(), '「내 계정」 버튼이 있어야 한다').toBe(true)
    expect(userButton().attributes('title')).toBe('내 계정')
    expect(header().text()).not.toContain('내 메뉴')
    expect(header().text()).not.toContain('로그인')
    expect(header().text()).not.toContain('회원가입')
  })

  // FR-MYPAGE-01.6 (D-94 1절): 계정 메뉴가 알림 · 내 정보 · 로그아웃으로 바뀌어 항목 목록을 고침
  it('[4] 로그인 PC: 계정 버튼을 누르면 이름·이메일·회사명 글자와 「알림」·「내 정보」·「로그아웃」이 이 순서로 펼쳐지고 옛 항목은 없다', async () => {
    await mountApp({ restore: 'member' })

    await openUserMenu()

    // FR-MYPAGE-01.11: 「알림」을 뺐다 (헤더 종이 맡는다)
    expect(activeMenuItems().map((el) => el.textContent.trim())).toEqual(['내 정보', '로그아웃'])
    const menuText = document.body.querySelector('.v-overlay--active').textContent
    expect(menuText).toContain('홍길동')
    expect(menuText).toContain('a@b.com')
    expect(menuText).toContain('한빛소프트')
    for (const old of ['마이페이지', '회사 프로필', '맞춤 조건', '수집 이력']) {
      expect(menuText).not.toContain(old)
    }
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

  it('[9] 복구가 안 끝난 동안 오른쪽 로그인 상태 영역이 비어 있다가(돋보기는 있다), 복구가 성공하면 계정 버튼이 나온다', async () => {
    const { refreshCall } = await mountApp({ restore: 'pending' })
    expect(auth.isRestoring).toBe(true)

    refreshCall.resolve(loginResult)
    await router.isReady()
    await flushPromises()

    expect(userButton().exists(), '「내 계정」 버튼이 있어야 한다').toBe(true)
    expect(loginLink().exists()).toBe(false)
    expect(signupLink().exists()).toBe(false)
  })

  it('[9] 복구 중에는 로그인·회원가입·계정 버튼이 모두 없고, 복구가 실패하면 로그인·회원가입이 나온다', async () => {
    const { refreshCall } = await mountApp({ restore: 'pending' })
    expect(auth.isRestoring).toBe(true)
    expect(loginLink().exists()).toBe(false)
    expect(signupLink().exists()).toBe(false)
    expect(userButton().exists()).toBe(false)
    expect(header().find('button[aria-label="공고 검색"]').exists()).toBe(true)

    refreshCall.reject(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
    await router.isReady()
    await flushPromises()

    expectGuestLinks()
    expect(loginLink().text()).toBe('로그인')
    expect(signupLink().text()).toBe('회원가입')
    expect(userButton().exists()).toBe(false)
  })

  // FR-MYPAGE-01.6 (D-94 1절): 로그인 전에도 서랍에 네 묶음이 있어 「맞춤 공고 없음」 확인을 「내 계정 없음」으로 고침
  it('[11] 비로그인 360: 서랍에 「로그인」·「회원가입」이 있고(「공고 검색」·「내 계정」은 없다) 헤더 바에는 돋보기와 ☰만 있다', async () => {
    await mountApp({ width: 360 })

    await openDrawer()

    const text = drawer().text()
    expect(drawer().find('a[href="/login"]').text()).toBe('로그인')
    expect(drawer().find('a[href="/signup"]').text()).toBe('회원가입')
    expect(text.indexOf('회원가입')).toBeGreaterThan(text.indexOf('로그인'))
    expect(text).not.toContain('공고 검색')
    expect(text).not.toContain('내 계정')
    // 요구사항 바뀜(FR-MYPAGE-01.32): 열려 있는 동안 ☰는 X · 「메뉴 닫기」다
    expect(wrapper.find('[aria-label="메뉴 닫기"]').exists()).toBe(true)
    expect(header().find('button[aria-label="공고 검색"]').exists()).toBe(true)
    expect(header().text()).not.toContain('로그인')
    expect(header().text()).not.toContain('회원가입')
  })

  // 요구사항 바뀜(FR-MYPAGE-01.32): 이름·회사명·이메일은 서랍 맨 위, 「로그아웃」은 맨 아래다
  it('[12] 로그인 360: 서랍에 이름·이메일·회사명이 보이고 「로그아웃」을 누르면 비워지고 홈으로 가며 서랍이 닫힌다', async () => {
    await mountApp({ path: '/bids?keyword=a', width: 360, restore: 'member' })

    await openDrawer()
    const outline = drawerOutline(drawer())
    // FR-MYPAGE-01.6: 「내 계정」 아래 항목이 알림 · 내 정보 · 로그아웃 세 개로 바뀌어 위치 · 목록을 고침
    // FR-MYPAGE-01.11: 「알림」을 빼 내 정보 · 로그아웃 두 개가 됐다
    expect(outline.at(0)).toEqual({ kind: 'item', text: '내 정보' })
    expect(outline.slice(-2)).toEqual([{ kind: 'divider' }, { kind: 'item', text: '로그아웃' }])
    expect(drawer().text()).toContain('홍길동')
    expect(drawer().text()).toContain('a@b.com')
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

    expect(userButton().exists(), '「내 계정」 버튼이 있어야 한다').toBe(true)
    expect(loginLink().exists()).toBe(false)
    expect(signupLink().exists()).toBe(false)
  })
})

// 01.5가 「마이페이지」 항목을 없애고 입찰 관리 요약(/me)은 글자 메뉴 「입찰 관리」·서랍 「요약」이 연다 (FR-MYPAGE-01.5)
// FR-MYPAGE-01.6 (D-94): 「요약」 → 「입찰 현황」, 로그인 전에도 「입찰 관리」(/me)가 보여 비로그인 확인을 고침
describe('AppHeader 마이페이지 항목이 없어짐 (FR-USER-05.7 → FR-MYPAGE-01.5)', () => {
  it('[4] 로그인 PC: 계정 메뉴에 「마이페이지」가 없고 글자 메뉴 「입찰 관리」를 누르면 /me로 간다', async () => {
    await mountApp({ path: '/bids', restore: 'member' })
    await openUserMenu()

    expect(activeMenuItems().map((el) => el.textContent.trim())).not.toContain('마이페이지')
    expect(document.body.querySelector('.v-overlay--active').textContent).not.toContain(
      '마이페이지',
    )
    document.body.click() // 메뉴 바깥을 눌러 닫는다
    const link = header()
      .findAll('nav a')
      .find((a) => a.text() === '입찰 관리')
    await link.trigger('click')

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/me'))
    expect(logout).not.toHaveBeenCalled()
  })

  it('[5] 로그인 360: 서랍에 「마이페이지」가 없고 「입찰 관리」 아래 「입찰 현황」을 누르면 /me로 가며 서랍이 닫힌다', async () => {
    await mountApp({ path: '/bids', width: 360, restore: 'member' })

    await openDrawer()
    expect(drawer().text()).not.toContain('마이페이지')
    expect(isDrawerOpen()).toBe(true)
    expect(drawer().find('a[href="/me"]').text()).toBe('입찰 현황')
    await drawer().find('a[href="/me"]').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/me'))
    expect(isDrawerOpen()).toBe(false)
    expect(logout).not.toHaveBeenCalled()
  })

  it('[6] 비로그인 PC: 헤더에 「마이페이지」가 없고 /me 링크는 「입찰 관리」 하나다', async () => {
    await mountApp({ restore: 'guest' })

    expect(header().text()).not.toContain('마이페이지')
    expect(
      header()
        .findAll('a[href="/me"]')
        .map((a) => a.text()),
    ).toEqual(['입찰 관리'])
  })

  it('[6] 비로그인 360: 서랍에 「마이페이지」가 없고 /me 링크는 「입찰 현황」 하나다', async () => {
    await mountApp({ width: 360, restore: 'guest' })

    await openDrawer()

    expect(drawer().text()).not.toContain('마이페이지')
    expect(
      drawer()
        .findAll('a[href="/me"]')
        .map((a) => a.text()),
    ).toEqual(['입찰 현황'])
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
