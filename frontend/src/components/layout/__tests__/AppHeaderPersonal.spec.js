// FR-USER-07.11 개인 회원 메뉴 이름: 헤더 글자 메뉴 · 계정 메뉴 역할 · 받기 전 자리 잡기
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { refresh } from '@/api/auth'
import App from '@/App.vue'
import { requireAuth, waitForAuthRestore } from '@/router'
import { useAuthStore } from '@/stores/auth'
import { headerRoutes } from './headerTestUtils'

vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '홍길동',
}

let wrapper
// 로그인 복구까지 끝낸 앱. 회원 종류 조회(startMemberTypeSync)는 main.js에서만 켜므로 여기서는 memberType을 직접 넣는다.
async function mountApp(memberType) {
  window.innerWidth = 1280
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
  const pinia = createPinia()
  setActivePinia(pinia)
  vi.mocked(refresh).mockResolvedValue({ accessToken: 'tok', member })
  const history = createMemoryHistory()
  history.replace('/')
  const router = createRouter({ history, routes: headerRoutes() })
  router.beforeEach(waitForAuthRestore)
  router.beforeEach(requireAuth)
  wrapper = mount(App, { global: { plugins: [pinia, router] }, attachTo: document.body })
  await flushPromises()
  await router.isReady()
  useAuthStore().memberType = memberType
  await flushPromises()
}

const menu = (to) => wrapper.find(`header nav a[href="${to}"]`)

beforeEach(() => {
  // jsdom에는 visualViewport가 없다. 계정 메뉴(v-menu)가 열릴 때 위치를 계산하며 쓴다 (AppHeaderAccount.spec.js와 같다).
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

describe('AppHeader 개인 회원 메뉴 이름 (FR-USER-07.11)', () => {
  it('[1][3] 개인 회원 PC: 글자 메뉴 「내 조건」(/company), 하위 패널 첫 항목 「내 프로필」, 계정 메뉴 역할 「개인 회원」', async () => {
    await mountApp('PERSONAL')

    expect(menu('/company').text()).toBe('내 조건')
    expect(wrapper.find('header').text()).not.toContain('우리 회사')
    await wrapper.find('header button[aria-label="내 조건 하위 메뉴"]').trigger('click')
    await flushPromises()
    const col = document.body.querySelector('[data-testid="header-panel-col-2"]')
    expect(col.querySelector('ul').getAttribute('aria-label')).toBe('내 조건')
    expect(col.querySelector('a').textContent.trim()).toBe('내 프로필')

    await wrapper.find('header button[aria-label="내 계정"]').trigger('click')
    await flushPromises()
    expect(document.body.querySelector('.v-overlay--active').textContent).toContain(
      '홍길동 · 개인 회원',
    )
  })

  it('[2] 회원 종류를 받기 전: 「우리 회사」 자리만 잡고 글자는 가린다(pending 표시), 기업으로 받으면 그대로 보인다', async () => {
    await mountApp(null)

    const label = () => menu('/company').find('span.app-header__name--pending')
    expect(label().exists()).toBe(true)
    expect(menu('/company').text()).toBe('우리 회사')

    useAuthStore().memberType = 'COMPANY'
    await flushPromises()
    expect(label().exists()).toBe(false)
    expect(menu('/company').text()).toBe('우리 회사')
  })

  // FR-BID-01.44 1: 칸 제목 대신 남긴 목록 이름도 받기 전에는 확정하지 않는다
  it('[2] 회원 종류를 받기 전: 펼친 패널 「우리 회사」 칸 목록에 이름이 없고, 기업으로 받으면 「우리 회사」다', async () => {
    await mountApp(null)
    await wrapper.find('header button[aria-label="우리 회사 하위 메뉴"]').trigger('click')
    await flushPromises()
    const list = () => document.body.querySelector('[data-testid="header-panel-col-2"] ul')
    expect(list().hasAttribute('aria-label')).toBe(false)

    useAuthStore().memberType = 'COMPANY'
    await flushPromises()
    expect(list().getAttribute('aria-label')).toBe('우리 회사')
  })
})
