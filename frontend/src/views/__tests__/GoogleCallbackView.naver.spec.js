import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import { googleLink, googleLogin, googleSignup } from '@/api/auth'
import { goExternal } from '@/utils/browserNav'
import { GOOGLE_AUTH_STORAGE_KEY } from '@/utils/googleAuth'
import { NAVER_AUTH_STORAGE_KEY } from '@/utils/naverAuth'
import GoogleCallbackView from '@/views/GoogleCallbackView.vue'

// FR-USER-10.21: 구글 돌아오는 화면의 NAVER 안내에 「네이버로 계속하기」 (10.18 GOOGLE 안내 버튼과 짝)
vi.mock('@/api/auth')
vi.mock('@/utils/browserNav')

let wrapper
let router

function save(value = { state: 'S1', nonce: 'N1', redirect: null }) {
  sessionStorage.setItem(GOOGLE_AUTH_STORAGE_KEY, JSON.stringify(value))
}

async function open() {
  const page = { render: () => null }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/login', component: page },
      { path: '/auth/google/callback', component: GoogleCallbackView },
      { path: '/:pathMatch(.*)*', component: page },
    ],
  })
  await router.push('/auth/google/callback?code=C1&state=S1')
  await router.isReady()
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const button = (label) => wrapper.findAll('button').find((b) => b.text() === label)
const loginLink = () => wrapper.findAll('a').find((a) => a.text() === '로그인 화면으로')
const otherProvider = (provider) => ({ status: 'OTHER_PROVIDER', provider })

describe('FR-USER-10.21 구글 돌아오는 화면 NAVER 안내의 네이버 버튼', () => {
  beforeEach(() => {
    sessionStorage.clear()
    for (const fn of [googleLogin, googleSignup, googleLink]) vi.mocked(fn).mockReset()
    vi.mocked(goExternal).mockReset()
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', 'test-client.apps.googleusercontent.com')
    vi.stubEnv('VITE_NAVER_CLIENT_ID', 'test-naver-id')
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
    sessionStorage.clear()
    vi.unstubAllEnvs()
  })

  it('[1] NAVER → 「네이버로 계속하기」와 「로그인 화면으로」, 누르면 두었던 redirect로 네이버 시작', async () => {
    save({ state: 'S1', nonce: 'N1', redirect: '/bids/R26BK01736987' })
    vi.mocked(googleLogin).mockResolvedValue(otherProvider('NAVER'))
    await open()
    expect(wrapper.get('h1').text()).toBe('네이버로 가입한 계정입니다')
    expect(loginLink()).toBeTruthy()
    await button('네이버로 계속하기').trigger('click')
    expect(goExternal).toHaveBeenCalledTimes(1)
    expect(vi.mocked(goExternal).mock.calls[0][0]).toMatch(
      /^https:\/\/nid\.naver\.com\/oauth2\.0\/authorize\?/,
    )
    expect(JSON.parse(sessionStorage.getItem(NAVER_AUTH_STORAGE_KEY)).redirect).toBe(
      '/bids/R26BK01736987',
    )
    expect(googleSignup).not.toHaveBeenCalled()
    expect(googleLink).not.toHaveBeenCalled()
  })

  it('[2] 네이버 클라이언트 ID가 없으면 버튼 없이 문구만', async () => {
    vi.stubEnv('VITE_NAVER_CLIENT_ID', '')
    save()
    vi.mocked(googleLogin).mockResolvedValue(otherProvider('NAVER'))
    await open()
    expect(wrapper.get('h1').text()).toBe('네이버로 가입한 계정입니다')
    expect(wrapper.text()).toContain('네이버로 로그인해 주십시오')
    expect(wrapper.find('[data-testid="naver-login"]').exists()).toBe(false)
    expect(loginLink()).toBeTruthy()
  })

  it.each([
    ['없음', undefined],
    ['GOOGLE', 'GOOGLE'],
  ])('[3] provider %s → 일반 문구, 네이버 버튼 없음', async (_label, provider) => {
    save()
    vi.mocked(googleLogin).mockResolvedValue(otherProvider(provider))
    await open()
    expect(wrapper.get('h1').text()).toBe('다른 방법으로 가입한 계정입니다')
    expect(wrapper.find('[data-testid="naver-login"]').exists()).toBe(false)
  })
})
