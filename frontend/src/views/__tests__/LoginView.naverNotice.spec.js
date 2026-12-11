import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import LoginView from '@/views/LoginView.vue'

// FR-USER-10.20: 네이버에서 취소 · 실패로 돌아온 로그인 화면의 안내 (구글 10.8과 같은 방식)
vi.mock('@/api/auth')
vi.mock('@/utils/browserNav')

let wrapper

async function mountAt(path) {
  const page = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/login', component: LoginView },
      { path: '/:pathMatch(.*)*', component: page },
    ],
  })
  await router.push(path)
  await router.isReady()
  wrapper = mount(LoginView, { attachTo: document.body, global: { plugins: [router] } })
}

const naverNotice = () => wrapper.find('[data-testid="login-naver-notice"]')
const googleNotice = () => wrapper.find('[data-testid="login-google-notice"]')

describe('FR-USER-10.20 로그인 화면의 네이버 안내', () => {
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
  })

  it.each([
    ['canceled', '네이버 로그인을 취소했습니다', false],
    ['failed', '네이버 로그인에 실패했습니다. 다시 시도해 주십시오', true],
  ])('[1·2] naver=%s → 「%s」, 주소에는 redirect만 남는다', async (kind, text, isError) => {
    await mountAt(`/login?naver=${kind}&redirect=/me`)
    await vi.waitFor(() => expect(wrapper.vm.$route.query).toEqual({ redirect: '/me' }))
    expect(naverNotice().text()).toBe(text)
    expect(naverNotice().attributes('role')).toBe('status')
    expect(naverNotice().classes('text-error')).toBe(isError)
    expect(googleNotice().exists()).toBe(false)
  })

  it('[1·2] 모르는 값이면 안내 없이 주소에서만 지운다', async () => {
    await mountAt('/login?naver=weird')
    await vi.waitFor(() => expect(wrapper.vm.$route.query).toEqual({}))
    expect(naverNotice().exists()).toBe(false)
  })

  it('[확인 필요] 구글 · 네이버 안내가 함께 오면 둘 다 보이고 주소에서 둘 다 지운다', async () => {
    await mountAt('/login?google=canceled&naver=failed&redirect=/me')
    await vi.waitFor(() => expect(wrapper.vm.$route.query).toEqual({ redirect: '/me' }))
    expect(googleNotice().text()).toBe('구글 로그인을 취소했습니다')
    expect(naverNotice().text()).toBe('네이버 로그인에 실패했습니다. 다시 시도해 주십시오')
  })
})
