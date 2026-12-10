// FR-USER-03.16 (디자인 시안 v2): 문장 끝 온점을 빼 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-USER-03.15(12/08): 화면 안내 문구를 하십시오체로 바꿔 기대 글자만 고쳤다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { RouterView } from 'vue-router'

import { refresh } from '@/api/auth'
import router from '@/router'
import CompanyConditionsView from '@/views/CompanyConditionsView.vue'

vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

describe('맞춤 조건 라우트 (FR-USER-04.8)', () => {
  // 이동마다 앱 시작 복구가 불리므로 기본은 비로그인(쿠키 없음)으로 둔다
  beforeEach(() => {
    vi.mocked(refresh).mockRejectedValue(new Error('쿠키 없음'))
  })
  afterEach(async () => {
    await router.replace('/')
  })

  it('[1] /company/conditions가 company-conditions 이름의 CompanyConditionsView로 풀리고 로그인이 필요하다', () => {
    const resolved = router.resolve('/company/conditions')

    expect(resolved.name).toBe('company-conditions')
    expect(resolved.matched[0].components.default).toBe(CompanyConditionsView)
    expect(resolved.meta.requiresAuth).toBe(true)
  })

  it('[2] 로그인 상태로 열면 그대로 열리고 h1 「맞춤 조건」과 안내 문구가 보인다 (실제 라우터)', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await router.push('/company/conditions')
    const wrapper = mount(RouterView, { global: { plugins: [router] } })
    await flushPromises()

    expect(router.currentRoute.value.name).toBe('company-conditions')
    expect(wrapper.findAll('h1').map((h) => h.text())).toEqual(['맞춤 조건'])
    expect(wrapper.text()).toContain('저장하면 우리 회사 모두의 맞춤 공고가 바로 바뀝니다')
    wrapper.unmount()
  })

  it('[3] 비로그인으로 열면 /login?redirect=/company/conditions로 간다 (실제 라우터)', async () => {
    await router.push('/company/conditions')

    const route = router.currentRoute.value
    expect(route.path).toBe('/login')
    expect(route.query.redirect).toBe('/company/conditions')
  })
})
