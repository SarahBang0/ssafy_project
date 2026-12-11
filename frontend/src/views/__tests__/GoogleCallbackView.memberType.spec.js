import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { googleLogin, googleSignup, naverLogin } from '@/api/auth'
import { GOOGLE_AUTH_STORAGE_KEY } from '@/utils/googleAuth'
import { NAVER_AUTH_STORAGE_KEY } from '@/utils/naverAuth'
import {
  COMPANY_OR_CODE_MESSAGE,
  INVITE_CODE_EMPTY_MESSAGE,
  INVITE_CODE_INVALID_MESSAGE,
  SERVER_COMPANY_OR_CODE_MESSAGE,
  TRADE_NAME_MESSAGE,
} from '@/utils/signupRules'
import GoogleCallbackView from '@/views/GoogleCallbackView.vue'
import NaverCallbackView from '@/views/NaverCallbackView.vue'

// FR-USER-07.14: 구글 돌아오는 화면 가입 단계의 세 갈래 (이메일 가입 07.12 · 07.13과 같은 칸 · 문구 · 검사).
vi.mock('@/api/auth')

const member = { id: 1, name: '홍길동', email: 'a@b.com', role: 'OWNER', companyId: 10 }
const loggedIn = { accessToken: 'tok', member }
const apiError = (code, status, message = '서버 메시지') => new ApiError({ code, message, status })

let wrapper
let router

async function open(view = GoogleCallbackView, provider = 'google') {
  const page = { render: () => null }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: page },
      { path: '/login', component: page },
      { path: '/company', component: page },
      { path: `/auth/${provider}/callback`, component: view },
      { path: '/:pathMatch(.*)*', component: page },
    ],
  })
  await router.push(`/auth/${provider}/callback?code=C1&state=S1`)
  await router.isReady()
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const route = () => router.currentRoute.value
const input = (id) => wrapper.find(`#${id}`)
const tab = (key) => wrapper.find(`[data-tab="${key}"]`)
async function type(id, value) {
  await input(id).setValue(value)
}
async function pick(key) {
  await tab(key).trigger('click')
  await flushPromises()
}
async function submit() {
  await wrapper
    .findAll('button')
    .find((b) => b.text() === '가입하기')
    .trigger('submit')
  await flushPromises()
}

describe('FR-USER-07.14 구글 가입 세 갈래', () => {
  beforeEach(() => {
    sessionStorage.clear()
    for (const fn of [googleLogin, googleSignup, naverLogin]) vi.mocked(fn).mockReset()
    sessionStorage.setItem(
      GOOGLE_AUTH_STORAGE_KEY,
      JSON.stringify({ state: 'S1', nonce: 'N1', redirect: null }),
    )
    vi.mocked(googleLogin).mockResolvedValue({
      status: 'SIGNUP_REQUIRED',
      ticket: 'T-signup',
      email: 'new@gmail.com',
      name: '김구글',
    })
    vi.mocked(googleSignup).mockResolvedValue(loggedIn)
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', 'test-client.apps.googleusercontent.com')
    vi.stubEnv('VITE_NAVER_CLIENT_ID', 'naver-id')
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
    sessionStorage.clear()
    vi.unstubAllEnvs()
  })

  it('[1] 탭은 개인 · 기업 대표 · 초대 코드 세 개이고 처음은 기업 대표 (회사명 칸, 부제)', async () => {
    await open()
    const tabs = wrapper.findAll('[role="tab"]')
    expect(tabs.map((t) => t.text())).toEqual(['개인', '기업 대표', '초대 코드'])
    expect(tab('owner').attributes('aria-selected')).toBe('true')
    expect(wrapper.get('[role="tablist"]').attributes('aria-label')).toBe('가입 방법')
    expect(input('google-signup-company').exists()).toBe(true)
    expect(wrapper.text()).toContain('구글 계정으로 새 회사를 등록하고 대표로 가입합니다')
  })

  it('[2] 기업 대표는 지금 그대로 { ticket, name, companyName }만 보내고 /company?from=signup', async () => {
    await open()
    await type('google-signup-company', '한빛')
    await submit()
    expect(googleSignup).toHaveBeenCalledWith({
      ticket: 'T-signup',
      name: '김구글',
      companyName: '한빛',
    })
    expect(route().fullPath).toBe('/company?from=signup')
  })

  it('[3] 초대 코드는 코드 칸 · 부제, 본문 memberType COMPANY + 앞뒤 공백 뺀 코드, /company로 간다', async () => {
    await open()
    await pick('invite')
    expect(wrapper.text()).toContain('구글 계정으로 초대받은 회사에 구성원으로 가입합니다')
    expect(input('google-signup-company').exists()).toBe(false)
    const field = wrapper.get('#google-signup-invite-code')
    expect(field.attributes('placeholder')).toBe('대표에게 받은 8자리 코드')
    expect(field.attributes('autocomplete')).toBe('off')
    expect(field.attributes('autocapitalize')).toBe('characters')
    expect(field.attributes('spellcheck')).toBe('false')
    await type('google-signup-invite-code', ' k7mx4qpa ')
    await submit()
    expect(googleSignup).toHaveBeenCalledWith({
      ticket: 'T-signup',
      name: '김구글',
      memberType: 'COMPANY',
      inviteCode: 'k7mx4qpa',
    })
    expect(route().fullPath).toBe('/company')
  })

  it.each(['', '   '])('[4] 초대 코드 %j는 서버를 부르지 않고 칸 문구', async (code) => {
    await open()
    await pick('invite')
    await type('google-signup-invite-code', code)
    await submit()
    expect(googleSignup).not.toHaveBeenCalled()
    expect(wrapper.get('#google-signup-invite-code-error').text()).toBe(INVITE_CODE_EMPTY_MESSAGE)
  })

  it.each([
    ['', { ticket: 'T-signup', name: '김구글', memberType: 'PERSONAL' }],
    ['   ', { ticket: 'T-signup', name: '김구글', memberType: 'PERSONAL' }],
    [
      ' ○○디자인 ',
      { ticket: 'T-signup', name: '김구글', memberType: 'PERSONAL', companyName: '○○디자인' },
    ],
  ])('[5] 개인 상호 %j → 본문 %j, /company?from=signup', async (trade, body) => {
    await open()
    await pick('personal')
    expect(wrapper.text()).toContain('구글 계정으로 회사 없이 개인 회원으로 가입합니다')
    expect(wrapper.get('#google-signup-trade-name-help').text()).toBe(
      '비워 두면 이름이 게시판 글쓴이로 보입니다',
    )
    await type('google-signup-trade-name', trade)
    await submit()
    expect(googleSignup).toHaveBeenCalledWith(body)
    expect(route().fullPath).toBe('/company?from=signup')
  })

  it('[6] 상호 100자는 통과해 서버로 간다', async () => {
    await open()
    await pick('personal')
    await type('google-signup-trade-name', 'a'.repeat(100))
    await submit()
    expect(googleSignup).toHaveBeenCalledTimes(1)
  })

  it('[6] 상호 101자는 서버를 부르지 않고 상호 칸 문구', async () => {
    await open()
    await pick('personal')
    await type('google-signup-trade-name', 'a'.repeat(101))
    await submit()
    expect(googleSignup).not.toHaveBeenCalled()
    expect(wrapper.get('#google-signup-trade-name-help').text()).toBe(TRADE_NAME_MESSAGE)
  })

  describe('[7] 서버 400', () => {
    it('INVITE_CODE_INVALID → 초대 코드 칸 문구', async () => {
      vi.mocked(googleSignup).mockRejectedValue(apiError('INVITE_CODE_INVALID', 400))
      await open()
      await pick('invite')
      await type('google-signup-invite-code', 'ZZZZZZZZ')
      await submit()
      expect(wrapper.get('#google-signup-invite-code-error').text()).toBe(
        INVITE_CODE_INVALID_MESSAGE,
      )
    })

    it('회사명 · 초대 코드 조합 메시지 → 기업 대표 갈래는 회사명 칸 문구', async () => {
      vi.mocked(googleSignup).mockRejectedValue(
        apiError('INVALID_INPUT', 400, SERVER_COMPANY_OR_CODE_MESSAGE),
      )
      await open()
      await type('google-signup-company', '한빛')
      await submit()
      expect(wrapper.get('#google-signup-company-error').text()).toBe(COMPANY_OR_CODE_MESSAGE)
    })

    it('개인 갈래에서 서버 회사명 길이 메시지 → 상호 칸 문구', async () => {
      vi.mocked(googleSignup).mockRejectedValue(
        apiError('INVALID_INPUT', 400, '회사명은 1~100자로 입력해 주세요'),
      )
      await open()
      await pick('personal')
      await type('google-signup-trade-name', '○○디자인')
      await submit()
      expect(wrapper.get('#google-signup-trade-name-help').text()).toBe(TRADE_NAME_MESSAGE)
      expect(wrapper.find('#google-signup-company-error').exists()).toBe(false)
    })
  })

  it('[8] 확인표 오류는 초대 코드 갈래에서도 칸 오류보다 먼저 오류 화면으로', async () => {
    vi.mocked(googleSignup).mockRejectedValue(apiError('INVALID_GOOGLE_TICKET', 400))
    await open()
    await pick('invite')
    await type('google-signup-invite-code', 'ZZZZZZZZ')
    await submit()
    expect(wrapper.get('[data-testid="google-error"]').text()).toBe(
      '시간이 지났습니다. 구글 로그인을 다시 해 주십시오',
    )
    expect(wrapper.find('#google-signup-invite-code-error').exists()).toBe(false)
  })

  it('[9] 탭을 바꾸면 값은 각자 남고 마지막 칸 오류는 지워진다', async () => {
    await open()
    await type('google-signup-company', '한빛')
    await pick('invite')
    await submit()
    expect(wrapper.find('#google-signup-invite-code-error').exists()).toBe(true)
    await pick('owner')
    expect(input('google-signup-company').element.value).toBe('한빛')
    await pick('invite')
    expect(wrapper.find('#google-signup-invite-code-error').exists()).toBe(false)
  })

  it('[10] 네이버 돌아오는 화면에는 탭이 없고 회사명 칸 그대로다 (설정값 없음)', async () => {
    sessionStorage.setItem(NAVER_AUTH_STORAGE_KEY, JSON.stringify({ state: 'S1', redirect: null }))
    vi.mocked(naverLogin).mockResolvedValue({
      status: 'SIGNUP_REQUIRED',
      ticket: 'T-n',
      email: 'new@naver.com',
      name: '김네이버',
    })
    await open(NaverCallbackView, 'naver')
    expect(wrapper.find('[role="tablist"]').exists()).toBe(false)
    expect(input('naver-signup-company').exists()).toBe(true)
    expect(wrapper.text()).toContain('네이버 계정으로 새 회사를 등록하고 대표로 가입합니다')
  })
})
