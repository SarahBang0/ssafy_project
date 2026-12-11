import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { naverLogin, naverSignup } from '@/api/auth'
import { NAVER_AUTH_STORAGE_KEY } from '@/utils/naverAuth'
import NaverCallbackView from '@/views/NaverCallbackView.vue'

// FR-USER-07.15: 네이버 돌아오는 화면 가입 단계의 세 갈래. 문구 · 검사 · 오류 세부는 구글(07.14,
// GoogleCallbackView.memberType.spec.js)에서 이미 검사했으니 네이버가 다른 점(설정값 · 요소 id · 요청 · 확인표 오류)만 본다.
vi.mock('@/api/auth')

const member = { id: 1, name: '홍길동', email: 'a@b.com', role: 'OWNER', companyId: 10 }
const loggedIn = { accessToken: 'tok', member }
const apiError = (code, status) => new ApiError({ code, message: '서버 메시지', status })

let wrapper
let router

async function open() {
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
  await router.push('/auth/naver/callback?code=C1&state=S1')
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

describe('FR-USER-07.15 네이버 가입 세 갈래', () => {
  beforeEach(() => {
    sessionStorage.clear()
    for (const fn of [naverLogin, naverSignup]) vi.mocked(fn).mockReset()
    sessionStorage.setItem(NAVER_AUTH_STORAGE_KEY, JSON.stringify({ state: 'S1', redirect: null }))
    vi.mocked(naverLogin).mockResolvedValue({
      status: 'SIGNUP_REQUIRED',
      ticket: 'T-signup',
      email: 'new@naver.com',
      name: '김네이버',
    })
    vi.mocked(naverSignup).mockResolvedValue(loggedIn)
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

  it('[1] 탭은 개인 · 기업 대표 · 초대 코드 세 개이고 처음은 기업 대표 (회사명 칸, 부제는 네이버 계정으로)', async () => {
    await open()
    const tabs = wrapper.findAll('[role="tab"]')
    expect(tabs.map((t) => t.text())).toEqual(['개인', '기업 대표', '초대 코드'])
    expect(tab('owner').attributes('aria-selected')).toBe('true')
    expect(input('naver-signup-company').exists()).toBe(true)
    expect(wrapper.text()).toContain('네이버 계정으로 새 회사를 등록하고 대표로 가입합니다')
  })

  it('[2] 초대 코드는 본문 naverSignup({ ticket, name, memberType: COMPANY, inviteCode })이고 /company로 간다', async () => {
    await open()
    await pick('invite')
    expect(wrapper.text()).toContain('네이버 계정으로 초대받은 회사에 구성원으로 가입합니다')
    await type('naver-signup-invite-code', ' k7mx4qpa ')
    await submit()
    expect(naverSignup).toHaveBeenCalledWith({
      ticket: 'T-signup',
      name: '김네이버',
      memberType: 'COMPANY',
      inviteCode: 'k7mx4qpa',
    })
    expect(route().fullPath).toBe('/company')
  })

  it('[3] 개인은 본문 memberType PERSONAL + 상호이고 /company?from=signup으로 간다', async () => {
    await open()
    await pick('personal')
    expect(wrapper.text()).toContain('네이버 계정으로 회사 없이 개인 회원으로 가입합니다')
    await type('naver-signup-trade-name', ' ○○디자인 ')
    await submit()
    expect(naverSignup).toHaveBeenCalledWith({
      ticket: 'T-signup',
      name: '김네이버',
      memberType: 'PERSONAL',
      companyName: '○○디자인',
    })
    expect(route().fullPath).toBe('/company?from=signup')
  })

  it('[4] INVALID_NAVER_TICKET은 초대 코드 갈래에서도 칸 오류보다 먼저 오류 화면으로', async () => {
    vi.mocked(naverSignup).mockRejectedValue(apiError('INVALID_NAVER_TICKET', 400))
    await open()
    await pick('invite')
    await type('naver-signup-invite-code', 'ZZZZZZZZ')
    await submit()
    expect(wrapper.get('[data-testid="naver-error"]').text()).toBe(
      '시간이 지났습니다. 네이버 로그인을 다시 해 주십시오',
    )
    expect(wrapper.find('#naver-signup-invite-code-error').exists()).toBe(false)
  })

  it('[5] 기업 대표는 지금 그대로 { ticket, name, companyName }만 보내고 /company?from=signup', async () => {
    await open()
    await type('naver-signup-company', '한빛')
    await submit()
    expect(naverSignup).toHaveBeenCalledWith({
      ticket: 'T-signup',
      name: '김네이버',
      companyName: '한빛',
    })
    expect(route().fullPath).toBe('/company?from=signup')
  })
})
