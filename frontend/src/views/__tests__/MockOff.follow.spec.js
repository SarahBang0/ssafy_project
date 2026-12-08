import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter, RouterView } from 'vue-router'

import CompanyView from '@/views/CompanyView.vue'
import FollowingView from '@/views/FollowingView.vue'
import * as companyCards from '@/api/companyCards'

// 가짜 데이터를 끈 배포 (VITE_USE_MOCK=false): 목 구역은 「준비 중입니다」만 보이고 목 API를 부르지 않는다
vi.mock('@/utils/mockMode', () => ({ USE_MOCK: false, isMockEnabled: () => false }))

let wrapper
async function mountAt(path) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/companies/:companyId(\\d+)', name: 'company-view', component: CompanyView },
      { path: '/me/follows', component: FollowingView },
      { path: '/:any(.*)*', component: { template: '<div />' } },
    ],
  })
  await router.push(path)
  wrapper = mount(RouterView, { global: { plugins: [router] } })
  await flushPromises()
}

describe('가짜 데이터 끔: 회사 화면·관심 기업', () => {
  afterEach(() => {
    wrapper?.unmount()
    vi.restoreAllMocks()
  })

  it('회사 화면은 「준비 중입니다」만 보이고 회사 정보를 부르지 않는다', async () => {
    const card = vi.spyOn(companyCards, 'getCompanyCard')
    await mountAt('/companies/3')

    expect(wrapper.find('[data-testid="not-ready"]').text()).toContain('준비 중입니다')
    expect(wrapper.find('[data-testid="mock-note"]').exists()).toBe(false)
    expect(card).not.toHaveBeenCalled()
  })

  it('관심 기업은 제목만 두고 목록 자리에 「준비 중입니다」를 보인다', async () => {
    await mountAt('/me/follows')

    expect(wrapper.text()).toContain('관심 기업')
    expect(wrapper.find('[data-testid="not-ready"]').exists()).toBe(true)
    expect(wrapper.find('[data-tab="following"]').exists()).toBe(false)
  })
})
