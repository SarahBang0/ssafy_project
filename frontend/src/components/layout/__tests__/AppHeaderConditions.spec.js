import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { logout, refresh } from '@/api/auth'
import { requireAuth, waitForAuthRestore } from '@/router'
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
    routes: headerRoutes(page),
  })
  router.beforeEach(waitForAuthRestore)
  router.beforeEach(requireAuth)

  wrapper = mount(App, { global: { plugins: [pinia, router] }, attachTo: document.body })
  await flushPromises()
  if (restore !== 'pending') await router.isReady()
}

const header = () => wrapper.find('header')
const userButton = () => header().find('button[aria-label="내 계정"]')
const drawer = () => wrapper.find('.v-navigation-drawer')
const drawerItems = () => drawer().findAll('.v-list-item')
const drawerItem = (title) => drawerItems().find((item) => item.text() === title)
const isDrawerOpen = () => drawer().classes().includes('v-navigation-drawer--active')

// 사용자 메뉴(v-menu)는 body 쪽 오버레이에 그려진다. 열려 있는 오버레이의 항목만 본다.
const activeMenuItems = () => [...document.body.querySelectorAll('.v-overlay--active .v-list-item')]
const activeMenuTitles = () => activeMenuItems().map((el) => el.textContent.trim())

async function openUserMenu() {
  expect(userButton().exists(), '「내 계정」 버튼이 있어야 한다').toBe(true)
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

// FR-MYPAGE-01.6 (D-94): 「회사 설정」 → 「우리 회사」(관심 기업 더함), 계정 메뉴는 알림 · 내 정보 · 로그아웃, 로그인 전 · 복구 중에도 서랍에 네 묶음이 보인다.
// 이름 · 로그인 전 메뉴가 바뀌어 고침. PC 헤더 바에 「맞춤 조건」 링크가 없는 것(패널 없음)은 그대로 확인한다.
describe('FR-USER-04.8 AppHeader 「맞춤 조건」 메뉴 (FR-MYPAGE-01.6: 우리 회사 묶음)', () => {
  it('[4] 로그인 PC: 계정 메뉴에 「맞춤 조건」이 없다 (우리 회사 묶음에 있다)', async () => {
    await mountApp({ restore: 'member' })

    await openUserMenu()

    expect(activeMenuTitles()).not.toContain('맞춤 조건')
    expect(activeMenuTitles()).toEqual(['내 정보', '로그아웃']) // FR-MYPAGE-01.11: 「알림」 뺌
  })

  it('[5] 구성원(MEMBER)으로 로그인해도 360 서랍 「우리 회사」 아래 「맞춤 조건」이 있다', async () => {
    await mountApp({ width: 360, restore: 'member', role: 'MEMBER' })

    await openDrawer()

    expect(itemsUnder(drawerOutline(drawer()), '우리 회사')).toContain('맞춤 조건')
  })

  it('[6] 로그인 PC: 헤더 바에는 「맞춤 조건」 링크가 없다 (메뉴 패널 없음, 글자 메뉴 「우리 회사」는 /company로 간다)', async () => {
    await mountApp({ path: '/bids', restore: 'member' })

    expect(header().find('a[href="/company/conditions"]').exists()).toBe(false)
    expect(header().text()).not.toContain('맞춤 조건')
  })

  it('[7] 로그인 360: 서랍 「우리 회사」 아래 「회사 프로필」 다음이 「맞춤 조건」이고, 누르면 /company/conditions로 가며 서랍이 닫힌다', async () => {
    await mountApp({ path: '/bids', width: 360, restore: 'member' })

    await openDrawer()
    expect(itemsUnder(drawerOutline(drawer()), '우리 회사')).toEqual([
      '회사 프로필',
      '맞춤 조건',
      '관심 기업',
    ])
    expect(isDrawerOpen()).toBe(true)
    await drawerItem('맞춤 조건').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/company/conditions'))
    expect(isDrawerOpen()).toBe(false)
    expect(logout).not.toHaveBeenCalled()
  })

  it('[8] 비로그인 PC: 헤더 바에 「맞춤 조건」이 없다', async () => {
    await mountApp({ restore: 'guest' })

    expect(header().text()).not.toContain('맞춤 조건')
    expect(header().find('a[href="/company/conditions"]').exists()).toBe(false)
  })

  it('[8] 비로그인 360: 서랍 「우리 회사」 아래 「맞춤 조건」을 누르면 로그인 화면으로 가고 돌아올 주소가 /company/conditions다', async () => {
    await mountApp({ width: 360, restore: 'guest' })

    await openDrawer()
    await drawerItem('맞춤 조건').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/login'))
    expect(router.currentRoute.value.query.redirect).toBe('/company/conditions')
  })

  it('[8] 복구 중 PC: 헤더 바에 「맞춤 조건」이 없다', async () => {
    await mountApp({ restore: 'pending' })

    expect(header().text()).not.toContain('맞춤 조건')
    expect(header().find('a[href="/company/conditions"]').exists()).toBe(false)
  })

  it('[8] 복구 중 360: 서랍에 「맞춤 조건」은 보이지만 「내 계정」·「로그인」은 없다', async () => {
    await mountApp({ width: 360, restore: 'pending' })

    await openDrawer()

    expect(itemsUnder(drawerOutline(drawer()), '우리 회사')).toContain('맞춤 조건')
    expect(drawer().text()).not.toContain('내 계정')
    expect(drawer().find('a[href="/login"]').exists()).toBe(false)
  })
})
