import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'

import App from '@/App.vue'
import ApiError from '@/api/ApiError'
import { refresh } from '@/api/auth'
import { requireAuth, waitForAuthRestore } from '@/router'
import { useMobileMenuStore } from '@/stores/mobileMenu'

import { headerRoutes } from './headerTestUtils'

vi.mock('@/api/auth')

const member = { id: 1, name: '홍길동', email: 'a@b.com', role: 'OWNER', companyName: '' }

const originalWidth = window.innerWidth
async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

let wrapper
async function mountApp({ loggedIn = true } = {}) {
  await setWidth(360)
  const pinia = createPinia()
  setActivePinia(pinia)
  if (loggedIn) vi.mocked(refresh).mockResolvedValue({ accessToken: 'tok', member })
  else vi.mocked(refresh).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
  const history = createMemoryHistory()
  history.replace('/')
  const router = createRouter({ history, routes: headerRoutes() })
  router.beforeEach(waitForAuthRestore)
  router.beforeEach(requireAuth)
  wrapper = mount(App, { global: { plugins: [pinia, router] }, attachTo: document.body })
  await flushPromises()
  await router.isReady()
}

const drawer = () => wrapper.find('.v-navigation-drawer')
const isOpen = () => drawer().classes().includes('v-navigation-drawer--active')
const menuButton = () => wrapper.find('header .ui-header-icon')
async function clickMenu() {
  await menuButton().trigger('click')
  await flushPromises()
}

beforeEach(() => {
  vi.mocked(refresh).mockReset()
  // 맨 위로 버튼이 보이는 자리
  Object.defineProperty(window, 'scrollY', { configurable: true, value: 5000 })
})
afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  Object.defineProperty(window, 'scrollY', { configurable: true, value: 0 })
  await setWidth(originalWidth)
})

describe('960 미만 오른쪽 메뉴 (FR-MYPAGE-01.32)', () => {
  it('☰는 열면 X · 「메뉴 닫기」로 바뀌고 같은 버튼을 다시 누르면 닫힌다', async () => {
    await mountApp()
    const element = menuButton().element
    expect(menuButton().attributes('aria-label')).toBe('메뉴 열기')
    expect(menuButton().attributes('aria-expanded')).toBe('false')
    expect(menuButton().attributes('aria-controls')).toBe(drawer().attributes('id'))

    await clickMenu()
    expect(isOpen()).toBe(true)
    expect(menuButton().element).toBe(element)
    expect(menuButton().attributes('aria-label')).toBe('메뉴 닫기')
    expect(menuButton().attributes('aria-expanded')).toBe('true')
    expect(menuButton().find('.lucide-x').exists()).toBe(true)

    await clickMenu()
    expect(isOpen()).toBe(false)
    expect(menuButton().find('.lucide-menu').exists()).toBe(true)
  })

  it('Esc로 닫히고 초점이 ☰로 돌아온다', async () => {
    await mountApp()
    await clickMenu()
    drawer().find('a').element.focus()

    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    await flushPromises()

    expect(isOpen()).toBe(false)
    expect(document.activeElement).toBe(menuButton().element)
  })

  it('열려 있는 동안 챗봇 · 맨 위로가 숨고, 960 이상으로 넓어지면 닫히며 다시 보인다', async () => {
    await mountApp()
    const chat = () => wrapper.find('.chat-widget').element.style.display
    const backToTop = () => wrapper.find('[data-testid="back-to-top"]').exists()
    expect(chat()).toBe('')
    expect(backToTop()).toBe(true)

    await clickMenu()
    expect(useMobileMenuStore().open).toBe(true)
    expect(chat()).toBe('none')
    await vi.waitFor(() => expect(backToTop()).toBe(false))

    await setWidth(1280)
    await flushPromises()
    expect(useMobileMenuStore().open).toBe(false)
    expect(chat()).toBe('')
    expect(backToTop()).toBe(true)

    await setWidth(360)
    await flushPromises()
    expect(isOpen()).toBe(false)
  })

  it('맨 위 칸: 비로그인은 「로그인」(line) · 「회원가입」(primary) 버튼이고, 로그인하면 계정 정보다(회사명이 없으면 줄도 없다)', async () => {
    await mountApp({ loggedIn: false })
    await clickMenu()
    const top = () => drawer().find('.app-drawer__top')
    expect(top().find('a[href="/login"]').classes()).toContain('ui-btn--line')
    expect(top().find('a[href="/signup"]').classes()).toContain('ui-btn--primary')
    wrapper.unmount()

    await mountApp()
    await clickMenu()
    const lines = top().findAll('[data-testid="drawer-account-info"] > div')
    expect(lines.map((line) => line.text())).toEqual([member.name, member.email])
    expect(top().find('a').exists()).toBe(false)
  })
})
