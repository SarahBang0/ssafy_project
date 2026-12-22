import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { nextTick } from 'vue'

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

// BUG-1793. 네이버로 떠났다가 뒤로가기(bfcache)로 돌아오면 leaving이 true인 채라 버튼이 안 눌렸다.
// bfcache 복원은 window의 pageshow(persisted=true)로 알 수 있다.
describe('BUG-1793 NaverLoginButton 뒤로가기(bfcache) 복원', () => {
  beforeEach(() => {
    vi.mocked(goExternal).mockReset()
    sessionStorage.clear()
    vi.stubEnv('VITE_NAVER_CLIENT_ID', 'test-naver-client-id')
  })
  afterEach(() => {
    vi.restoreAllMocks()
    vi.unstubAllEnvs()
    sessionStorage.clear()
  })

  it('[8] bfcache로 복원되면(pageshow persisted) 버튼이 풀려 다시 눌린다', async () => {
    const wrapper = mount(NaverLoginButton)
    const button = wrapper.get('[data-testid="naver-login-button"]')
    await button.trigger('click')
    expect(goExternal).toHaveBeenCalledTimes(1)
    expect(button.attributes('disabled')).toBeDefined()

    window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true }))
    await nextTick()

    expect(button.attributes('disabled')).toBeUndefined()
    expect(button.attributes('aria-busy')).toBe('false')
    await button.trigger('click')
    expect(goExternal).toHaveBeenCalledTimes(2)
    wrapper.unmount()
  })

  it('[9] 복원이 아닌 pageshow(persisted false)에는 계속 막혀 있다', async () => {
    const wrapper = mount(NaverLoginButton)
    const button = wrapper.get('[data-testid="naver-login-button"]')
    await button.trigger('click')

    window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: false }))
    await nextTick()
    await button.trigger('click')

    expect(button.attributes('disabled')).toBeDefined()
    expect(goExternal).toHaveBeenCalledTimes(1)
    wrapper.unmount()
  })

  it('[10] 화면이 다시 그려지기 전에 연달아 두 번 눌러도 이동은 한 번이다', async () => {
    const wrapper = mount(NaverLoginButton)
    const button = wrapper.get('[data-testid="naver-login-button"]')

    // 사이에 await가 없어 disabled가 그려지기 전에 두 번째 click이 온다
    const first = button.trigger('click')
    const second = button.trigger('click')
    await Promise.all([first, second])

    expect(goExternal).toHaveBeenCalledTimes(1)
    wrapper.unmount()
  })

  it('[11] 화면에서 빠지면 window에 등록한 pageshow 리스너를 해제한다', () => {
    const addSpy = vi.spyOn(window, 'addEventListener')
    const removeSpy = vi.spyOn(window, 'removeEventListener')
    const wrapper = mount(NaverLoginButton)

    const added = addSpy.mock.calls.filter(([type]) => type === 'pageshow')
    expect(added).toHaveLength(1)

    wrapper.unmount()

    const removed = removeSpy.mock.calls.filter(([type]) => type === 'pageshow')
    expect(removed).toHaveLength(1)
    expect(removed[0][1]).toBe(added[0][1])
  })
})
