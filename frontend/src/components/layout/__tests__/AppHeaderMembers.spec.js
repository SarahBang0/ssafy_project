// FR-USER-07.22 헤더 「우리 회사」 펼침(PC) · 360 서랍의 「회사 구성원」
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { refresh } from '@/api/auth'
import App from '@/App.vue'
import { requireAuth, waitForAuthRestore } from '@/router'
import { useAuthStore } from '@/stores/auth'
import { drawerOutline, headerRoutes, itemsUnder } from './headerTestUtils'

vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

let wrapper
// 로그인 복구까지 끝낸 앱. 회원 종류 조회는 main.js에서만 켜므로 memberType을 직접 넣는다.
async function mountApp({ memberType, width = 1280, path = '/' }) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
  const pinia = createPinia()
  setActivePinia(pinia)
  vi.mocked(refresh).mockResolvedValue({ accessToken: 'tok', member })
  const history = createMemoryHistory()
  history.replace(path)
  const page = { render: () => null }
  const routes = [
    ...headerRoutes(),
    { path: '/company/members', component: page, meta: { requiresAuth: true } },
  ]
  const router = createRouter({ history, routes })
  router.beforeEach(waitForAuthRestore)
  router.beforeEach(requireAuth)
  wrapper = mount(App, { global: { plugins: [pinia, router] }, attachTo: document.body })
  await flushPromises()
  await router.isReady()
  useAuthStore().memberType = memberType
  await flushPromises()
}

const drawer = () => wrapper.find('.v-navigation-drawer')
async function openDrawer() {
  await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
  await flushPromises()
}
// 「우리 회사」 열(네 번째 묶음 = 인덱스 2)의 링크 글자
const panelLinks = () =>
  [...document.body.querySelectorAll('[data-testid="header-panel-col-2"] a')].map((a) =>
    a.textContent.trim(),
  )

beforeEach(() => {
  vi.stubGlobal('visualViewport', {
    width: window.innerWidth,
    height: window.innerHeight,
    offsetLeft: 0,
    offsetTop: 0,
    scale: 1,
    addEventListener() {},
    removeEventListener() {},
  })
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
})

describe('AppHeader 회사 구성원 (FR-USER-07.22)', () => {
  it('[1][4] 기업 회원: PC 펼침과 360 서랍 모두 「관심 기업」 다음에 「회사 구성원」, /company/members에서 「우리 회사」가 강조된다', async () => {
    await mountApp({ memberType: 'COMPANY', path: '/company/members' })

    expect(wrapper.find('header nav a[href="/company"]').attributes('aria-current')).toBe('true')
    await wrapper.find('header button[aria-label="우리 회사 하위 메뉴"]').trigger('click')
    await flushPromises()
    expect(panelLinks()).toEqual(['회사 프로필', '맞춤 조건', '관심 기업', '회사 구성원'])
    wrapper.unmount()

    await mountApp({ memberType: 'COMPANY', width: 360, path: '/company/members' })
    await openDrawer()
    expect(itemsUnder(drawerOutline(drawer()), '우리 회사')).toEqual([
      '회사 프로필',
      '맞춤 조건',
      '관심 기업',
      '회사 구성원',
    ])
    expect(drawer().find('a[aria-current="page"]').text()).toBe('회사 구성원')
  })

  it('[5] 개인 회원 · 회원 종류를 받기 전에는 PC 펼침에도 서랍에도 「회사 구성원」이 없다', async () => {
    for (const memberType of ['PERSONAL', null]) {
      await mountApp({ memberType })
      await wrapper.find('header nav button[aria-label$="하위 메뉴"]').trigger('click')
      await flushPromises()
      expect(panelLinks()).not.toContain('회사 구성원')
      expect(wrapper.find('header').text()).not.toContain('회사 구성원')
      wrapper.unmount()

      await mountApp({ memberType, width: 360 })
      await openDrawer()
      expect(drawer().text()).not.toContain('회사 구성원')
      wrapper.unmount()
    }
  })
})
