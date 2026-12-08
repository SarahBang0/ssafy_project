import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { RouterLinkStub, flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import * as api from '@/api/qualification'
import { MOCK_QUALIFICATION } from '@/api/mocks/qualification'
import BidQualification from '@/components/biddetail/BidQualification.vue'
import { useAuthStore } from '@/stores/auth'

// FR-BID-06.9·06.10 자격 검사 구역. 데이터는 api/qualification.js의 목(06.4·06.6~06.8 모양)이고,
// 테스트마다 함수를 바꿔 끼운다. AI 설명은 접수 뒤 2초마다 조회하므로 가짜 시계로 넘긴다.
vi.mock('@/api/qualification', async (importOriginal) => {
  const real = await importOriginal()
  return {
    getQualification: vi.fn(real.getQualification),
    requestQualificationExplain: vi.fn(real.requestQualificationExplain),
    getQualificationQuestion: vi.fn(real.getQualificationQuestion),
  }
})

let wrapper
async function mountSection(loggedIn = true) {
  if (loggedIn) {
    useAuthStore().setLogin({ accessToken: 'a', member: { companyName: '(주)한빛소프트' } })
  }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/bids/R1')
  wrapper = mount(BidQualification, {
    props: { bidNo: 'R1' },
    global: { plugins: [router], stubs: { RouterLink: RouterLinkStub } },
  })
  await flushPromises()
}
const rowTexts = () => wrapper.findAll('tbody tr').map((row) => row.find('th').text())
const judged = (overrides) => ({ ...structuredClone(MOCK_QUALIFICATION), ...overrides })

describe('FR-BID-06 우리 회사 자격 검사', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    vi.mocked(api.requestQualificationExplain).mockClear()
    vi.mocked(api.getQualificationQuestion).mockClear()
  })
  afterEach(() => {
    wrapper?.unmount()
    vi.useRealTimers()
  })

  it('비로그인이면 검사하지 않고 로그인 안내를 보인다', async () => {
    await mountSection(false)

    expect(wrapper.text()).toContain('로그인하면')
    expect(wrapper.find('table').exists()).toBe(false)
  })

  it('서버 판정 표가 먼저 보이고, 설명을 접수한 뒤 2초 뒤 조회해 AI 줄을 붙인다', async () => {
    await mountSection()

    expect(rowTexts()).toEqual(['지역 제한', '면허'])
    expect(wrapper.text()).toContain('AI가 공고문에서 다른 자격 항목을 찾는 중입니다')
    expect(api.requestQualificationExplain).toHaveBeenCalledTimes(1)
    expect(api.getQualificationQuestion).not.toHaveBeenCalled()

    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    expect(api.getQualificationQuestion).toHaveBeenCalledWith(9001)
    expect(rowTexts()).toEqual(['지역 제한', '면허', '기업 규모 AI', '직접생산확인증명서 AI'])
    expect(wrapper.findAll('tbody tr').map((row) => row.classes()[0])).toEqual([
      'qualification__row--mute',
      'qualification__row--mute',
      'qualification__row--mute',
      'qualification__row--warn',
    ])
    expect(wrapper.findAll('tbody tr')[3].text()).toContain('6쪽')
    expect(wrapper.find('.qualification__overall').text()).toBe('확인 필요')
    expect(wrapper.text()).toContain('4개 항목 중 충족 0 · 확인 필요 3 · 미충족 1')
    expect(wrapper.find('[data-testid="mock-note"]').exists()).toBe(true)
  })

  it('AI 설명이 실패해도 서버 판정 표는 그대로이고 다시 받을 수 있다', async () => {
    vi.mocked(api.getQualificationQuestion).mockResolvedValueOnce({
      questionId: 9001,
      status: 'FAILED',
      errorCode: 'AI_SERVER_ERROR',
    })
    await mountSection()
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    expect(rowTexts()).toEqual(['지역 제한', '면허'])
    expect(wrapper.find('[role="alert"]').text()).toContain('AI 설명을 불러오지 못했습니다')

    await wrapper.find('.qualification__explain-again').trigger('click')
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    expect(api.requestQualificationExplain).toHaveBeenCalledTimes(2)
    expect(rowTexts()).toHaveLength(4)
  })

  it('취소된 공고면 안내를 보이고, 제한 조건 기준 시각을 보인다', async () => {
    vi.mocked(api.getQualification).mockResolvedValueOnce(judged({ canceled: true }))
    await mountSection()

    expect(wrapper.find('[data-testid="qualification-canceled"]').text()).toBe(
      '취소된 공고입니다 · 마지막 차수 기준으로 판정했습니다',
    )
    expect(wrapper.find('[data-testid="qualification-collected"]').text()).toBe(
      '나라장터 제한 조건 · 12월 7일 10:00 기준',
    )
  })

  it('회사 지역·면허가 비어서 확인 필요인 줄에만 「회사 프로필 고치기」가 있다', async () => {
    await mountSection()

    const [region, license] = wrapper.findAll('tbody tr')
    expect(region.find('.qualification__profile').exists()).toBe(false)
    expect(license.text()).toContain('회사 프로필에 면허가 없습니다')
    const link = license.findComponent(RouterLinkStub)
    expect(link.text()).toBe('회사 프로필 고치기')
    expect(link.props('to')).toBe('/company')
  })
})
