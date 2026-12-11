// FR-USER-10.19 공용 돌아오는 화면: provider마다 다른 것을 설정값에서 읽는지 가짜 설정값(「테스트」)으로 본다.
// 구글 동작 자체는 views/__tests__/GoogleCallbackView.spec.js가 그대로 본다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'
import { h } from 'vue'

import ApiError from '@/api/ApiError'
import OAuthCallback from '@/components/auth/OAuthCallback.vue'

const member = { id: 1, name: '홍길동', role: 'OWNER', companyId: 10, companyName: '한빛(주)' }
const RetryStub = {
  props: ['redirect', 'label', 'divider'],
  render() {
    return h('button', { 'data-testid': 'retry', 'data-redirect': this.redirect }, this.label)
  },
}
const OtherStub = {
  props: ['redirect', 'label', 'divider'],
  render() {
    return h('button', { 'data-testid': 'other', 'data-redirect': this.redirect }, this.label)
  },
}

function makeProvider(saved = { state: 'S1', redirect: '/bids/1' }) {
  return {
    key: 'test',
    name: '테스트',
    codePrefix: 'TEST',
    codeMessages: { TEST_EMAIL_NOT_PROVIDED: '테스트 이메일을 받지 못했습니다' },
    callbackPath: '/auth/test/callback',
    takeAuth: vi.fn(() => saved),
    login: vi.fn(),
    signup: vi.fn(),
    link: vi.fn(),
    retryButton: { component: RetryStub, label: '테스트로 다시 시도' },
    otherProviders: {
      GOOGLE: {
        title: '구글로 가입한 계정입니다',
        body: '구글로 로그인해 주십시오',
        button: { component: OtherStub, label: 'Google로 계속하기' },
      },
    },
  }
}

let wrapper
let router
async function open(provider, query = '?code=C1&state=S1') {
  const page = { render: () => null }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: page },
      { path: '/login', component: page },
      { path: '/company', component: page },
      { path: '/auth/test/callback', component: { render: () => h(OAuthCallback, { provider }) } },
      { path: '/:pathMatch(.*)*', component: page },
    ],
  })
  await router.push(`/auth/test/callback${query}`)
  await router.isReady()
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}
const route = () => router.currentRoute.value

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  document.body.innerHTML = ''
})

describe('OAuthCallback provider 설정값 (FR-USER-10.19)', () => {
  it('저장 값을 설정값으로 꺼내고, 주소를 그 돌아오는 주소로 지운 뒤 login(code, 저장 값)을 한 번 부른다', async () => {
    const provider = makeProvider()
    provider.login.mockResolvedValue({ status: 'LOGGED_IN', accessToken: 't', member })
    await open(provider)

    expect(provider.takeAuth).toHaveBeenCalledTimes(1)
    expect(provider.login).toHaveBeenCalledTimes(1)
    expect(provider.login).toHaveBeenCalledWith('C1', { state: 'S1', redirect: '/bids/1' })
    expect(route().fullPath).toBe('/bids/1')
  })

  it('취소(access_denied)면 서버를 부르지 않고 /login?<key>=canceled (저장 redirect 함께)', async () => {
    const provider = makeProvider()
    await open(provider, '?error=access_denied&state=S1')

    expect(provider.login).not.toHaveBeenCalled()
    expect(route().path).toBe('/login')
    expect(route().query).toEqual({ test: 'canceled', redirect: '/bids/1' })
  })

  it.each([
    ['TEST_AUTH_FAILED', 400, '테스트 로그인에 실패했습니다. 다시 시도해 주십시오'],
    ['TEST_EMAIL_NOT_PROVIDED', 400, '테스트 이메일을 받지 못했습니다'],
    ['TEST_UNAVAILABLE', 503, '테스트에 연결하지 못했습니다. 잠시 후 다시 시도해 주십시오'],
  ])(
    '오류 %s → 코드 앞머리 · 서비스 이름 · 다시 시도 버튼을 설정값으로',
    async (code, status, message) => {
      const provider = makeProvider()
      provider.login.mockRejectedValue(new ApiError({ code, status, message: '서버' }))
      await open(provider)

      expect(wrapper.get('h1').text()).toBe('테스트 로그인')
      expect(wrapper.get('[data-testid="test-error"]').text()).toBe(message)
      expect(wrapper.get('[data-testid="retry"]').text()).toBe('테스트로 다시 시도')
      expect(wrapper.get('[data-testid="retry"]').attributes('data-redirect')).toBe('/bids/1')
    },
  )

  it('가입 화면은 key 접두사 id로 그리고, 가입은 설정값 signup으로 보낸다', async () => {
    const provider = makeProvider({ state: 'S1', redirect: null })
    provider.login.mockResolvedValue({
      status: 'SIGNUP_REQUIRED',
      ticket: 'T1',
      email: 'a@b.com',
      name: '홍길동',
    })
    provider.signup.mockResolvedValue({ accessToken: 't', member })
    await open(provider)

    expect(wrapper.text()).toContain('테스트 계정으로 새 회사를 등록하고 대표로 가입합니다')
    expect(wrapper.get('[data-testid="test-email"]').text()).toContain('a@b.com')
    await wrapper.get('#test-signup-company').setValue('한빛(주)')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(provider.signup).toHaveBeenCalledWith({
      ticket: 'T1',
      name: '홍길동',
      companyName: '한빛(주)',
    })
    expect(route().fullPath).toBe('/company?from=signup')
  })

  it('INVALID_<P>_TICKET이면 가입 화면에서 오류 화면으로 바꾼다', async () => {
    const provider = makeProvider()
    provider.login.mockResolvedValue({
      status: 'PASSWORD_REQUIRED',
      ticket: 'T1',
      email: 'a@b.com',
    })
    provider.link.mockRejectedValue(
      new ApiError({ code: 'INVALID_TEST_TICKET', status: 400, message: '서버' }),
    )
    await open(provider)
    expect(wrapper.get('h1').text()).toBe('테스트 계정 연결')

    await wrapper.get('#test-link-password').setValue('pw')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(provider.link).toHaveBeenCalledWith({ ticket: 'T1', password: 'pw' })
    expect(wrapper.get('[data-testid="test-error"]').text()).toBe(
      '시간이 지났습니다. 테스트 로그인을 다시 해 주십시오',
    )
  })

  it('OTHER_PROVIDER: 설정값에 있는 provider면 그 제목 · 본문 · 버튼(redirect 넘김)을 보인다', async () => {
    const provider = makeProvider()
    provider.login.mockResolvedValue({ status: 'OTHER_PROVIDER', provider: 'GOOGLE' })
    await open(provider)

    expect(wrapper.get('h1').text()).toBe('구글로 가입한 계정입니다')
    expect(wrapper.text()).toContain('구글로 로그인해 주십시오')
    expect(wrapper.get('[data-testid="other"]').text()).toBe('Google로 계속하기')
    expect(wrapper.get('[data-testid="other"]').attributes('data-redirect')).toBe('/bids/1')
  })
})
