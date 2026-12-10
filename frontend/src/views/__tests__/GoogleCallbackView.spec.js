import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { googleLink, googleLogin, googleSignup } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import { GOOGLE_AUTH_STORAGE_KEY } from '@/utils/googleAuth'
import GoogleCallbackView from '@/views/GoogleCallbackView.vue'

// FR-USER-10.8 수용 기준 1~7 (USER.md FR-USER-10 프론트 정한 것 6~9번).
// 서버 응답은 USER.md FR-USER-10.2~10.4 모양의 가짜 값이다 (서버는 develop에 있다).
vi.mock('@/api/auth')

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
const apiError = (code, status, message = '서버 메시지') => new ApiError({ code, message, status })

let wrapper
let router

function save(value = { state: 'S1', nonce: 'N1', redirect: null }) {
  sessionStorage.setItem(GOOGLE_AUTH_STORAGE_KEY, JSON.stringify(value))
}

async function open(query = '?code=C1&state=S1') {
  const page = { render: () => null }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: page },
      { path: '/login', component: page },
      { path: '/company', component: page },
      { path: '/auth/google/callback', component: GoogleCallbackView },
      { path: '/:pathMatch(.*)*', component: page },
    ],
  })
  await router.push(`/auth/google/callback${query}`)
  await router.isReady()
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const route = () => router.currentRoute.value
const button = (label) => wrapper.findAll('button').find((b) => b.text() === label)
const input = (id) => wrapper.find(`#${id}`)
async function type(id, value) {
  await input(id).setValue(value)
}
async function submit(label) {
  await button(label).trigger('submit')
  await flushPromises()
}

describe('FR-USER-10.8 구글 로그인 돌아오는 화면', () => {
  beforeEach(() => {
    sessionStorage.clear()
    for (const fn of [googleLogin, googleSignup, googleLink]) vi.mocked(fn).mockReset()
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', 'test-client.apps.googleusercontent.com')
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
    sessionStorage.clear()
    vi.unstubAllEnvs()
  })

  describe('[1] 서버를 부르지 않고 로그인 화면으로', () => {
    it('저장 값이 없으면 (새로고침 · 다른 탭) google=failed', async () => {
      await open()
      expect(googleLogin).not.toHaveBeenCalled()
      expect(route().path).toBe('/login')
      expect(route().query).toEqual({ google: 'failed' })
    })

    it('state가 다르면 google=failed, 저장 값은 지워진다', async () => {
      save()
      await open('?code=C1&state=OTHER')
      expect(googleLogin).not.toHaveBeenCalled()
      expect(route().query.google).toBe('failed')
      expect(sessionStorage.getItem(GOOGLE_AUTH_STORAGE_KEY)).toBeNull()
    })

    it('code가 없으면 google=failed', async () => {
      save()
      await open('?state=S1')
      expect(googleLogin).not.toHaveBeenCalled()
      expect(route().query.google).toBe('failed')
    })

    it('구글에서 취소(error=access_denied)면 google=canceled, 저장 redirect는 이어 준다', async () => {
      save({ state: 'S1', nonce: 'N1', redirect: '/bids/R26BK01736987' })
      await open('?error=access_denied&state=S1')
      expect(googleLogin).not.toHaveBeenCalled()
      expect(route().query).toEqual({ google: 'canceled', redirect: '/bids/R26BK01736987' })
    })

    it('그 밖의 error는 google=failed', async () => {
      save()
      await open('?error=server_error&state=S1')
      expect(route().query.google).toBe('failed')
    })
  })

  it('[2] 맞으면 주소에서 code를 지우고 code · nonce로 한 번만 부른다', async () => {
    save()
    let urlAtCall
    vi.mocked(googleLogin).mockImplementation(async () => {
      urlAtCall = route().fullPath
      return { status: 'WITHDRAWN', rejoinableOn: '2027-01-02' }
    })
    await open()
    expect(googleLogin).toHaveBeenCalledTimes(1)
    expect(googleLogin).toHaveBeenCalledWith({ code: 'C1', nonce: 'N1' })
    expect(urlAtCall).toBe('/auth/google/callback')
    expect(sessionStorage.getItem(GOOGLE_AUTH_STORAGE_KEY)).toBeNull()
  })

  it('불러오는 중에는 「구글 계정을 확인하는 중입니다」', async () => {
    save()
    vi.mocked(googleLogin).mockReturnValue(new Promise(() => {}))
    await open()
    expect(wrapper.get('[role="status"]').text()).toBe('구글 계정을 확인하는 중입니다')
  })

  describe('[3] LOGGED_IN', () => {
    it.each([
      ['/bids/R26BK01736987', '/bids/R26BK01736987'],
      [null, '/'],
    ])('저장 redirect %j → 스토어 저장 후 %s', async (redirect, expected) => {
      save({ state: 'S1', nonce: 'N1', redirect })
      vi.mocked(googleLogin).mockResolvedValue({ status: 'LOGGED_IN', ...loggedIn })
      await open()
      const auth = useAuthStore()
      expect(auth.accessToken).toBe('tok')
      expect(auth.member).toEqual(member)
      expect(route().fullPath).toBe(expected)
    })
  })

  describe('[4] SIGNUP_REQUIRED', () => {
    beforeEach(() => {
      save({ state: 'S1', nonce: 'N1', redirect: '/me' })
      vi.mocked(googleLogin).mockResolvedValue({
        status: 'SIGNUP_REQUIRED',
        ticket: 'T-signup',
        email: 'new@gmail.com',
        name: '김구글',
      })
    })

    it('이메일 글자 · 구글 이름이 채워진 이름 칸 · 빈 회사명 칸', async () => {
      await open()
      expect(wrapper.get('h1').text()).toBe('회원가입')
      expect(wrapper.get('[data-testid="google-email"]').text()).toContain('new@gmail.com')
      expect(input('google-signup-name').element.value).toBe('김구글')
      expect(input('google-signup-company').element.value).toBe('')
    })

    it('회사명이 비면 서버를 부르지 않고 칸 문구', async () => {
      await open()
      await submit('가입하기')
      expect(googleSignup).not.toHaveBeenCalled()
      expect(wrapper.find('#google-signup-company-error').text()).toBe(
        '회사명은 1~100자로 입력해 주세요',
      )
    })

    it('가입 성공 → 확인표 · 두 칸을 그대로 보내고 저장 후 /company?from=signup', async () => {
      vi.mocked(googleSignup).mockResolvedValue(loggedIn)
      await open()
      await type('google-signup-company', ' 한빛(주) ')
      await submit('가입하기')
      expect(googleSignup).toHaveBeenCalledWith({
        ticket: 'T-signup',
        name: '김구글',
        companyName: ' 한빛(주) ',
      })
      expect(useAuthStore().accessToken).toBe('tok')
      expect(route().fullPath).toBe('/company?from=signup')
    })

    it('400 INVALID_INPUT의 서버 문구가 이름 문구면 이름 칸에', async () => {
      vi.mocked(googleSignup).mockRejectedValue(
        apiError('INVALID_INPUT', 400, '이름은 1~50자로 입력해 주세요'),
      )
      await open()
      await type('google-signup-company', '한빛')
      await submit('가입하기')
      expect(wrapper.find('#google-signup-name-error').text()).toBe('이름은 1~50자로 입력해 주세요')
    })

    it.each([
      ['INVALID_GOOGLE_TICKET', 400, '시간이 지났습니다. 구글 로그인을 다시 해 주십시오'],
      ['EMAIL_ALREADY_EXISTS', 409, '이미 가입된 이메일입니다. 다시 구글 로그인을 해 주십시오'],
      ['GOOGLE_ACCOUNT_CONFLICT', 409, '이미 다른 구글 계정이 연결된 회원입니다'],
    ])('%s → 오류 화면 문구 + 「Google로 다시 시도」', async (code, status, message) => {
      vi.mocked(googleSignup).mockRejectedValue(apiError(code, status))
      await open()
      await type('google-signup-company', '한빛')
      await submit('가입하기')
      expect(wrapper.get('[data-testid="google-error"]').text()).toBe(message)
      expect(wrapper.get('[data-testid="google-login-button"]').text()).toBe('Google로 다시 시도')
      expect(wrapper.find('a[href="/login"]').text()).toBe('로그인 화면으로')
    })

    it('그 밖의 실패(500)는 폼 아래 「잠시 후 다시 시도해 주십시오」, 폼은 그대로', async () => {
      vi.mocked(googleSignup).mockRejectedValue(apiError('INTERNAL_ERROR', 500))
      await open()
      await type('google-signup-company', '한빛')
      await submit('가입하기')
      expect(wrapper.get('[role="alert"]').text()).toBe('잠시 후 다시 시도해 주십시오')
      expect(input('google-signup-name').exists()).toBe(true)
    })
  })

  describe('[5] PASSWORD_REQUIRED', () => {
    beforeEach(() => {
      save({ state: 'S1', nonce: 'N1', redirect: '/plans' })
      vi.mocked(googleLogin).mockResolvedValue({
        status: 'PASSWORD_REQUIRED',
        ticket: 'T-link',
        email: 'a@b.com',
      })
    })

    it('안내 · 이메일 · 비밀번호 칸. 빈 값이면 서버를 부르지 않는다', async () => {
      await open()
      expect(wrapper.text()).toContain(
        '이미 가입한 이메일입니다. 비밀번호를 한 번 입력하면 구글 로그인과 연결됩니다',
      )
      expect(wrapper.get('[data-testid="google-email"]').text()).toContain('a@b.com')
      await submit('연결하고 로그인')
      expect(googleLink).not.toHaveBeenCalled()
      expect(wrapper.find('#google-link-password-error').text()).toBe('비밀번호를 입력해 주십시오')
    })

    it('성공 → 확인표 · 비밀번호를 보내고 저장 redirect로', async () => {
      vi.mocked(googleLink).mockResolvedValue(loggedIn)
      await open()
      await type('google-link-password', 'pw1234abcd')
      await submit('연결하고 로그인')
      expect(googleLink).toHaveBeenCalledWith({ ticket: 'T-link', password: 'pw1234abcd' })
      expect(useAuthStore().accessToken).toBe('tok')
      expect(route().fullPath).toBe('/plans')
    })

    it('401 → 「비밀번호가 맞지 않습니다」, 칸을 비우고 같은 확인표로 다시 보낼 수 있다', async () => {
      vi.mocked(googleLink).mockRejectedValueOnce(apiError('INVALID_CREDENTIALS', 401))
      vi.mocked(googleLink).mockResolvedValueOnce(loggedIn)
      await open()
      await type('google-link-password', 'wrong1234')
      await submit('연결하고 로그인')
      expect(wrapper.find('#google-link-password-error').text()).toBe('비밀번호가 맞지 않습니다')
      expect(input('google-link-password').element.value).toBe('')
      await type('google-link-password', 'right1234')
      await submit('연결하고 로그인')
      expect(vi.mocked(googleLink).mock.calls[1][0]).toEqual({
        ticket: 'T-link',
        password: 'right1234',
      })
      expect(route().fullPath).toBe('/plans')
    })

    it('INVALID_GOOGLE_TICKET → 오류 화면', async () => {
      vi.mocked(googleLink).mockRejectedValue(apiError('INVALID_GOOGLE_TICKET', 400))
      await open()
      await type('google-link-password', 'pw1234abcd')
      await submit('연결하고 로그인')
      expect(wrapper.get('[data-testid="google-error"]').text()).toBe(
        '시간이 지났습니다. 구글 로그인을 다시 해 주십시오',
      )
    })
  })

  describe('[6] WITHDRAWN', () => {
    it.each([
      ['2027-01-02', '2027년 1월 2일부터 같은 이메일로 다시 가입할 수 있습니다'],
      [undefined, '탈퇴하고 30일 뒤부터 같은 이메일로 다시 가입할 수 있습니다'],
      ['깨진 값', '탈퇴하고 30일 뒤부터 같은 이메일로 다시 가입할 수 있습니다'],
    ])('rejoinableOn %j → %s', async (rejoinableOn, text) => {
      save()
      vi.mocked(googleLogin).mockResolvedValue({ status: 'WITHDRAWN', rejoinableOn })
      await open()
      expect(wrapper.get('h1').text()).toBe('탈퇴한 계정입니다')
      expect(wrapper.get('[data-testid="google-rejoin"]').text()).toBe(text)
      expect(useAuthStore().accessToken).toBeNull()
    })
  })

  describe('[7] 첫 요청 실패 문구 (서버 code로)', () => {
    it.each([
      ['GOOGLE_AUTH_FAILED', 400, '구글 로그인에 실패했습니다. 다시 시도해 주십시오'],
      ['INVALID_INPUT', 400, '구글 로그인에 실패했습니다. 다시 시도해 주십시오'],
      ['GOOGLE_EMAIL_NOT_VERIFIED', 400, '구글 계정의 이메일을 확인할 수 없습니다'],
      ['GOOGLE_ACCOUNT_CONFLICT', 409, '이미 다른 구글 계정이 연결된 회원입니다'],
      ['GOOGLE_UNAVAILABLE', 503, '구글에 연결하지 못했습니다. 잠시 후 다시 시도해 주십시오'],
      ['INTERNAL_ERROR', 500, '잠시 후 다시 시도해 주십시오'],
      ['NETWORK_ERROR', 0, '잠시 후 다시 시도해 주십시오'],
    ])('%s → %s', async (code, status, message) => {
      save()
      vi.mocked(googleLogin).mockRejectedValue(apiError(code, status))
      await open()
      expect(wrapper.get('[data-testid="google-error"]').text()).toBe(message)
      expect(route().path).toBe('/auth/google/callback')
    })

    it('알 수 없는 status도 「잠시 후 다시 시도해 주십시오」', async () => {
      save()
      vi.mocked(googleLogin).mockResolvedValue({ status: 'SOMETHING' })
      await open()
      expect(wrapper.get('[data-testid="google-error"]').text()).toBe(
        '잠시 후 다시 시도해 주십시오',
      )
    })
  })

  describe('FR-USER-10.16 OTHER_PROVIDER (다른 방법으로 가입한 계정)', () => {
    const otherProvider = (provider) => ({ status: 'OTHER_PROVIDER', provider })
    const loginLink = () => wrapper.findAll('a').find((a) => a.text() === '로그인 화면으로')

    it('NAVER → 제목 · 본문 · 버튼, 제목에 초점, 오류 문구 · 다시 시도 없음, 서버는 한 번만', async () => {
      save()
      vi.mocked(googleLogin).mockResolvedValue(otherProvider('NAVER'))
      await open()
      expect(wrapper.get('h1').text()).toBe('네이버로 가입한 계정입니다')
      expect(wrapper.get('h1').element).toBe(document.activeElement)
      expect(wrapper.text()).toContain('네이버로 로그인해 주십시오')
      expect(loginLink()).toBeTruthy()
      expect(wrapper.find('[role="alert"]').exists()).toBe(false)
      expect(button('Google로 다시 시도')).toBeUndefined()
      expect(wrapper.text()).not.toContain('Google로 다시 시도')
      expect(googleLogin).toHaveBeenCalledTimes(1)
      expect(googleSignup).not.toHaveBeenCalled()
      expect(googleLink).not.toHaveBeenCalled()
      expect(useAuthStore().accessToken).toBeNull()
    })

    it.each([
      ['저장 redirect 있음', '/bids/R26BK01736987', { redirect: '/bids/R26BK01736987' }],
      ['저장 redirect 없음', null, {}],
    ])('버튼을 누르면 로그인 화면으로 (%s)', async (_label, redirect, query) => {
      save({ state: 'S1', nonce: 'N1', redirect })
      vi.mocked(googleLogin).mockResolvedValue(otherProvider('NAVER'))
      await open()
      await loginLink().trigger('click')
      await flushPromises()
      expect(route().path).toBe('/login')
      expect(route().query).toEqual(query)
    })

    it.each([
      ['없음', undefined],
      ['null', null],
      ['GOOGLE', 'GOOGLE'],
      ['KAKAO', 'KAKAO'],
    ])('provider %s → 「다른 방법으로 가입한 계정입니다」', async (_label, provider) => {
      save()
      vi.mocked(googleLogin).mockResolvedValue(otherProvider(provider))
      await open()
      expect(wrapper.get('h1').text()).toBe('다른 방법으로 가입한 계정입니다')
      expect(wrapper.text()).toContain('처음 가입한 방법으로 로그인해 주십시오')
      expect(wrapper.text()).not.toContain('네이버')
      expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    })
  })
})
