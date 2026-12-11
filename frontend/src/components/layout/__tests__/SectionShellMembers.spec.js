// FR-USER-07.22 우리 회사 LNB의 「회사 구성원」 (SectionShell)
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import SectionShell from '@/components/layout/SectionShell.vue'
import { useAuthStore } from '@/stores/auth'

let wrapper
async function mountShell({ path = '/company', loggedIn = true, role = 'OWNER', memberType }) {
  setActivePinia(createPinia())
  const auth = useAuthStore()
  if (loggedIn) {
    auth.setLogin({
      accessToken: 't',
      member: { id: 1, role, name: '홍길동', companyId: 3, companyName: '테스트(주)' },
    })
  }
  auth.memberType = memberType
  const page = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: ['/company', '/company/conditions', '/company/members', '/me/follows'].map((p) => ({
      path: p,
      component: page,
    })),
  })
  router.push(path)
  await router.isReady()
  wrapper = mount(SectionShell, {
    props: { section: 'company' },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  await flushPromises()
}

const labels = () => wrapper.findAll('nav a').map((a) => a.text())

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('SectionShell 회사 구성원 (FR-USER-07.22)', () => {
  it('[1] 기업 회원(대표 · 구성원): 「관심 기업」 다음에 「회사 구성원」이 있고 /company/members에서 켜진다', async () => {
    for (const role of ['OWNER', 'MEMBER']) {
      await mountShell({ path: '/company/members', role, memberType: 'COMPANY' })

      expect(labels()).toEqual(['회사 프로필', '맞춤 조건', '관심 기업', '회사 구성원'])
      const active = wrapper.findAll('nav a[aria-current="page"]')
      expect(active.map((a) => a.text())).toEqual(['회사 구성원'])
      expect(active[0].attributes('href')).toBe('/company/members')
      wrapper.unmount()
    }
  })

  it('[5] 개인 회원 · 회원 종류를 받기 전 · 비로그인에는 「회사 구성원」이 없다', async () => {
    for (const options of [
      { memberType: 'PERSONAL' },
      { memberType: null },
      { loggedIn: false, memberType: null },
    ]) {
      await mountShell(options)
      expect(labels()).not.toContain('회사 구성원')
      wrapper.unmount()
    }
  })
})
