import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { logout, refresh } from '@/api/auth'
import { requireAuth, waitForAuthRestore } from '@/router'
import App from '@/App.vue'
import { useNotificationStore } from '@/stores/notifications'
import { drawerOutline, headerRoutes } from './headerTestUtils'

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

// FR-MYPAGE-01.6 (D-94 1절): 계정 메뉴 이름이 「내 정보」 → 「내 정보」, 그 앞에 「알림」이 생겨 이름 · 순서 확인을 고침 (이동 · 로그아웃 안 부름 · 비로그인 · 복구 중 없음은 그대로)
describe('FR-MYPAGE-01.1 AppHeader 「내 정보」 메뉴 (FR-MYPAGE-01.6)', () => {
  it('[6] 로그인 PC: 「내 정보」을 누르면 /me/account로 가고 로그아웃은 부르지 않는다', async () => {
    await mountApp({ path: '/bids', restore: 'member' })
    await openUserMenu()

    const item = activeMenuItems().find((el) => el.textContent.trim() === '내 정보')
    expect(item, '메뉴에 「내 정보」 항목이 있어야 한다').toBeTruthy()
    item.click()

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/me/account'))
    expect(logout).not.toHaveBeenCalled()
  })

  // FR-MYPAGE-01.11 (디자이너 검수 12/08): 계정 메뉴 · 서랍 「내 계정」에서 「알림」을 뺐다 (알림은 헤더 종이 맡는다). 목록 기대값을 고침
  it('[6] 로그인 PC: 계정 메뉴에서 「내 정보」는 맨 앞, 「로그아웃」 바로 앞이다', async () => {
    await mountApp({ restore: 'member' })

    await openUserMenu()

    const titles = activeMenuTitles()
    expect(titles.indexOf('내 정보')).toBe(0)
    expect(titles.indexOf('내 정보')).toBe(titles.indexOf('로그아웃') - 1)
  })

  // FR-BID-01.76 (FR-BID-01.43 Z0-5를 바꿈): 이름 · 이메일 머리가 먼저, 선 하나 아래에 「내 정보」
  it('[6] 로그인 PC: 펼친 계정 메뉴는 이름 · 이메일 머리 다음에 「내 정보」(/me/account)가 온다', async () => {
    await mountApp({ restore: 'member' })
    await openUserMenu()

    const list = document.body.querySelector('.app-header__account-menu')
    const myInfo = list.querySelector('.v-list-item')
    expect(myInfo.textContent.trim()).toBe('내 정보')
    expect(myInfo.getAttribute('href')).toBe('/me/account')
    const head = list.querySelector('.app-header__account-head')
    expect(head.compareDocumentPosition(myInfo) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
    expect(list.querySelectorAll('.v-divider')).toHaveLength(1)
  })

  // FR-BID-01.52 (FR-BID-01.43 Z0-4를 바꿈): 돋보기 Search · 알림 종 Bell · 프로필 User (Lucide 선 모양, FR-MYPAGE-01.28)
  it('[6] 로그인 PC: 헤더 아이콘은 돋보기 · 선 종 · 선 사람이다', async () => {
    await mountApp({ restore: 'member' })

    expect(header().find('button[aria-label="공고 검색"] .lucide-search').exists()).toBe(true)
    expect(header().find('.noti-bell .lucide-bell[fill="none"]').exists()).toBe(true)
    expect(header().find('.noti-bell .lucide-bell:not([fill="none"])').exists()).toBe(false)
    expect(userButton().find('.lucide-user').exists()).toBe(true)
    expect(
      userButton()
        .find('.lucide-circle-user, .lucide-circle-user-round, .lucide-user-round')
        .exists(),
    ).toBe(false)
  })

  // 요구사항 바뀜(FR-MYPAGE-01.32): 「내 계정」 묶음 대신 「내 정보」는 맨 위, 「로그아웃」은 맨 아래다
  it('[6] 로그인 360: 서랍 맨 위에 「내 정보」, 맨 아래에 「로그아웃」이 있고, 「내 정보」를 누르면 /me/account로 가며 서랍이 닫힌다', async () => {
    await mountApp({ path: '/bids', width: 360, restore: 'member' })

    await openDrawer()
    const outline = drawerOutline(drawer())
    expect(outline.at(0)).toEqual({ kind: 'item', text: '내 정보' })
    expect(outline.at(-1)).toEqual({ kind: 'item', text: '로그아웃' })
    expect(isDrawerOpen()).toBe(true)
    await drawerItem('내 정보').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/me/account'))
    expect(isDrawerOpen()).toBe(false)
    expect(logout).not.toHaveBeenCalled()
  })

  it('[6] 비로그인 PC: 헤더에 「내 정보」이 없다', async () => {
    await mountApp({ restore: 'guest' })

    expect(header().text()).not.toContain('내 정보')
    expect(header().find('a[href="/me/account"]').exists()).toBe(false)
  })

  it('[6] 비로그인 360: 서랍에 「내 정보」이 없다', async () => {
    await mountApp({ width: 360, restore: 'guest' })

    await openDrawer()

    expect(drawer().text()).not.toContain('내 정보')
    expect(drawer().find('a[href="/me/account"]').exists()).toBe(false)
  })

  it('[6] 복구 중에는 PC 헤더와 360 서랍 모두 「내 정보」이 없다', async () => {
    await mountApp({ restore: 'pending' })
    expect(header().text()).not.toContain('내 정보')
    wrapper.unmount()

    await mountApp({ width: 360, restore: 'pending' })
    await openDrawer()
    expect(drawer().text()).not.toContain('내 정보')
  })
})

// FR-MYPAGE-01.6 [4] 계정 메뉴 「알림」 옆 안 읽은 수 (리뷰 확인 필요 반영)
describe('FR-MYPAGE-01.6 계정 메뉴 「알림」 안 읽은 수', () => {
  afterEach(async () => {
    wrapper?.unmount()
    await setWidth(originalWidth)
  })

  // FR-MYPAGE-01.11 (디자이너 검수 12/08): 계정 메뉴 · 서랍 「내 계정」에서 「알림」을 뺐다 (알림은 헤더 종이 맡는다). 목록 기대값을 고침
  it('[4] 안 읽은 알림이 있어도 계정 메뉴에는 「알림」 · 수가 없고, 안 읽은 수는 헤더 종이 알린다', async () => {
    await mountApp({ restore: 'member' })
    useNotificationStore().unreadCount = 3
    await openUserMenu()

    expect(activeMenuItems().some((el) => el.textContent.includes('알림'))).toBe(false)
    expect(activeMenuItems().some((el) => el.getAttribute('href') === '/me/notifications')).toBe(
      false,
    )
    expect(document.body.querySelector('[data-testid="account-unread"]')).toBeNull()
    expect(header().find('[aria-label="알림, 안 읽음 3건"]').exists()).toBe(true)
  })
})
