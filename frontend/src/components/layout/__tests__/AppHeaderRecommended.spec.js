import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { h } from 'vue'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { refresh } from '@/api/auth'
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

const originalWidth = window.innerWidth

// Vuetify display는 창 너비와 resize 이벤트를 따른다.
async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

let wrapper
let router

// AppHeaderPlan.spec.js와 같은 방식. 맞춤 목록은 실제 라우터와 같은 중첩 모양(부모 + 빈 경로 자식 + pre-specs)으로 둔다.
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
  const frame = { render: () => h(RouterView) }
  router = createRouter({
    history,
    routes: [
      { path: '/', component: page },
      { path: '/bids', component: page },
      { path: '/login', component: page },
      { path: '/signup', component: page },
      {
        path: '/recommended',
        component: frame,
        meta: { requiresAuth: true },
        children: [
          { path: '', name: 'recommended', component: page, meta: { requiresAuth: true } },
          {
            path: 'pre-specs',
            name: 'recommended-pre-specs',
            component: page,
            meta: { requiresAuth: true },
          },
        ],
      },
      { path: '/me', component: page },
      { path: '/watches', component: page, meta: { requiresAuth: true } },
      { path: '/me/watches', component: page, meta: { requiresAuth: true } },
      { path: '/plans', component: page, meta: { requiresAuth: true } },
    ],
  })
  router.beforeEach(waitForAuthRestore)
  router.beforeEach(requireAuth)

  wrapper = mount(App, { global: { plugins: [pinia, router] }, attachTo: document.body })
  await flushPromises()
  await router.isReady()
}

const header = () => wrapper.find('header')
const drawer = () => wrapper.find('.v-navigation-drawer')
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
const pcMenu = () => header().findAll('.v-col-md-4')[1]
const pcMenuLink = (title) =>
  pcMenu()
    .findAll('a')
    .find((a) => a.text() === title)

describe('FR-MATCH-01.12 AppHeader 「맞춤 공고」 메뉴', () => {
  it('[6] 로그인 PC: 가운데 메뉴가 「공고 검색 · 맞춤 공고 · 내 찜 · 입찰 과정 보드」 순서이고 「맞춤 공고」는 /recommended다', async () => {
    await mountApp({ path: '/', restore: 'member' })

    expect(
      pcMenu()
        .findAll('a')
        .map((a) => a.text()),
    ).toEqual(['공고 검색', '맞춤 공고', '내 찜', '입찰 과정 보드'])
    expect(pcMenuLink('맞춤 공고').attributes('href')).toBe('/recommended')
  })

  it('[6] 비로그인 PC: 가운데 메뉴는 「공고 검색」만 있다', async () => {
    await mountApp({ path: '/', restore: 'guest' })

    expect(
      pcMenu()
        .findAll('a')
        .map((a) => a.text()),
    ).toEqual(['공고 검색'])
    expect(header().find('a[href="/recommended"]').exists()).toBe(false)
  })

  it('[7] 로그인 360: 서랍도 같은 순서이고 「맞춤 공고」를 누르면 /recommended로 가고 서랍이 닫힌다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'member' })

    await openDrawer()

    expect(isDrawerOpen()).toBe(true)
    expect(drawerTitles().slice(0, 4)).toEqual([
      '공고 검색',
      '맞춤 공고',
      '내 찜',
      '입찰 과정 보드',
    ])
    await drawerItem('맞춤 공고').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/recommended'))
    expect(isDrawerOpen()).toBe(false)
  })

  it('[8] 로그인 PC: 사전규격 탭(/recommended/pre-specs)에서도 「맞춤 공고」만 활성이다', async () => {
    await mountApp({ path: '/recommended/pre-specs', restore: 'member' })

    expect(pcMenuLink('맞춤 공고').classes()).toContain('v-btn--active')
    expect(pcMenuLink('공고 검색').classes()).not.toContain('v-btn--active')
    expect(pcMenuLink('내 찜').classes()).not.toContain('v-btn--active')
  })
})
