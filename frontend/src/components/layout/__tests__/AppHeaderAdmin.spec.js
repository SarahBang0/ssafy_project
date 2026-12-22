import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { refresh } from '@/api/auth'
import App from '@/App.vue'
import { requireAuth, waitForAuthRestore } from '@/router'
import { drawerOutline, headerRoutes } from './headerTestUtils'

vi.mock('@/api/auth')

const member = (admin) => ({
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '한빛소프트',
  admin,
})

const originalWidth = window.innerWidth
async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

let wrapper
let router
// AppHeaderAccount.spec.js와 같은 방식: 앱과 같은 전역 가드, 화면은 빈 페이지, 복구 성공한 회원의 admin만 바꾼다
async function mountApp({ admin, width = 1280 }) {
  await setWidth(width)
  const pinia = createPinia()
  setActivePinia(pinia)
  vi.mocked(refresh).mockResolvedValue({ accessToken: 'tok', member: member(admin) })
  const history = createMemoryHistory()
  history.replace('/')
  router = createRouter({ history, routes: headerRoutes() })
  router.beforeEach(waitForAuthRestore)
  router.beforeEach(requireAuth)
  wrapper = mount(App, { global: { plugins: [pinia, router] }, attachTo: document.body })
  await flushPromises()
  await router.isReady()
}

const menuTitles = () =>
  [...document.body.querySelectorAll('.v-overlay--active .v-list-item')].map((el) =>
    el.textContent.trim(),
  )
async function openAccountMenu() {
  await wrapper.find('header button[aria-label="내 계정"]').trigger('click')
  await flushPromises()
}
const drawer = () => wrapper.find('.v-navigation-drawer')

beforeEach(() => {
  // jsdom에는 visualViewport가 없다. v-menu(계정 메뉴)가 열릴 때 위치를 계산하며 쓴다 (AppHeaderAccount.spec.js와 같음)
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
afterEach(async () => {
  wrapper?.unmount()
  wrapper = null
  document.body.innerHTML = ''
  vi.unstubAllGlobals()
  await setWidth(originalWidth)
})

describe('FR-ADMIN-01.4 관리자 메뉴 「수집 이력」', () => {
  it('[2] 관리자 PC: 계정 메뉴에 「내 정보」 다음 「수집 이력」이 있고 누르면 /admin/collect-logs', async () => {
    await mountApp({ admin: true })
    await openAccountMenu()
    expect(menuTitles()).toEqual(['내 정보', '수집 이력', '로그아웃'])
    const item = [...document.body.querySelectorAll('.v-overlay--active .v-list-item')].find(
      (el) => el.textContent.trim() === '수집 이력',
    )
    item.click()
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/admin/collect-logs'))
  })

  it('[2] 관리자가 아니면 PC 계정 메뉴에 「수집 이력」이 없다', async () => {
    await mountApp({ admin: false })
    await openAccountMenu()
    expect(menuTitles()).toEqual(['내 정보', '로그아웃'])
  })

  // 요구사항 바뀜(FR-MYPAGE-01.32): 「내 계정」 묶음 대신 맨 위 「내 정보」 다음에 「수집 이력」
  it('[2] 360 서랍: 관리자만 「내 정보」 다음에 「수집 이력」', async () => {
    await mountApp({ admin: true, width: 360 })
    await wrapper.find('button[aria-label="메뉴 열기"]').trigger('click')
    await flushPromises()
    expect(drawerOutline(drawer()).slice(0, 3)).toEqual([
      { kind: 'item', text: '내 정보' },
      { kind: 'item', text: '수집 이력' },
      { kind: 'divider' },
    ])
    wrapper.unmount()
    document.body.innerHTML = ''
    await mountApp({ admin: false, width: 360 })
    await wrapper.find('button[aria-label="메뉴 열기"]').trigger('click')
    await flushPromises()
    expect(drawerOutline(drawer()).slice(0, 2)).toEqual([
      { kind: 'item', text: '내 정보' },
      { kind: 'divider' },
    ])
    expect(drawer().text()).not.toContain('수집 이력')
  })
})
