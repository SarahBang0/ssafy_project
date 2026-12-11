import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { naverLink, naverLogin, naverSignup } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import { goExternal } from '@/utils/browserNav'
import { GOOGLE_AUTH_STORAGE_KEY } from '@/utils/googleAuth'
import { NAVER_AUTH_STORAGE_KEY } from '@/utils/naverAuth'
import NaverCallbackView from '@/views/NaverCallbackView.vue'

// FR-USER-10.18 체크리스트 2 ~ 7: 공용 돌아오는 화면(OAuthCallback)에 네이버 설정값을 넘긴 화면.
// 구글(GoogleCallbackView.spec.js)과 다른 점만 확인한다. 서버 응답은 가짜 값이다.
vi.mock('@/api/auth')
vi.mock('@/utils/browserNav')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '한빛(주)',
  admin: false,
}
const loggedIn = { accessToken: 'tok', member }
const apiError = (code, status) => new ApiError({ code, message: '서버 메시지', status })

let wrapper
let router

function save(value = { state: 'S1', redirect: null }) {
  sessionStorage.setItem(NAVER_AUTH_STORAGE_KEY, JSON.stringify(value))
}

async function open(query = '?code=C1&state=S1') {
  const page = { render: () => null }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: page },
      { path: '/login', component: page },
      { path: '/company', component: page },
      { path: '/auth/naver/callback', component: NaverCallbackView },
      { path: '/:pathMatch(.*)*', component: page },
    ],
  })
  await router.push(`/auth/naver/callback${query}`)
  await router.isReady()
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const route = () => router.currentRoute.value
const button = (label) => wrapper.findAll('button').find((b) => b.text() === label)
const input = (id) => wrapper.find(`#${id}`)
async function submit(label) {
  await button(label).trigger('submit')
  await flushPromises()
}

describe('FR-USER-10.18 네이버 로그인 돌아오는 화면', () => {
  beforeEach(() => {
    sessionStorage.clear()
    for (const fn of [naverLogin, naverSignup, naverLink]) vi.mocked(fn).mockReset()
    vi.mocked(goExternal).mockReset()
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', 'google-id')
    vi.stubEnv('VITE_NAVER_CLIENT_ID', 'naver-id')
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
    sessionStorage.clear()
    vi.unstubAllEnvs()
  })

  describe('[2] 서버를 부르지 않고 로그인 화면으로', () => {
    it('저장 값이 없으면 naver=failed', async () => {
      await open()
      expect(naverLogin).not.toHaveBeenCalled()
      expect(route().path).toBe('/login')
      expect(route().query).toEqual({ naver: 'failed' })
    })

    it('state가 다르면 naver=failed, 저장 값은 지워진다', async () => {
      save({ state: 'S1', redirect: '/me' })
      await open('?code=C1&state=OTHER')
      expect(naverLogin).not.toHaveBeenCalled()
      expect(route().query).toEqual({ naver: 'failed', redirect: '/me' })
      expect(sessionStorage.getItem(NAVER_AUTH_STORAGE_KEY)).toBeNull()
    })

    it('code가 없으면 naver=failed', async () => {
      save()
      await open('?state=S1')
      expect(naverLogin).not.toHaveBeenCalled()
      expect(route().query.naver).toBe('failed')
    })

    it('error=access_denied면 naver=canceled, 저장 redirect는 이어 준다', async () => {
      save({ state: 'S1', redirect: '/bids/R26BK01736987' })
      await open('?error=access_denied&state=S1')
      expect(naverLogin).not.toHaveBeenCalled()
      expect(route().query).toEqual({ naver: 'canceled', redirect: '/bids/R26BK01736987' })
    })

    it('그 밖의 error는 naver=failed', async () => {
      save()
      await open('?error=server_error&state=S1')
      expect(route().query.naver).toBe('failed')
    })
  })

  it('[3] state(- · _ 포함)가 맞으면 주소에서 code를 지우고 { code, state }로 한 번만 부른다', async () => {
    const state = 'Ab-9_xYz-0_Q'
    save({ state, redirect: null })
    let urlAtCall
    vi.mocked(naverLogin).mockImplementation(async () => {
      urlAtCall = route().fullPath
      return { status: 'WITHDRAWN', rejoinableOn: '2027-01-02' }
    })
    await open(`?code=C1&state=${state}`)
    expect(naverLogin).toHaveBeenCalledTimes(1)
    expect(naverLogin).toHaveBeenCalledWith({ code: 'C1', state })
    expect(urlAtCall).toBe('/auth/naver/callback')
    expect(sessionStorage.getItem(NAVER_AUTH_STORAGE_KEY)).toBeNull()
  })

  it.each([
    ['/bids/R26BK01736987', '/bids/R26BK01736987'],
    [null, '/'],
  ])('[4] LOGGED_IN: 저장 redirect %j → 스토어 저장 후 %s', async (redirect, expected) => {
    save({ state: 'S1', redirect })
    vi.mocked(naverLogin).mockResolvedValue({ status: 'LOGGED_IN', ...loggedIn })
    await open()
    expect(useAuthStore().accessToken).toBe('tok')
    expect(route().fullPath).toBe(expected)
  })

  describe('[5] 가입 · 잇기', () => {
    it('SIGNUP_REQUIRED → 가입 제출이 naverSignup({ ticket, name, companyName })', async () => {
      save({ state: 'S1', redirect: '/me' })
      vi.mocked(naverLogin).mockResolvedValue({
        status: 'SIGNUP_REQUIRED',
        ticket: 'T-signup',
        email: 'new@naver.com',
        name: '김네이버',
      })
      vi.mocked(naverSignup).mockResolvedValue(loggedIn)
      await open()
      expect(wrapper.get('[data-testid="naver-email"]').text()).toContain('new@naver.com')
      expect(input('naver-signup-name').element.value).toBe('김네이버')
      await input('naver-signup-company').setValue('한빛')
      await submit('가입하기')
      expect(naverSignup).toHaveBeenCalledWith({
        ticket: 'T-signup',
        name: '김네이버',
        companyName: '한빛',
      })
      expect(route().fullPath).toBe('/company?from=signup')
    })

    it('PASSWORD_REQUIRED → 네이버 문구, 잇기가 naverLink({ ticket, password })', async () => {
      save({ state: 'S1', redirect: '/plans' })
      vi.mocked(naverLogin).mockResolvedValue({
        status: 'PASSWORD_REQUIRED',
        ticket: 'T-link',
        email: 'a@b.com',
      })
      vi.mocked(naverLink).mockResolvedValue(loggedIn)
      await open()
      expect(wrapper.text()).toContain(
        '이미 가입한 이메일입니다. 비밀번호를 한 번 입력하면 네이버 로그인과 연결됩니다',
      )
      await input('naver-link-password').setValue('pw1234abcd')
      await submit('연결하고 로그인')
      expect(naverLink).toHaveBeenCalledWith({ ticket: 'T-link', password: 'pw1234abcd' })
      expect(route().fullPath).toBe('/plans')
    })
  })

  describe('[6] 오류 문구', () => {
    it.each([
      ['NAVER_AUTH_FAILED', 400, '네이버 로그인에 실패했습니다. 다시 시도해 주십시오'],
      [
        'NAVER_EMAIL_NOT_PROVIDED',
        400,
        '네이버 계정의 이메일을 받지 못했습니다. 이메일 제공에 동의해 주십시오',
      ],
      ['NAVER_ACCOUNT_CONFLICT', 409, '이미 다른 네이버 계정이 연결된 회원입니다'],
      ['NAVER_UNAVAILABLE', 503, '네이버에 연결하지 못했습니다. 잠시 후 다시 시도해 주십시오'],
    ])('%s → %s, 「네이버로 다시 시도」 버튼', async (code, status, message) => {
      save()
      vi.mocked(naverLogin).mockRejectedValue(apiError(code, status))
      await open()
      expect(wrapper.get('[data-testid="naver-error"]').text()).toBe(message)
      expect(wrapper.get('[data-testid="naver-login-button"]').text()).toBe('네이버로 다시 시도')
      expect(route().path).toBe('/auth/naver/callback')
    })
  })

  describe('[7] OTHER_PROVIDER GOOGLE', () => {
    const otherGoogle = { status: 'OTHER_PROVIDER', provider: 'GOOGLE' }

    it('제목 · 본문 · 「Google로 계속하기」 버튼, 누르면 두었던 redirect로 구글 시작', async () => {
      save({ state: 'S1', redirect: '/bids/R26BK01736987' })
      vi.mocked(naverLogin).mockResolvedValue(otherGoogle)
      await open()
      expect(wrapper.get('h1').text()).toBe('구글로 가입한 계정입니다')
      expect(wrapper.text()).toContain('구글로 로그인해 주십시오')
      expect(wrapper.find('[role="alert"]').exists()).toBe(false)
      await button('Google로 계속하기').trigger('click')
      expect(goExternal).toHaveBeenCalledTimes(1)
      expect(JSON.parse(sessionStorage.getItem(GOOGLE_AUTH_STORAGE_KEY)).redirect).toBe(
        '/bids/R26BK01736987',
      )
    })

    it('구글 클라이언트 ID가 없으면 버튼 없이 문구만', async () => {
      vi.stubEnv('VITE_GOOGLE_CLIENT_ID', '')
      save()
      vi.mocked(naverLogin).mockResolvedValue(otherGoogle)
      await open()
      expect(wrapper.get('h1').text()).toBe('구글로 가입한 계정입니다')
      expect(wrapper.text()).toContain('구글로 로그인해 주십시오')
      expect(button('Google로 계속하기')).toBeUndefined()
      expect(wrapper.find('[data-testid="google-login"]').exists()).toBe(false)
    })
  })
})
