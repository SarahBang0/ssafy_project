import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { h } from 'vue'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { refresh } from '@/api/auth'
import { requireAuth, waitForAuthRestore } from '@/router'
import App from '@/App.vue'
import { drawerOutline, itemsUnder } from './headerTestUtils'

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
      { path: '/me', component: page, meta: { requiresAuth: true } },
      { path: '/me/watches', component: page, meta: { requiresAuth: true } },
      { path: '/me/account', component: page, meta: { requiresAuth: true } },
      { path: '/plans', component: page, meta: { requiresAuth: true } },
      { path: '/company', component: page, meta: { requiresAuth: true } },
      { path: '/company/conditions', component: page, meta: { requiresAuth: true } },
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

// PC 글자 메뉴(로고 옆 왼쪽)의 링크
const pcMenu = () => header().find('nav')
const pcMenuLink = (title) =>
  pcMenu()
    .findAll('a')
    .find((a) => a.text() === title)

// FR-MYPAGE-01.6 (D-94 1절)으로 「맞춤 공고」 글자 메뉴는 「공고」 묶음 안 화면이 됐다. 메뉴 이름 · 서랍 항목이 바뀌어 고침 (동작: 주소 · 이동 · 서랍 닫힘 · 강조는 그대로 확인)
describe('FR-MATCH-01.12 AppHeader 「맞춤 공고」 (FR-MYPAGE-01.6: 「공고」 묶음 안)', () => {
  it('[6] 로그인 PC: 글자 메뉴가 「공고 · 입찰 관리 · 우리 회사 · 커뮤니티」 순서이고 「공고」는 /bids다', async () => {
    await mountApp({ path: '/', restore: 'member' })

    expect(
      pcMenu()
        .findAll('a')
        .map((a) => a.text()),
    ).toEqual(['공고', '입찰 관리', '우리 회사', '커뮤니티'])
    expect(pcMenuLink('공고').attributes('href')).toBe('/bids')
    expect(header().find('nav a[href="/recommended"]').exists()).toBe(false)
  })

  it('[6] 비로그인 PC: 글자 메뉴 4개가 그대로 보이고 「공고 검색」 글자 메뉴는 없다 (돋보기가 대신한다)', async () => {
    await mountApp({ path: '/', restore: 'guest' })

    expect(
      header()
        .findAll('nav a')
        .map((a) => a.text()),
    ).toEqual(['공고', '입찰 관리', '우리 회사', '커뮤니티'])
    expect(header().text()).not.toContain('공고 검색')
    expect(header().find('button[aria-label="공고 검색"]').exists()).toBe(true)
  })

  it('[7] 로그인 360: 서랍 소제목 「공고」 아래 「전체 공고」(/bids)·「맞춤 공고」(/recommended) 순서이고 「맞춤 공고」를 누르면 /recommended로 가고 서랍이 닫힌다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'member' })

    await openDrawer()

    expect(isDrawerOpen()).toBe(true)
    expect(itemsUnder(drawerOutline(drawer()), '공고')).toEqual(['전체 공고', '맞춤 공고'])
    expect(drawerItem('전체 공고').attributes('href')).toBe('/bids')
    await drawerItem('맞춤 공고').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/recommended'))
    expect(isDrawerOpen()).toBe(false)
  })

  it('[8] 로그인 PC: 사전규격 탭(/recommended/pre-specs)에서도 「공고」만 강조된다', async () => {
    await mountApp({ path: '/recommended/pre-specs', restore: 'member' })

    expect(pcMenuLink('공고').attributes('aria-current')).toBe('true')
    expect(pcMenuLink('입찰 관리').attributes('aria-current')).toBeUndefined()
    expect(pcMenuLink('우리 회사').attributes('aria-current')).toBeUndefined()
  })

  it('[8] 로그인 360: 사전규격 탭에서는 서랍의 「맞춤 공고」만 현재 화면이고 「전체 공고」는 아니다', async () => {
    await mountApp({ path: '/recommended/pre-specs', width: 360, restore: 'member' })

    await openDrawer()

    expect(drawerItem('맞춤 공고').classes()).toContain('v-list-item--active')
    expect(drawerItem('전체 공고').classes()).not.toContain('v-list-item--active')
  })
})
