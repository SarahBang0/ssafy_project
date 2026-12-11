// FR-USER-07.17 「우리 회사」 머리띠 설명: 개인 · 기업 · 받기 전
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import SectionShell from '@/components/layout/SectionShell.vue'
import { useAuthStore } from '@/stores/auth'

let wrapper
async function mountShell(memberType) {
  setActivePinia(createPinia())
  const auth = useAuthStore()
  auth.setLogin({ accessToken: 't', member: { id: 1, role: 'OWNER', name: '홍길동' } })
  auth.memberType = memberType
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/company', component: { render: () => null } }],
  })
  router.push('/company')
  await router.isReady()
  wrapper = mount(SectionShell, {
    props: { section: 'company' },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  await flushPromises()
  return wrapper.find('.section-shell__desc')
}

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('SectionShell 머리띠 설명 (FR-USER-07.17)', () => {
  it('[6] 개인 회원: 「내 프로필과 맞춤 조건, 관심 기업을 관리합니다」', async () => {
    const desc = await mountShell('PERSONAL')
    expect(desc.text()).toBe('내 프로필과 맞춤 조건, 관심 기업을 관리합니다')
  })

  it('[6][7] 기업 회원은 그대로, 받기 전은 기업 글자로 자리를 잡고 가림 표시가 붙는다', async () => {
    const company = await mountShell('COMPANY')
    expect(company.text()).toBe('회사 프로필과 맞춤 조건, 관심 기업을 관리합니다')
    expect(company.classes()).not.toContain('section-shell__name--pending')
    wrapper.unmount()

    const pending = await mountShell(null)
    expect(pending.text()).toBe('회사 프로필과 맞춤 조건, 관심 기업을 관리합니다')
    expect(pending.classes()).toContain('section-shell__name--pending')
  })
})
