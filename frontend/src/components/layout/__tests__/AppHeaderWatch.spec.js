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

// AppHeaderAuth.spec.js와 같은 방식: 테스트마다 새 라우터·pinia, 앱과 같은 전역 가드, 화면은 빈 페이지.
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
      { path: '/me/watches', component: page, meta: { requiresAuth: true } },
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

describe('FR-WATCH-03.5 AppHeader 「내 찜」 메뉴', () => {
  it('[3] 로그인 PC: 가운데 메뉴에 「내 찜」이 있고 누르면 /me/watches로 간다', async () => {
    await mountApp({ path: '/', restore: 'member' })

    const menu = header().find('a[href="/me/watches"]')
    expect(menu.exists(), '헤더에 「내 찜」 메뉴가 있어야 한다').toBe(true)
    expect(menu.text()).toBe('내 찜')
    await menu.trigger('click')

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/me/watches'))
  })

  it('[4] 로그인 360: 서랍에 「내 찜」이 있고 누르면 /me/watches로 간다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'member' })

    await openDrawer()

    expect(drawerTitles(), '서랍에 「내 찜」 메뉴가 있어야 한다').toContain('내 찜')
    await drawerItem('내 찜').trigger('click')
    await flushPromises()
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/me/watches'))
  })

  it('[5] 비로그인 PC: 메뉴는 「공고 검색」뿐이고 「내 찜」은 없다', async () => {
    await mountApp({ path: '/', restore: 'guest' })

    expect(header().find('a[href="/bids"]').text()).toBe('공고 검색')
    expect(header().text()).not.toContain('내 찜')
    expect(header().find('a[href="/me/watches"]').exists()).toBe(false)
  })

  it('[5] 비로그인 360: 서랍 메뉴는 「공고 검색」뿐이고 「내 찜」은 없다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'guest' })

    await openDrawer()

    expect(drawerTitles()).toContain('공고 검색')
    expect(drawer().text()).not.toContain('내 찜')
    expect(drawer().find('a[href="/me/watches"]').exists()).toBe(false)
  })

  it('[6] 로그인 PC: /me/watches에 있으면 「내 찜」이 현재 화면(aria-current=page)으로 강조된다', async () => {
    await mountApp({ path: '/me/watches', restore: 'member' })

    const menu = header().find('a[href="/me/watches"]')
    expect(menu.exists(), '헤더에 「내 찜」 메뉴가 있어야 한다').toBe(true)
    expect(menu.attributes('aria-current')).toBe('page')
  })

  it('[6] 로그인 360: /me/watches에 있으면 서랍의 「내 찜」이 현재 화면(aria-current=page)으로 강조된다', async () => {
    await mountApp({ path: '/me/watches', width: 360, restore: 'member' })

    await openDrawer()

    expect(drawerTitles(), '서랍에 「내 찜」 메뉴가 있어야 한다').toContain('내 찜')
    expect(drawer().find('a[href="/me/watches"]').attributes('aria-current')).toBe('page')
  })

  it('[8] 로그인 PC: 로그아웃(clear)하면 메뉴가 「공고 검색」만 남는다', async () => {
    await mountApp({ path: '/', restore: 'member' })
    expect(
      header().find('a[href="/me/watches"]').exists(),
      '로그인 중에는 「내 찜」이 있어야 한다',
    ).toBe(true)

    auth.clear()
    await flushPromises()

    expect(header().find('a[href="/bids"]').text()).toBe('공고 검색')
    expect(header().text()).not.toContain('내 찜')
  })

  it('[8] 로그인 360: 로그아웃(clear)하면 서랍 메뉴가 「공고 검색」만 남는다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'member' })
    await openDrawer()
    expect(drawerTitles(), '로그인 중에는 「내 찜」이 있어야 한다').toContain('내 찜')

    auth.clear()
    await flushPromises()

    expect(drawerTitles()).toContain('공고 검색')
    expect(drawer().text()).not.toContain('내 찜')
  })
})
