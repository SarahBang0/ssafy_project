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

// 01.5가 헤더 「내 찜」 글자 메뉴를 없애고 「입찰 관리」 묶음(PC 글자 메뉴 · 360 서랍 「찜한 공고」)으로 옮겼다 (FR-MYPAGE-01.5, D-76 4절)
const pcMenuLink = (title) =>
  header()
    .findAll('nav a')
    .find((a) => a.text() === title)

describe('FR-WATCH-03.5 AppHeader 「내 찜」 → 「입찰 관리」 메뉴 (FR-MYPAGE-01.5)', () => {
  it('[3] 로그인 PC: 「내 찜」 글자 메뉴는 없고 글자 메뉴 「입찰 관리」(/me)가 있다', async () => {
    await mountApp({ path: '/', restore: 'member' })

    expect(header().text()).not.toContain('내 찜')
    expect(header().find('a[href="/me/watches"]').exists()).toBe(false)
    const menu = pcMenuLink('입찰 관리')
    expect(menu, '헤더에 「입찰 관리」 글자 메뉴가 있어야 한다').toBeTruthy()
    expect(menu.attributes('href')).toBe('/me')
    await menu.trigger('click')

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/me'))
  })

  it('[4] 로그인 360: 서랍 소제목 「입찰 관리」 아래 「찜한 공고」가 있고 누르면 /me/watches로 간다 (「내 찜」은 없다)', async () => {
    await mountApp({ path: '/', width: 360, restore: 'member' })

    await openDrawer()

    expect(drawer().text()).not.toContain('내 찜')
    expect(itemsUnder(drawerOutline(drawer()), '입찰 관리')).toContain('찜한 공고')
    await drawerItem('찜한 공고').trigger('click')
    await flushPromises()
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/me/watches'))
  })

  it('[5] 비로그인 PC: 글자 메뉴가 없어 「내 찜」·「입찰 관리」도 없다', async () => {
    await mountApp({ path: '/', restore: 'guest' })

    expect(header().text()).not.toContain('내 찜')
    expect(header().text()).not.toContain('입찰 관리')
    expect(header().find('a[href="/me/watches"]').exists()).toBe(false)
  })

  it('[5] 비로그인 360: 서랍에 「내 찜」·「찜한 공고」가 없다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'guest' })

    await openDrawer()

    expect(drawer().text()).not.toContain('내 찜')
    expect(drawer().text()).not.toContain('찜한 공고')
    expect(drawer().find('a[href="/me/watches"]').exists()).toBe(false)
  })

  it('[6] 로그인 PC: /me/watches에 있으면 「입찰 관리」가 현재 묶음(aria-current=true)으로 강조된다', async () => {
    await mountApp({ path: '/me/watches', restore: 'member' })

    const menu = pcMenuLink('입찰 관리')
    expect(menu.attributes('aria-current')).toBe('true')
  })

  it('[6] 로그인 360: /me/watches에 있으면 서랍의 「찜한 공고」가 현재 화면(aria-current=page)이다', async () => {
    await mountApp({ path: '/me/watches', width: 360, restore: 'member' })

    await openDrawer()

    expect(drawer().find('a[href="/me/watches"]').attributes('aria-current')).toBe('page')
  })

  it('[8] 로그인 PC: 로그아웃(clear)하면 세 메뉴가 사라지고 「커뮤니티」만 남는다', async () => {
    await mountApp({ path: '/', restore: 'member' })
    expect(pcMenuLink('입찰 관리'), '로그인 중에는 「입찰 관리」가 있어야 한다').toBeTruthy()

    auth.clear()
    await flushPromises()

    expect(
      header()
        .findAll('nav a')
        .map((a) => a.text()),
    ).toEqual(['커뮤니티'])
    expect(header().text()).not.toContain('입찰 관리')
  })

  it('[8] 로그인 360: 로그아웃(clear)하면 서랍에서 「찜한 공고」가 빠진다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'member' })
    await openDrawer()
    expect(drawer().text(), '로그인 중에는 「찜한 공고」가 있어야 한다').toContain('찜한 공고')

    auth.clear()
    await flushPromises()

    expect(drawer().text()).not.toContain('찜한 공고')
    expect(drawer().find('a[href="/login"]').exists()).toBe(true)
  })
})
