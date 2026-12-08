// FR-MYPAGE-01.8(12/08): /me 제목이 확정 시안 C1의 「입찰 현황」으로 바뀌어 기대 글자만 고쳤다
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { RouterView } from 'vue-router'

import { refresh } from '@/api/auth'
import { getMe } from '@/api/members'
import router from '@/router'
import MyPageSummaryView from '@/views/MyPageSummaryView.vue'

vi.mock('@/api/auth')
vi.mock('@/api/members')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

describe('마이페이지 라우트 (FR-USER-05.7·05.8)', () => {
  // 이동마다 앱 시작 복구가 불리므로 기본은 비로그인(쿠키 없음)으로 둔다
  beforeEach(() => {
    vi.mocked(refresh).mockRejectedValue(new Error('쿠키 없음'))
  })
  afterEach(async () => {
    await router.replace('/')
  })

  it('[1] /me가 me 이름의 요약 틀(MyPageSummaryView)로 풀리고 로그인이 필요하다', () => {
    const resolved = router.resolve('/me')

    expect(resolved.name).toBe('me')
    expect(resolved.matched[0].components.default).toBe(MyPageSummaryView)
    expect(resolved.meta.requiresAuth).toBe(true)
  })

  it('[3] 비로그인으로 /me를 열면 /login?redirect=/me로 간다 (실제 라우터)', async () => {
    await router.push('/me')

    const route = router.currentRoute.value
    expect(route.path).toBe('/login')
    expect(route.query.redirect).toBe('/me')
  })

  it('[1] 로그인 상태로 /me를 열면 그대로 열린다 (실제 라우터)', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await router.push('/me')

    expect(router.currentRoute.value.name).toBe('me')
  })

  it('[1] 로그인 상태로 /me로 이동해 RouterView를 마운트하면 h1 「입찰 현황」 하나만 보인다 (라우트와 화면 연결)', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await router.push('/me')
    const wrapper = mount(RouterView, { global: { plugins: [router] } })
    await flushPromises()

    expect(wrapper.findAll('h1').map((h) => h.text())).toEqual(['입찰 현황'])
    wrapper.unmount()
  })

  it('[2] 로그인 상태로 /me/account로 이동해 RouterView를 마운트하면 h1 「내 정보」와 h2 세 개가 보인다 (라우트와 화면 연결)', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })
    vi.mocked(getMe).mockResolvedValue(member)

    await router.push('/me/account')
    const wrapper = mount(RouterView, { global: { plugins: [router] } })
    await flushPromises()

    expect(wrapper.findAll('h1').map((h) => h.text())).toEqual(['내 정보'])
    expect(wrapper.findAll('h2').map((h) => h.text())).toEqual([
      '내 정보',
      '비밀번호 변경',
      '회원 탈퇴',
    ])
    wrapper.unmount()
  })
})
