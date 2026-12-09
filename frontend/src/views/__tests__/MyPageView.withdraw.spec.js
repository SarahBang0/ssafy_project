// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { logout } from '@/api/auth'
import { getMe, withdraw } from '@/api/members'
import { useAuthStore } from '@/stores/auth'
import MyPageView from '@/views/MyPageView.vue'

vi.mock('@/api/members')
vi.mock('@/api/auth')

const ME = {
  id: 1,
  name: '홍길동',
  email: 'hong@example.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

let wrapper
const mountView = () => {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/', component: { render: () => null } }],
  })
  wrapper = mount(MyPageView, {
    attachTo: document.body,
    global: { plugins: [router], stubs: { transition: false } },
  })
  return wrapper
}
const button = (w, text) => w.findAll('button').find((b) => b.text() === text)
const dialog = () => document.body.querySelector('[role="dialog"]')
const dialogButton = (text) =>
  [...dialog().querySelectorAll('button')].find((b) => b.textContent.trim() === text)

async function openAndSubmit(w, password = 'secret12') {
  await button(w, '탈퇴하기').trigger('click')
  await vi.waitFor(() => expect(document.body.querySelector('#withdraw-password')).not.toBeNull())
  const input = document.body.querySelector('#withdraw-password')
  input.value = password
  input.dispatchEvent(new Event('input', { bubbles: true }))
  await flushPromises()
  dialogButton('탈퇴').click()
  await flushPromises()
}

describe('MyPageView 회원 탈퇴 카드 (FR-USER-05.11)', () => {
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
    vi.mocked(getMe).mockReset().mockResolvedValue(ME)
    vi.mocked(withdraw).mockReset().mockResolvedValue(null)
    vi.mocked(logout).mockReset().mockResolvedValue(null)
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    vi.unstubAllGlobals()
  })

  it('[1] 「회원 탈퇴」 자리에 카드가 붙어 안내와 「탈퇴하기」가 있고, 누르기 전에는 요청이 없다', async () => {
    const w = mountView()
    await flushPromises()

    const card = w.find('[data-testid="mypage-card-withdraw"]')
    expect(card.find('h2').text()).toBe('회원 탈퇴')
    expect(card.text()).toContain('탈퇴하면 이 계정으로 다시 로그인할 수 없습니다')
    expect(button(w, '탈퇴하기')).toBeTruthy()
    expect(withdraw).not.toHaveBeenCalled()
  })

  it('[5] 탈퇴 요청 중에는 창만 막히고 내 정보·비밀번호 변경 카드는 막히지 않는다', async () => {
    vi.mocked(withdraw).mockReturnValue(new Promise(() => {}))
    const w = mountView()
    await flushPromises()

    await openAndSubmit(w)

    expect(document.body.querySelector('#withdraw-password').hasAttribute('readonly')).toBe(true)
    expect(button(w, '정보 수정').attributes('disabled')).toBeUndefined()
    expect(w.find('#password-current').attributes('readonly')).toBeUndefined()
    expect(
      w.find('[data-testid="mypage-card-password"] button[type="submit"]').attributes('disabled'),
    ).toBeUndefined()
    await button(w, '정보 수정').trigger('click')
    expect(w.find('#my-info-name').attributes('readonly')).toBeUndefined()
  })

  it('[8] 성공해 스토어 member가 null이 되어도 화면은 깨지지 않고 getMe를 다시 부르지 않으며 logout API도 안 부른다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: ME })
    const w = mountView()
    await flushPromises()

    await openAndSubmit(w)

    expect(auth.member).toBeNull()
    expect(auth.isLoggedIn).toBe(false)
    expect(w.find('h1').text()).toBe('내 정보')
    expect(w.findAll('h2').map((h) => h.text())).toEqual(['내 정보', '비밀번호 변경', '회원 탈퇴'])
    // 내 정보 카드의 값은 응답에서 온 화면 값이라 그대로다
    expect(w.find('[data-testid="mypage-card-profile"]').text()).toContain('홍길동')
    expect(getMe).toHaveBeenCalledTimes(1)
    expect(logout).not.toHaveBeenCalled()
    expect(dialogButton('홈으로')).toBeTruthy()
  })
})
