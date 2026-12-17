// FR-USER-03.16 (디자인 시안 v2): 문장 끝 온점을 빼 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-USER-03.15(12/08): 회사 프로필 · 맞춤 조건 입력 화면 문구를 하십시오체로 바꿔(「~어요」→「~습니다」) 기대 글자만 고쳤다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { RouterView } from 'vue-router'

import { refresh } from '@/api/auth'
import router from '@/router'
import CompanyProfileView from '@/views/CompanyProfileView.vue'

vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

describe('회사 프로필 라우트 (FR-USER-03.11)', () => {
  // 이동마다 앱 시작 복구가 불리므로 기본은 비로그인(쿠키 없음)으로 둔다
  beforeEach(() => {
    vi.mocked(refresh).mockRejectedValue(new Error('쿠키 없음'))
  })
  afterEach(async () => {
    await router.replace('/')
  })

  it('[1] /company가 company-profile 이름의 CompanyProfileView로 풀리고 로그인이 필요하다', () => {
    const resolved = router.resolve('/company')

    expect(resolved.name).toBe('company-profile')
    expect(resolved.matched[0].components.default).toBe(CompanyProfileView)
    expect(resolved.meta.requiresAuth).toBe(true)
  })

  it('[1] 로그인 상태로 열면 그대로 열리고 h1 「회사 프로필」과 안내 문구가 보인다 (실제 라우터)', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await router.push('/company')
    const wrapper = mount(RouterView, { global: { plugins: [router] } })
    await flushPromises()

    expect(router.currentRoute.value.name).toBe('company-profile')
    expect(wrapper.findAll('h1').map((h) => h.text())).toEqual(['회사 프로필'])
    // FR-USER-07.26: 설명이 명사형 「맞춤 공고 선택 시 사용」으로 바뀌어 기대 글자만 고쳤다
    expect(wrapper.text()).toContain('맞춤 공고 선택 시 사용')
    wrapper.unmount()
  })

  it('[2] 비로그인으로 열면 /login?redirect=/company로 간다 (실제 라우터)', async () => {
    await router.push('/company')

    const route = router.currentRoute.value
    expect(route.path).toBe('/login')
    expect(route.query.redirect).toBe('/company')
  })
})
