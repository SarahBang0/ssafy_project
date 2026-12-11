// FR-USER-07.11 개인 회원 메뉴 이름: LNB(SectionShell) 제목 · 첫 항목 · 마이페이지 상자 역할 · 받기 전 자리 잡기
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import SectionShell from '@/components/layout/SectionShell.vue'
import { useAuthStore } from '@/stores/auth'

let wrapper
async function mountShell({ section, path, memberType }) {
  setActivePinia(createPinia())
  const auth = useAuthStore()
  auth.setLogin({
    accessToken: 't',
    member: { id: 1, role: 'OWNER', name: '홍길동', companyId: 3, companyName: '홍길동' },
  })
  auth.memberType = memberType
  const page = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      '/company',
      '/company/conditions',
      '/me/follows',
      '/me/notifications',
      '/me/notifications/settings',
      '/me/account',
    ].map((p) => ({ path: p, component: page })),
  })
  router.push(path)
  await router.isReady()
  wrapper = mount(SectionShell, {
    props: { section },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  await flushPromises()
}

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('SectionShell 개인 회원 (FR-USER-07.11)', () => {
  it('[1][3] 개인 회원: 머리띠 · LNB 제목 「내 조건」, 첫 항목 「내 프로필」, 마이페이지 상자 역할 「개인 회원」', async () => {
    await mountShell({ section: 'company', path: '/company', memberType: 'PERSONAL' })

    expect(wrapper.find('.section-shell__title').text()).toBe('내 조건')
    expect(wrapper.find('.side-nav__head').text()).toBe('내 조건')
    expect(wrapper.findAll('nav a').map((a) => a.text())).toEqual([
      '내 프로필',
      '맞춤 조건',
      '관심 기업',
    ])
    wrapper.unmount()

    await mountShell({ section: 'mypage', path: '/me/account', memberType: 'PERSONAL' })
    expect(wrapper.find('[data-testid="section-me"]').text()).toContain('홍길동 · 개인 회원')
  })

  it('[2] 회원 종류를 받기 전: 「우리 회사」 · 「회사 프로필」 자리만 잡고 글자를 가리는 표시가 붙는다', async () => {
    await mountShell({ section: 'company', path: '/company', memberType: null })

    expect(wrapper.find('.section-shell__title').text()).toBe('우리 회사')
    expect(wrapper.find('.section-shell__title').classes()).toContain(
      'section-shell__name--pending',
    )
    expect(wrapper.find('.side-nav').classes()).toContain('section-shell__nav--pending')
  })
})
