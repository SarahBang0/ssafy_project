import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import LoginView from '@/views/LoginView.vue'
import SignupView from '@/views/SignupView.vue'
import { goExternal } from '@/utils/browserNav'
import { NAVER_AUTH_STORAGE_KEY } from '@/utils/naverAuth'

// FR-USER-10.17 체크리스트 2 · 8: 「또는」 줄 네 경우와 가입 화면의 redirect
vi.mock('@/api/auth')
vi.mock('@/utils/browserNav')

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

describe('FR-USER-10.17 로그인 · 가입 화면의 네이버 버튼', () => {
  beforeEach(() => {
    sessionStorage.clear()
    vi.mocked(goExternal).mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
    vi.unstubAllEnvs()
    sessionStorage.clear()
  })

  it.each([
    ['구글만', 'google-id', '', ['google-login__or'], ['google-login']],
    ['네이버만', '', 'naver-id', ['naver-login__or'], ['naver-login']],
    ['둘 다', 'google-id', 'naver-id', ['google-login__or'], ['google-login', 'naver-login']],
    ['둘 다 없음', '', '', [], []],
  ])('[2] %s: 「또는」 줄 %j · 버튼 순서 %j', async (_name, googleId, naverId, orLines, boxes) => {
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', googleId)
    vi.stubEnv('VITE_NAVER_CLIENT_ID', naverId)
    await mountAt(LoginView, '/login')
    const lines = wrapper.findAll('.google-login__or, .naver-login__or')
    expect(lines.map((line) => line.classes()[0])).toEqual(orLines)
    const order = wrapper
      .findAll('[data-testid="google-login"], [data-testid="naver-login"]')
      .map((box) => box.attributes('data-testid'))
    expect(order).toEqual(boxes)
  })

  it('[8] 가입 화면 /signup?redirect=/bids/X에서 누르면 저장 redirect는 /bids/X', async () => {
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', 'google-id')
    vi.stubEnv('VITE_NAVER_CLIENT_ID', 'naver-id')
    await mountAt(SignupView, '/signup?redirect=/bids/X')
    await wrapper.get('[data-testid="naver-login-button"]').trigger('click')
    expect(goExternal).toHaveBeenCalledTimes(1)
    expect(JSON.parse(sessionStorage.getItem(NAVER_AUTH_STORAGE_KEY)).redirect).toBe('/bids/X')
  })
})
