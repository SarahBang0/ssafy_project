import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import * as qualification from '@/api/qualification'
import BidQualification from '@/components/biddetail/BidQualification.vue'
import { useAuthStore } from '@/stores/auth'

import { QUALIFICATION } from './qualificationFixtures'

// 가짜 데이터를 끈 배포 (VITE_USE_MOCK=false): 06.10에서 실제 API로 이어 배포에서도 검사한다.
// (06.9의 「준비 중입니다」 확인은 06.10 수용 기준 4번 「스위치를 걷어 내 배포에서도 보인다」로 바뀌어 고쳤다)
vi.mock('@/utils/mockMode', () => ({ USE_MOCK: false, isMockEnabled: () => false }))

let wrapper
afterEach(() => {
  wrapper?.unmount()
  vi.restoreAllMocks()
})

describe('FR-BID-06 자격 검사 · 가짜 데이터 끔', () => {
  it('배포에서도 판정 API를 불러 표를 그리고, 「준비 중」·예시 표시는 없다', async () => {
    useAuthStore().setLogin({ accessToken: 'a', member: { companyName: '회사' } })
    const judge = vi
      .spyOn(qualification, 'getQualification')
      .mockResolvedValue(structuredClone(QUALIFICATION))
    vi.spyOn(qualification, 'requestQualificationExplain').mockReturnValue(new Promise(() => {}))
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
    })
    await router.push('/bids/R1')
    wrapper = mount(BidQualification, { props: { bidNo: 'R1' }, global: { plugins: [router] } })
    await flushPromises()

    // FR-BID-03.19 2번(배포 검수 40): 구역 제목이 탭 이름 「자격 검사」로 바뀌었다
    expect(wrapper.get('section[aria-label="자격 검사"] .ui-section-head__title').text()).toBe(
      '자격 검사',
    )
    expect(wrapper.find('[data-testid="not-ready"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="mock-note"]').exists()).toBe(false)
    expect(judge).toHaveBeenCalledWith('R1')
    // FR-BID-06.14: AI 설명을 기다리는 동안 맨 아래 「읽는 중」 줄이 하나 더 있다 (판정 줄은 그대로 2개)
    expect(wrapper.findAll('tbody tr:not(.qualification__row--pending)')).toHaveLength(2)
    expect(wrapper.find('[data-testid="qualification-ai-pending"]').exists()).toBe(true)
  })
})
