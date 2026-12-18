import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import { readFileSync } from 'node:fs'

import ApiError from '@/api/ApiError'
import { refresh } from '@/api/auth'
import { requireAuth, waitForAuthRestore } from '@/router'
import App from '@/App.vue'
import { useNotificationStore } from '@/stores/notifications'
import { headerRoutes } from './headerTestUtils'

vi.mock('@/api/auth')

// FR-BID-01.52 (5차 검수 S10): 상단바 오른쪽 세 아이콘 통일. 검색 · 알림 · 프로필 모두 선 모양, 24px, --ink.
const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '한빛소프트',
}

const originalWidth = window.innerWidth
let wrapper

async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

async function mountApp({ width = 1280, loggedIn = true } = {}) {
  await setWidth(width)
  const pinia = createPinia()
  setActivePinia(pinia)
  if (loggedIn) {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'tok', member })
  } else {
    vi.mocked(refresh).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
  }
  const history = createMemoryHistory()
  history.replace('/')
  const router = createRouter({ history, routes: headerRoutes({ render: () => null }) })
  router.beforeEach(waitForAuthRestore)
  router.beforeEach(requireAuth)
  wrapper = mount(App, { global: { plugins: [pinia, router] }, attachTo: document.body })
  await flushPromises()
  await router.isReady()
}

const header = () => wrapper.find('header')
const search = () => header().find('button[aria-label="공고 검색"]')
const bell = () => header().find('.noti-bell')
const account = () => header().find('button[aria-label="내 계정"]')
// Lucide는 <i class="v-icon"> 안에 svg.lucide-<이름>을 그린다. 크기(font-size)는 바깥 v-icon에 있으므로 svg의 부모 v-icon을 돌려준다.
const iconOf = (button, name) => {
  const svg = button.find(`.v-icon > svg.${name}`)
  return svg.exists()
    ? button.findAll('.v-icon').find((i) => i.element === svg.element.parentElement)
    : svg
}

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
  vi.mocked(refresh).mockReset()
})
afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
  await setWidth(originalWidth)
})

describe('FR-BID-01.52 상단바 검색 · 알림 · 프로필 아이콘 통일', () => {
  it('[1] 로그인 PC: 검색 Search · 알림 Bell · 프로필 User, 모두 24px', async () => {
    await mountApp()

    for (const [button, name] of [
      [search(), 'lucide-search'],
      [bell(), 'lucide-bell'],
      [account(), 'lucide-user'],
    ]) {
      const icon = iconOf(button, name)
      expect(icon.exists(), `${name} 아이콘이 있어야 한다`).toBe(true)
      expect(icon.attributes('style')).toContain('font-size: 24px')
    }
    // 채운 종 · 동그라미 안의 사람 같은 다른 모양이 아니다 (선 종 fill=none, 사람 하나)
    expect(header().find('.lucide-bell:not([fill="none"])').exists()).toBe(false)
    expect(
      header().find('.lucide-circle-user, .lucide-user-round, .lucide-circle-user-round').exists(),
    ).toBe(false)
  })

  it('[1] 세 아이콘 색은 --ink다 (헤더 아이콘 규칙이 --accent-deep이 아니다)', () => {
    const tokens = readFileSync('src/styles/tokens.css', 'utf8')
    const rule = tokens.match(/\.ui-icon-hover\.v-btn,\s*\.ui-header-icon\.v-btn\s*\{([^}]*)\}/)
    expect(rule, '헤더 아이콘 색 규칙이 있어야 한다').toBeTruthy()
    expect(rule[1]).toMatch(/color:\s*var\(--ink\)/)
    expect(rule[1]).not.toMatch(/accent-deep/)
  })

  it('[2] 프로필은 테두리 상자 · ⌄ 화살표 · 글자 없이 사람 아이콘 하나만이고, 다른 두 버튼과 같은 아이콘 버튼이다', async () => {
    await mountApp()

    const button = account()
    expect(button.find('.lucide-chevron-down').exists()).toBe(false)
    expect(button.find('.v-icon').exists()).toBe(true)
    expect(button.findAll('.v-icon')).toHaveLength(1)
    expect(button.text()).toBe('')
    expect(button.classes()).not.toContain('app-header__account')
    expect(button.classes()).not.toContain('v-btn--variant-outlined')
    expect(button.classes()).toContain('v-btn--icon')
    expect(button.classes()).toContain('ui-icon-hover')
    expect(search().classes()).toContain('v-btn--icon')
    expect(bell().classes()).toContain('v-btn--icon')
  })

  it('[2] 프로필을 누르면 지금 메뉴가 열리고 aria-haspopup · aria-expanded · 이름이 그대로다', async () => {
    await mountApp()

    expect(account().attributes('aria-label')).toBe('내 계정')
    expect(account().attributes('title')).toBe('내 계정')
    expect(account().attributes('aria-haspopup')).toBe('menu')
    expect(account().attributes('aria-expanded')).toBe('false')

    await account().trigger('click')
    await vi.waitFor(() =>
      expect(document.body.querySelector('.v-overlay--active .v-list-item')).not.toBeNull(),
    )
    expect(account().attributes('aria-expanded')).toBe('true')
    expect(document.body.querySelector('.app-header__account-menu').textContent).toContain(
      '로그아웃',
    )
  })

  it('[3] 알림 빨간 숫자 배지는 그대로다', async () => {
    await mountApp()
    useNotificationStore().unreadCount = 3
    await flushPromises()

    expect(bell().attributes('aria-label')).toBe('알림, 안 읽음 3건')
    const badge = bell().find('.v-badge__badge')
    expect(badge.exists()).toBe(true)
    expect(badge.text()).toBe('3')
    expect(badge.classes()).toContain('bg-error')
  })

  it('[4] 세 버튼 누를 자리는 아이콘 버튼 기본 크기(40px) 이상이고, 마우스 올림 규칙은 --teal-50이다', async () => {
    await mountApp()

    for (const button of [search(), bell(), account()]) {
      expect(button.classes()).not.toContain('v-btn--size-small')
      expect(button.classes()).not.toContain('v-btn--density-compact')
    }
    const tokens = readFileSync('src/styles/tokens.css', 'utf8')
    expect(tokens).toMatch(/\.ui-icon-hover\.v-btn:hover,[^{]*\{\s*background:\s*var\(--teal-50\)/)
  })

  it('[5] 360 상단바: 서랍 메뉴 아이콘 Menu도 24px이고 검색은 같은 규칙이다', async () => {
    await mountApp({ width: 360 })

    const menu = header().find('button[aria-label="메뉴 열기"]')
    const icon = iconOf(menu, 'lucide-menu')
    expect(icon.exists()).toBe(true)
    expect(icon.attributes('style')).toContain('font-size: 24px')
    expect(iconOf(search(), 'lucide-search').attributes('style')).toContain('font-size: 24px')
    expect(iconOf(bell(), 'lucide-bell').attributes('style')).toContain('font-size: 24px')
  })
})
