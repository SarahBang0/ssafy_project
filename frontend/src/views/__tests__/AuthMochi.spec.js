// FR-USER-02.12 수용 기준 2·4: 로그인 · 회원가입 · 비밀번호 찾기에 장식 찰떡이 있고, 폼 문구는 그대로다.
import { mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ForgotPasswordView from '@/views/ForgotPasswordView.vue'
import NotFoundView from '@/views/NotFoundView.vue'
import LoginView from '@/views/LoginView.vue'
import SignupView from '@/views/SignupView.vue'

vi.mock('@/api/auth')

async function mountAt(path, component) {
  const page = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path, component },
      { path: '/login', component: page },
      { path: '/signup', component: page },
      { path: '/forgot-password', component: page },
    ],
  })
  await router.push(path)
  await router.isReady()
  return mount(component, { global: { plugins: [router] } })
}

describe('FR-USER-02.12 인증 화면 찰떡', () => {
  const cases = [
    ['로그인', '/login', LoginView, '로그인하면 보던 화면으로 돌아갑니다'],
    ['회원가입', '/signup', SignupView, '회원가입'],
    ['비밀번호 찾기', '/forgot-password', ForgotPasswordView, '비밀번호 찾기'],
  ]

  it.each(cases)(
    '[2] %s 화면에 장식 찰떡 그림이 한 장 있고 보조 기술에는 숨는다',
    async (_n, path, view) => {
      const wrapper = await mountAt(path, view)
      const imgs = wrapper.findAll('img.auth-mochi__img')
      expect(imgs).toHaveLength(1)
      expect(imgs[0].attributes('alt')).toBe('')
      expect(imgs[0].attributes('aria-hidden')).toBe('true')
      expect(imgs[0].attributes('src')).toBeTruthy()
      // 카드(.ui-auth__card) 안이 아니라 카드 다음 형제로 두어 폼 순서를 건드리지 않는다
      expect(wrapper.find('.ui-auth__card img.auth-mochi__img').exists()).toBe(false)
    },
  )

  it.each(cases)('[4] %s 화면의 문구는 그대로다', async (_n, path, view, text) => {
    const wrapper = await mountAt(path, view)
    expect(wrapper.find('.ui-auth__card').text()).toContain(text)
  })

  it.each(cases)('[1] %s 화면 바탕에 glow 클래스가 붙는다', async (_n, path, view) => {
    const wrapper = await mountAt(path, view)
    expect(wrapper.find('.ui-auth').classes()).toContain('ui-auth--glow')
  })

  it('[1] 요구사항 밖 인증 레이아웃(찾을 수 없음)에는 glow도 찰떡도 없다', async () => {
    const wrapper = await mountAt('/none', NotFoundView)
    expect(wrapper.find('.ui-auth').classes()).not.toContain('ui-auth--glow')
    expect(wrapper.find('img.auth-mochi__img').exists()).toBe(false)
  })
})
