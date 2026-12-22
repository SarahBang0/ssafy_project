import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getMe, updateName, withdraw, withdrawWithEmail } from '@/api/members'
import { useAuthStore } from '@/stores/auth'
import MyPageView from '@/views/MyPageView.vue'

// FR-USER-10.9 수용 기준 1~4 (USER.md FR-USER-10 프론트 정한 것 11 · 12번).
// 내 정보 응답의 hasPassword는 서버 10.5(develop에 있음) 모양의 가짜 값이다.
vi.mock('@/api/members')
vi.mock('@/api/auth')

const ME = {
  id: 1,
  name: '김구글',
  email: 'google@gmail.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '한빛(주)',
  hasPassword: false,
}

let wrapper
function mountView() {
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
const passwordCard = () => wrapper.find('[data-testid="mypage-card-password"]')
const button = (text) => wrapper.findAll('button').find((b) => b.text() === text)
const dialog = () => document.body.querySelector('[role="dialog"]')
const dialogButton = (text) =>
  [...dialog().querySelectorAll('button')].find((b) => b.textContent.trim() === text)

async function openDialog() {
  await button('탈퇴하기').trigger('click')
  await vi.waitFor(() => expect(dialog()).not.toBeNull())
  await flushPromises()
}
async function typeEmailAndSubmit(value) {
  const input = document.body.querySelector('#withdraw-email')
  input.value = value
  input.dispatchEvent(new Event('input', { bubbles: true }))
  await flushPromises()
  dialogButton('탈퇴').click()
  await flushPromises()
}

describe('FR-USER-10.9 비밀번호 없는 회원의 내 정보 화면', () => {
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
    vi.mocked(getMe).mockReset().mockResolvedValue(ME)
    vi.mocked(withdraw).mockReset()
    vi.mocked(withdrawWithEmail).mockReset().mockResolvedValue('2027-01-08')
    vi.mocked(updateName).mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  describe('[1] 비밀번호 변경 카드', () => {
    it('hasPassword false → 없다', async () => {
      mountView()
      await flushPromises()
      expect(passwordCard().exists()).toBe(false)
    })

    it.each([
      ['true', { ...ME, hasPassword: true }],
      ['키 없음', { ...ME, hasPassword: undefined }],
    ])('hasPassword %s → 있다', async (_, me) => {
      vi.mocked(getMe).mockResolvedValue(me)
      mountView()
      await flushPromises()
      expect(passwordCard().exists()).toBe(true)
    })

    it('불러오는 중 · 실패 → 있다', async () => {
      vi.mocked(getMe).mockReturnValue(new Promise(() => {}))
      mountView()
      await flushPromises()
      expect(passwordCard().exists()).toBe(true)
      wrapper.unmount()
      vi.mocked(getMe).mockRejectedValue(
        new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }),
      )
      mountView()
      await flushPromises()
      expect(passwordCard().exists()).toBe(true)
    })
  })

  it('[2] 이름을 고친 뒤에도(응답에 hasPassword 없음) 비밀번호 변경 카드는 숨긴 채다', async () => {
    const { hasPassword: _omit, ...saved } = { ...ME, name: '김철수' }
    vi.mocked(updateName).mockResolvedValue(saved)
    mountView()
    await flushPromises()
    await button('정보 수정').trigger('click')
    await wrapper.find('#my-info-name').setValue('김철수')
    await button('저장').trigger('click')
    await flushPromises()
    expect(updateName).toHaveBeenCalledWith('김철수')
    expect(wrapper.find('[data-testid="my-info-row-name"] dd').text()).toBe('김철수')
    expect(passwordCard().exists()).toBe(false)
  })

  describe('[3] 탈퇴 창의 이메일 칸', () => {
    it('비밀번호 칸 없이 이메일 칸 + 안내', async () => {
      mountView()
      await flushPromises()
      await openDialog()
      expect(document.body.querySelector('#withdraw-password')).toBeNull()
      const label = document.body.querySelector('label[for="withdraw-email"]')
      expect(label.textContent.trim()).toBe('이메일')
      expect(document.body.querySelector('#withdraw-email-message').textContent.trim()).toBe(
        '확인을 위해 가입한 이메일을 입력해 주십시오',
      )
    })

    it('빈 값이면 서버를 부르지 않고 「이메일을 입력해 주십시오」', async () => {
      mountView()
      await flushPromises()
      await openDialog()
      await typeEmailAndSubmit('')
      expect(withdrawWithEmail).not.toHaveBeenCalled()
      expect(document.body.querySelector('#withdraw-email-message').textContent.trim()).toBe(
        '이메일을 입력해 주십시오',
      )
    })

    it('보내면 이메일을 가공하지 않고 withdrawWithEmail로, 성공은 지금 탈퇴와 같다', async () => {
      const auth = useAuthStore()
      auth.setLogin({ accessToken: 'tok', member: ME })
      mountView()
      await flushPromises()
      await openDialog()
      await typeEmailAndSubmit(' Google@Gmail.com ')
      expect(withdrawWithEmail).toHaveBeenCalledWith(' Google@Gmail.com ')
      expect(withdraw).not.toHaveBeenCalled()
      expect(auth.accessToken).toBeNull()
      expect(dialog().textContent).toContain('탈퇴했습니다')
      // FR-MYPAGE-01.29: 안내 문구가 짧아졌다
      expect(dialog().textContent).toContain('같은 이메일 재가입: 2027년 1월 8일부터')
    })
  })

  it('[4] EMAIL_MISMATCH → 「가입한 이메일과 다릅니다」, 칸을 비우고 초점', async () => {
    vi.mocked(withdrawWithEmail).mockRejectedValue(
      new ApiError({ code: 'EMAIL_MISMATCH', message: '가입한 이메일과 달라요', status: 400 }),
    )
    mountView()
    await flushPromises()
    await openDialog()
    await typeEmailAndSubmit('other@gmail.com')
    const input = document.body.querySelector('#withdraw-email')
    expect(document.body.querySelector('#withdraw-email-message').textContent.trim()).toBe(
      '가입한 이메일과 다릅니다',
    )
    expect(input.value).toBe('')
    expect(document.activeElement).toBe(input)
    expect(input.getAttribute('aria-invalid')).toBe('true')
  })
})
