import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'

import GoogleLoginButton from '@/components/auth/GoogleLoginButton.vue'
import { goExternal } from '@/utils/browserNav'
import { GOOGLE_AUTH_STORAGE_KEY } from '@/utils/googleAuth'

// FR-USER-10.7 수용 기준 1 · 2 · 4. 구글로 가는 이동은 browserNav를 가짜로 바꿔 주소만 본다.
vi.mock('@/utils/browserNav')

const CLIENT_ID = 'test-client.apps.googleusercontent.com'

describe('FR-USER-10.7 GoogleLoginButton', () => {
  beforeEach(() => {
    vi.mocked(goExternal).mockReset()
    sessionStorage.clear()
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', CLIENT_ID)
  })
  afterEach(() => {
    vi.unstubAllEnvs()
    sessionStorage.clear()
  })

  it('[1] 클라이언트 ID가 없으면 버튼도 「또는」 줄도 없다', () => {
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', '')
    const wrapper = mount(GoogleLoginButton)
    expect(wrapper.find('[data-testid="google-login"]').exists()).toBe(false)
    expect(wrapper.text()).toBe('')
  })

  it('[4] 「또는」 줄 + 장식 G 로고 + 「Google로 계속하기」 글자', () => {
    const wrapper = mount(GoogleLoginButton)
    const button = wrapper.get('[data-testid="google-login-button"]')
    expect(button.attributes('type')).toBe('button')
    expect(button.text()).toBe('Google로 계속하기')
    expect(button.get('svg').attributes('aria-hidden')).toBe('true')
    expect(button.findAll('svg path')).toHaveLength(4)
    expect(wrapper.get('.google-login__or').text()).toBe('또는')
  })

  it('[2] 누르면 state를 두고 구글 주소로 한 번만 간다 (다시 눌러도 그대로)', async () => {
    const wrapper = mount(GoogleLoginButton, { props: { redirect: '/bids/R26BK01736987' } })
    const button = wrapper.get('[data-testid="google-login-button"]')
    await button.trigger('click')
    await button.trigger('click')
    expect(goExternal).toHaveBeenCalledTimes(1)
    const url = new URL(vi.mocked(goExternal).mock.calls[0][0])
    const saved = JSON.parse(sessionStorage.getItem(GOOGLE_AUTH_STORAGE_KEY))
    expect(url.searchParams.get('state')).toBe(saved.state)
    expect(saved.redirect).toBe('/bids/R26BK01736987')
    expect(button.attributes('disabled')).toBeDefined()
  })
})
