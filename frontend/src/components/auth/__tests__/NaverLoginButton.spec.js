import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'

import NaverLoginButton from '@/components/auth/NaverLoginButton.vue'
import { goExternal } from '@/utils/browserNav'

// FR-USER-10.17 체크리스트 3 · 7. 네이버로 가는 이동은 browserNav를 가짜로 바꿔 횟수만 본다.
vi.mock('@/utils/browserNav')

describe('FR-USER-10.17 NaverLoginButton', () => {
  beforeEach(() => {
    vi.mocked(goExternal).mockReset()
    sessionStorage.clear()
    vi.stubEnv('VITE_NAVER_CLIENT_ID', 'test-naver-client-id')
  })
  afterEach(() => {
    vi.unstubAllEnvs()
    sessionStorage.clear()
  })

  it('[3] type=button, 장식 로고, 글자 「네이버로 계속하기」', () => {
    const wrapper = mount(NaverLoginButton)
    const button = wrapper.get('[data-testid="naver-login-button"]')
    expect(button.attributes('type')).toBe('button')
    expect(button.text()).toBe('네이버로 계속하기')
    const svg = button.get('svg')
    expect(svg.attributes('aria-hidden')).toBe('true')
    expect(svg.attributes('focusable')).toBe('false')
  })

  it('[7] 두 번 눌러도 이동은 한 번이고 버튼은 disabled · aria-busy', async () => {
    const wrapper = mount(NaverLoginButton, { props: { redirect: '/bids/R26BK01736987' } })
    const button = wrapper.get('[data-testid="naver-login-button"]')
    await button.trigger('click')
    await button.trigger('click')
    expect(goExternal).toHaveBeenCalledTimes(1)
    expect(button.attributes('disabled')).toBeDefined()
    expect(button.attributes('aria-busy')).toBe('true')
  })
})
