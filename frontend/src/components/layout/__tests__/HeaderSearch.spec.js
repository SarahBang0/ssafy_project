import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { refresh } from '@/api/auth'
import { requireAuth, waitForAuthRestore } from '@/router'
import App from '@/App.vue'
import { headerRoutes } from './headerTestUtils'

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

async function mountApp({ path = '/', width = 1280, restore = 'member' } = {}) {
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
  router = createRouter({ history, routes: headerRoutes() })
  router.beforeEach(waitForAuthRestore)
  router.beforeEach(requireAuth)

  wrapper = mount(App, { global: { plugins: [pinia, router] }, attachTo: document.body })
  await flushPromises()
  await router.isReady()
}

const magnifier = () => wrapper.find('header button[aria-label="공고 검색"]')
// 검색창(v-menu)은 body 쪽 오버레이에 그려진다
const panel = () => document.body.querySelector('.v-overlay--active .header-search')
const input = () =>
  document.body.querySelector('.v-overlay--active input[aria-label="공고명 검색"]')

async function openSearch() {
  await magnifier().trigger('click')
  await vi.waitFor(() => expect(input()).toBeTruthy())
  // v-overlay는 열린 직후 한 틱 뒤에 맨 위 겹침으로 인정한다 (그 전에는 Esc를 무시한다)
  await new Promise((resolve) => setTimeout(resolve, 20))
}

// jsdom에서는 열리는 애니메이션이 끝나지 않아 v-menu의 after-enter가 오지 않는다. 브라우저처럼 끝을 알린다.
function finishOpening() {
  wrapper
    .findComponent({ name: 'HeaderSearch' })
    .findComponent({ name: 'VOverlay' })
    .vm.$emit('afterEnter')
}

async function type(value) {
  input().value = value
  input().dispatchEvent(new Event('input', { bubbles: true }))
  await flushPromises() // v-model이 부모를 거쳐 돌아올 때까지 기다린다
}

async function pressKey(key, init = {}) {
  input().dispatchEvent(new KeyboardEvent('keydown', { key, bubbles: true, ...init }))
  await flushPromises()
}

beforeEach(() => {
  vi.mocked(refresh).mockReset()
  // jsdom에는 visualViewport가 없다. v-menu가 열릴 때 위치를 계산하며 쓰므로 빈 구현으로 채운다.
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
  wrapper = undefined
  vi.unstubAllGlobals()
  await setWidth(originalWidth)
})

describe('FR-MYPAGE-01.5 AppHeader 돋보기 검색창', () => {
  it('[4] 돋보기를 누르면 검색창이 열리고 입력 칸에 접근 이름과 포커스가 있다 (처음에는 닫혀 있다)', async () => {
    await mountApp()
    expect(panel()).toBeNull()

    await openSearch()

    expect(panel()).toBeTruthy()
    expect(input().getAttribute('aria-label')).toBe('공고명 검색')
    finishOpening()
    expect(document.activeElement).toBe(input())
  })

  // 지은 #570 리뷰: 열리는 중(visibility: hidden)에 focus()를 부르면 브라우저가 무시해 포커스가 돋보기에 남았다.
  // 그래서 열리는 애니메이션이 끝난 뒤(after-enter)에만 옮긴다.
  it('[4] 포커스는 검색창이 다 열린 뒤(after-enter)에 입력 칸으로 옮긴다', async () => {
    await mountApp()
    await openSearch()
    expect(document.activeElement).not.toBe(input())

    finishOpening()

    expect(document.activeElement).toBe(input())
  })

  it.each([
    ['앞뒤 공백을 뺀 값', '  시스템 구축  ', { keyword: '시스템 구축' }],
    ['빈 값', '', {}],
    ['공백뿐인 값', '   ', {}],
  ])('[4] Enter: %s → /bids로 이동하고 검색창이 닫힌다', async (_label, text, query) => {
    await mountApp({ path: '/me' })
    await openSearch()

    await type(text)
    await pressKey('Enter')

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/bids'))
    expect(router.currentRoute.value.query).toEqual(query)
    await vi.waitFor(() => expect(panel()).toBeNull())
  })

  it('[4] 한글 조합 중 Enter는 이동하지 않고 검색창이 열려 있다', async () => {
    await mountApp({ path: '/me' })
    await openSearch()

    await type('시스템')
    await pressKey('Enter', { isComposing: true })

    expect(router.currentRoute.value.fullPath).toBe('/me')
    expect(panel()).toBeTruthy()
  })

  it('[4] 이미 /bids에 있을 때 빈 값으로 Enter해도 검색창이 닫힌다', async () => {
    await mountApp({ path: '/bids' })
    await openSearch()

    await pressKey('Enter')

    await vi.waitFor(() => expect(panel()).toBeNull())
    expect(router.currentRoute.value.fullPath).toBe('/bids')
  })

  it('[4] 「전체 공고 보기 →」를 누르면 /bids로 가고 검색창이 닫힌다 (입력한 글자는 보내지 않는다)', async () => {
    await mountApp({ path: '/me' })
    await openSearch()
    await type('시스템')

    const link = [...panel().querySelectorAll('a')].find(
      (a) => a.textContent.trim() === '전체 공고 보기 →',
    )
    expect(link, '검색창 아래 「전체 공고 보기 →」가 있어야 한다').toBeTruthy()
    link.click()

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/bids'))
    await vi.waitFor(() => expect(panel()).toBeNull())
  })

  it('[4] Esc를 누르면 검색창이 닫히고 이동하지 않는다', async () => {
    await mountApp({ path: '/me' })
    await openSearch()
    await type('시스템')

    await pressKey('Escape')

    await vi.waitFor(() => expect(panel()).toBeNull())
    expect(router.currentRoute.value.fullPath).toBe('/me')
  })

  it('[4] 다른 화면으로 이동하면 열려 있던 검색창이 닫힌다', async () => {
    await mountApp({ path: '/me' })
    await openSearch()

    await router.push('/recommended')
    await flushPromises()

    await vi.waitFor(() => expect(panel()).toBeNull())
  })

  it('[4] 비로그인에도 같은 돋보기가 있고 검색할 수 있다', async () => {
    await mountApp({ path: '/', restore: 'guest' })
    await openSearch()

    await type('도로')
    await pressKey('Enter')

    await vi.waitFor(() => expect(router.currentRoute.value.query).toEqual({ keyword: '도로' }))
  })

  it('[4] 360px에서도 돋보기를 누르면 검색창이 열리고 Enter로 검색한다', async () => {
    await mountApp({ path: '/', width: 360 })
    await openSearch()

    await type(' 도로 ')
    await pressKey('Enter')

    await vi.waitFor(() => expect(router.currentRoute.value.query).toEqual({ keyword: '도로' }))
  })

  it('「전체 공고 보기」는 홈과 같은 UiMoreLink이고 화살표는 하나다 (FR-REVIEW-06.6 2차 11)', async () => {
    await mountApp()
    await openSearch()

    const link = panel().querySelector('a.ui-more-link')
    expect(link.getAttribute('href')).toBe('/bids')
    expect(link.textContent.match(/→/g)).toHaveLength(1)
  })

  // FR-REVIEW-06.6 9: 창 위 끝 = 버튼(48px) 아래 끝 + offset = 헤더 아래 끝 + 12px
  it('헤더 창(돋보기 · 알림 · 계정)은 헤더에서 12px 떨어지는 offset과 header-pop 전환을 쓴다', async () => {
    const menus = () =>
      wrapper
        .findAllComponents({ name: 'VMenu' })
        .map((menu) => [menu.props('offset'), menu.props('transition')])

    await mountApp({ width: 1920 })
    expect(menus()).toEqual(Array(3).fill([32, 'header-pop']))

    await setWidth(360)
    await flushPromises()
    expect(menus()).toEqual(Array(2).fill([24.5, 'header-pop']))
  })
})
