import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import * as qualification from '@/api/qualification'
import BidQualification from '@/components/biddetail/BidQualification.vue'
import { useAuthStore } from '@/stores/auth'

// 가짜 데이터를 끈 배포 (VITE_USE_MOCK=false): 자격 검사는 「준비 중입니다」만 보이고 검사하지 않는다
vi.mock('@/utils/mockMode', () => ({ USE_MOCK: false, isMockEnabled: () => false }))

let wrapper
afterEach(() => {
  wrapper?.unmount()
  vi.restoreAllMocks()
})

describe('FR-BID-06 자격 검사 · 가짜 데이터 끔', () => {
  it('로그인해도 「준비 중입니다」만 보이고 목 판정을 부르지 않는다', async () => {
    useAuthStore().setLogin({ accessToken: 'a', member: { companyName: '회사' } })
    const judge = vi.spyOn(qualification, 'getQualification')
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
    })
    await router.push('/bids/R1')
    wrapper = mount(BidQualification, { props: { bidNo: 'R1' }, global: { plugins: [router] } })
    await flushPromises()

    expect(wrapper.text()).toContain('우리 회사 자격 검사')
    expect(wrapper.find('[data-testid="not-ready"]').text()).toContain('준비 중입니다')
    expect(wrapper.find('[data-testid="mock-note"]').exists()).toBe(false)
    expect(judge).not.toHaveBeenCalled()
  })
})
