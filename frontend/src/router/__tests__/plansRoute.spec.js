// FR-USER-02.11 (디자인 시안 v2): 계정 화면 문구를 하십시오체로 바꿔(…요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-MYPAGE-01.8(12/08): 확정 시안 C2 · C3에 맞춰 문구만 고쳤다 (「입찰 과정 보드」→「입찰 진행 보드」, 「마감 가까운 순 · N건」→「찜한 공고 N건」, 「~어요」→하십시오체). 동작 기대값은 그대로.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { RouterView } from 'vue-router'

import { login, refresh } from '@/api/auth'
import router from '@/router'
import LoginView from '@/views/LoginView.vue'
import PlanBoardView from '@/views/PlanBoardView.vue'

vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

let wrapper

describe('FR-PLAN-01.7 입찰 진행 보드 라우트', () => {
  // 이동마다 앱 시작 복구가 불리므로 기본은 비로그인(쿠키 없음)으로 둔다
  beforeEach(() => {
    vi.mocked(refresh).mockRejectedValue(new Error('쿠키 없음'))
    vi.mocked(login).mockReset()
  })
  afterEach(async () => {
    wrapper?.unmount()
    wrapper = undefined
    await router.replace('/')
  })

  it('[1] 비로그인으로 /plans를 열면 /login?redirect=/plans로 간다 (실제 라우터)', async () => {
    await router.push('/plans')

    const route = router.currentRoute.value
    expect(route.path).toBe('/login')
    expect(route.query.redirect).toBe('/plans')
  })

  it('[2] 로그인하면 redirect대로 /plans로 돌아온다 (실제 라우터·LoginView)', async () => {
    await router.push('/plans')
    wrapper = mount(LoginView, { attachTo: document.body, global: { plugins: [router] } })
    vi.mocked(login).mockResolvedValue({ accessToken: 'tok', member })
    const label = (text) => wrapper.findAll('label').find((l) => l.text() === text)
    await wrapper.find(`#${label('이메일').attributes('for')}`).setValue('a@b.com')
    await wrapper.find(`#${label('비밀번호').attributes('for')}`).setValue('pw')

    await wrapper.find('form').trigger('submit')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/plans'))
  })

  it('[3] 로그인 상태로 /plans를 열면 이름 plans·requiresAuth·PlanBoardView다 (실제 라우터)', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await router.push('/plans')

    const route = router.currentRoute.value
    expect(route.path).toBe('/plans')
    expect(route.name).toBe('plans')
    expect(route.matched[0].components.default).toBe(PlanBoardView)
    expect(route.meta.requiresAuth).toBe(true)
  })

  it('[3] 로그인 상태로 /plans에서 RouterView를 마운트하면 제목 「입찰 진행 보드」 하나가 보인다 (라우트와 화면 연결)', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await router.push('/plans')
    wrapper = mount(RouterView, { global: { plugins: [router] } })
    await flushPromises()

    expect(wrapper.findAll('h1').map((h) => h.text())).toEqual(['입찰 진행 보드'])
  })

  it('[9] /plans/abc는 「페이지를 찾을 수 없습니다」 화면이다', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await router.push('/plans/abc')
    wrapper = mount(RouterView, { global: { plugins: [router] } })
    await flushPromises()

    expect(router.currentRoute.value.name).toBe('not-found')
    expect(wrapper.text()).toContain('페이지를 찾을 수 없습니다')
  })
})
