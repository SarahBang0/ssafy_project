// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import App from '@/App.vue'
import { logout, refresh } from '@/api/auth'
import { getMe, withdraw } from '@/api/members'
import router from '@/router'

vi.mock('@/api/auth')
vi.mock('@/api/members')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

let wrapper
const dialog = () => document.body.querySelector('[role="dialog"]')
const dialogButton = (text) =>
  [...dialog().querySelectorAll('button')].find((b) => b.textContent.trim() === text)
const header = () => wrapper.find('header')

describe('탈퇴 뒤 홈 이동 (FR-USER-05.11, 실제 라우터)', () => {
  beforeEach(() => {
    // jsdom에는 visualViewport가 없다. v-dialog가 열릴 때 위치를 계산하며 쓰므로 빈 구현으로 채운다.
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener() {},
      removeEventListener() {},
    })
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })
    vi.mocked(getMe).mockResolvedValue(member)
    vi.mocked(withdraw).mockReset().mockResolvedValue(null)
    vi.mocked(logout).mockReset().mockResolvedValue(null)
  })
  afterEach(async () => {
    wrapper?.unmount()
    wrapper = undefined
    vi.unstubAllGlobals()
    await router.replace('/')
  })

  async function withdrawOnMyPage() {
    await router.push('/me/account')
    wrapper = mount(App, {
      attachTo: document.body,
      global: { plugins: [router], stubs: { transition: false } },
    })
    await flushPromises()
    await wrapper
      .findAll('button')
      .find((b) => b.text() === '탈퇴하기')
      .trigger('click')
    await vi.waitFor(() => expect(document.body.querySelector('#withdraw-password')).not.toBeNull())
    const input = document.body.querySelector('#withdraw-password')
    input.value = 'secret12'
    input.dispatchEvent(new Event('input', { bubbles: true }))
    await flushPromises()
    dialogButton('탈퇴').click()
    await flushPromises()
  }

  it('[9] 성공하면 라우터 가드가 /login으로 보내지 않아 /me/account에서 완료 창이 그대로 보이고, 헤더는 이미 비로그인이다', async () => {
    await withdrawOnMyPage()

    expect(router.currentRoute.value.path).toBe('/me/account')
    expect(dialog().textContent).toContain('탈퇴했습니다')
    expect(dialogButton('홈으로')).toBeTruthy()
    expect(header().find('a[href="/login"]').exists()).toBe(true)
    expect(header().find('a[href="/signup"]').exists()).toBe(true)
    expect(header().text()).not.toContain('내 메뉴')
    expect(logout).not.toHaveBeenCalled()
  })

  it('[9] 「홈으로」를 누르면 /로 가고 헤더는 비로그인(로그인·회원가입)이다', async () => {
    await withdrawOnMyPage()

    dialogButton('홈으로').click()
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/'))
    await flushPromises()

    expect(header().find('a[href="/login"]').exists()).toBe(true)
    expect(header().find('a[href="/signup"]').exists()).toBe(true)
    expect(header().text()).not.toContain('내 메뉴')
    expect(logout).not.toHaveBeenCalled()
  })
})
