import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import LoginView from '@/views/LoginView.vue'
import SignupView from '@/views/SignupView.vue'
import { goExternal } from '@/utils/browserNav'
import { GOOGLE_AUTH_STORAGE_KEY } from '@/utils/googleAuth'

// FR-USER-10.7 수용 기준 1 · 3: 로그인 · 가입 화면의 「Google로 계속하기」와 저장되는 redirect
vi.mock('@/api/auth')
vi.mock('@/utils/browserNav')

const CLIENT_ID = 'test-client.apps.googleusercontent.com'
let wrapper

async function mountAt(component, path) {
  const page = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/login', component: path.startsWith('/login') ? component : page },
      { path: '/signup', component: path.startsWith('/signup') ? component : page },
      { path: '/:pathMatch(.*)*', component: page },
    ],
  })
  await router.push(path)
  await router.isReady()
  wrapper = mount(component, { attachTo: document.body, global: { plugins: [router] } })
}

const googleButton = () => wrapper.find('[data-testid="google-login-button"]')
const savedRedirect = () => JSON.parse(sessionStorage.getItem(GOOGLE_AUTH_STORAGE_KEY)).redirect

describe('FR-USER-10.7 로그인 · 가입 화면의 Google 버튼', () => {
  beforeEach(() => {
    sessionStorage.clear()
    vi.mocked(goExternal).mockReset()
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', CLIENT_ID)
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
    vi.unstubAllEnvs()
    sessionStorage.clear()
  })

  it.each([
    [LoginView, '/login'],
    [SignupView, '/signup'],
  ])('[1] %#: 클라이언트 ID가 있으면 버튼이 있고, 비면 없다', async (component, path) => {
    await mountAt(component, path)
    expect(googleButton().text()).toBe('Google로 계속하기')
    wrapper.unmount()
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', '')
    await mountAt(component, path)
    expect(googleButton().exists()).toBe(false)
    expect(wrapper.text()).not.toContain('또는')
  })

  it.each([
    ['/login?redirect=/bids/R26BK01736987', '/bids/R26BK01736987'],
    ['/login?redirect=//evil.com', null],
    ['/login', null],
    ['/signup?redirect=/me', '/me'],
  ])('[3] %s에서 누르면 저장 redirect는 %j', async (path, expected) => {
    await mountAt(path.startsWith('/login') ? LoginView : SignupView, path)
    await googleButton().trigger('click')
    expect(goExternal).toHaveBeenCalledTimes(1)
    expect(savedRedirect()).toBe(expected)
  })
})

// FR-USER-10.8 수용 기준 1: 돌아오는 화면이 보낸 google=canceled|failed 안내를 한 번 보이고 주소에서 지운다
describe('FR-USER-10.8 로그인 화면의 구글 안내', () => {
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
  })

  it.each([
    ['canceled', '구글 로그인을 취소했습니다'],
    ['failed', '구글 로그인에 실패했습니다. 다시 시도해 주십시오'],
  ])('google=%s → 「%s」, 주소에는 redirect만 남는다', async (kind, text) => {
    await mountAt(LoginView, `/login?google=${kind}&redirect=/me`)
    await vi.waitFor(() => expect(wrapper.vm.$route.query).toEqual({ redirect: '/me' }))
    expect(wrapper.get('[data-testid="login-google-notice"]').text()).toBe(text)
  })

  it('모르는 값이면 안내 없이 주소에서만 지운다', async () => {
    await mountAt(LoginView, '/login?google=weird')
    await vi.waitFor(() => expect(wrapper.vm.$route.query).toEqual({}))
    expect(wrapper.find('[data-testid="login-google-notice"]').exists()).toBe(false)
  })
})
