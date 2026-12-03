import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { refresh } from '@/api/auth'
import { requireAuth, waitForAuthRestore } from '@/router'
import { useAuthStore } from '@/stores/auth'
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
    routes: [
      { path: '/', component: page },
      { path: '/bids', component: page },
      { path: '/login', component: page },
      { path: '/signup', component: page },
      { path: '/recommended', component: page },
      { path: '/me', component: page },
      { path: '/watches', component: page, meta: { requiresAuth: true } },
      { path: '/me/watches', component: page, meta: { requiresAuth: true } },
      { path: '/plans', component: page, meta: { requiresAuth: true } },
    ],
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
const drawerTitles = () => drawerItems().map((item) => item.text())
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

// PC 가운데 메뉴의 링크 글자 순서 (오른쪽 「내 메뉴」·로그인 버튼은 빼고 가운데 열만 본다)
const pcMenuTitles = () =>
  header()
    .findAll('.v-col-md-4')[1]
    .findAll('a')
    .map((a) => a.text())

describe('FR-PLAN-01.7 AppHeader 「입찰 과정 보드」 메뉴', () => {
  it('[4] 로그인 PC: 가운데 메뉴가 「공고 검색 · 내 찜 · 입찰 과정 보드」 순서이고 「입찰 과정 보드」를 누르면 /plans로 간다', async () => {
    await mountApp({ path: '/', restore: 'member' })

    expect(pcMenuTitles()).toEqual(['공고 검색', '맞춤 공고', '내 찜', '입찰 과정 보드'])
    const menu = header().find('a[href="/plans"]')
    expect(menu.text()).toBe('입찰 과정 보드')
    await menu.trigger('click')

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/plans'))
  })

  it('[5] 로그인 360: 서랍도 같은 순서이고 「입찰 과정 보드」를 누르면 /plans로 가고 서랍이 닫힌다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'member' })

    await openDrawer()

    expect(isDrawerOpen()).toBe(true)
    const titles = drawerTitles()
    expect(titles.indexOf('공고 검색')).toBeGreaterThanOrEqual(0)
    expect(titles.indexOf('내 찜')).toBeGreaterThan(titles.indexOf('공고 검색'))
    expect(titles.indexOf('입찰 과정 보드')).toBeGreaterThan(titles.indexOf('내 찜'))
    await drawerItem('입찰 과정 보드').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/plans'))
    expect(isDrawerOpen()).toBe(false)
  })

  it('[6] 비로그인 PC: 「입찰 과정 보드」가 없다', async () => {
    await mountApp({ path: '/', restore: 'guest' })

    expect(header().text()).not.toContain('입찰 과정 보드')
    expect(header().find('a[href="/plans"]').exists()).toBe(false)
  })

  it('[6] 비로그인 360: 서랍에 「입찰 과정 보드」가 없다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'guest' })

    await openDrawer()

    expect(drawerTitles()).toContain('공고 검색')
    expect(drawer().text()).not.toContain('입찰 과정 보드')
    expect(drawer().find('a[href="/plans"]').exists()).toBe(false)
  })

  it('[7] 로그인 PC: /plans에 있으면 「입찰 과정 보드」가 aria-current=page로 강조된다', async () => {
    await mountApp({ path: '/plans', restore: 'member' })

    const menu = header().find('a[href="/plans"]')
    expect(menu.exists(), '헤더에 「입찰 과정 보드」 메뉴가 있어야 한다').toBe(true)
    expect(menu.attributes('aria-current')).toBe('page')
  })

  it('[7] 로그인 360: /plans에 있으면 서랍의 「입찰 과정 보드」가 aria-current=page로 강조된다', async () => {
    await mountApp({ path: '/plans', width: 360, restore: 'member' })

    await openDrawer()

    expect(drawerTitles(), '서랍에 「입찰 과정 보드」 메뉴가 있어야 한다').toContain(
      '입찰 과정 보드',
    )
    expect(drawer().find('a[href="/plans"]').attributes('aria-current')).toBe('page')
  })

  it('[8] 로그인 PC: 로그아웃(clear)하면 「입찰 과정 보드」가 메뉴에서 빠진다', async () => {
    await mountApp({ path: '/', restore: 'member' })
    expect(
      header().find('a[href="/plans"]').exists(),
      '로그인 중에는 「입찰 과정 보드」가 있어야 한다',
    ).toBe(true)

    auth.clear()
    await flushPromises()

    expect(header().find('a[href="/bids"]').text()).toBe('공고 검색')
    expect(header().text()).not.toContain('입찰 과정 보드')
  })

  it('[8] 로그인 360: 로그아웃(clear)하면 서랍에서 「입찰 과정 보드」가 빠진다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'member' })
    await openDrawer()
    expect(drawerTitles(), '로그인 중에는 「입찰 과정 보드」가 있어야 한다').toContain(
      '입찰 과정 보드',
    )

    auth.clear()
    await flushPromises()

    expect(drawerTitles()).toContain('공고 검색')
    expect(drawer().text()).not.toContain('입찰 과정 보드')
  })
})
