import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { h } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getCategories } from '@/api/categories'
import { saveConditions } from '@/api/companies'
import ConditionsBar from '@/components/conditions/ConditionsBar.vue'
import SectionShell from '@/components/layout/SectionShell.vue'
import { useAuthStore } from '@/stores/auth'
import MyPageSummaryView from '@/views/MyPageSummaryView.vue'

import { conditionsBody, freezeNow, mockSummaryApis } from './mypageSummaryTestHelpers'

// #971 리뷰: 입찰 현황(/me)에서 맞춤 조건을 저장하면 입찰 관리 틀(SectionShell)의 LNB 「맞춤 조건 요약」도 바로 새 조건이다.
// 본문 맞춤 조건 줄(MATCH-01.25)과 「조건 바꾸기」는 그대로다.
vi.mock('@/api/plans', () => ({ getBoard: vi.fn() }))
vi.mock('@/api/companies', () => ({ getConditions: vi.fn(), saveConditions: vi.fn() }))
vi.mock('@/api/categories', () => ({ getCategories: vi.fn() }))
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const SAVED = conditionsBody({
  includeKeywords: ['클라우드', '민원'],
  excludeKeywords: ['유지보수'],
})
const NEXT = conditionsBody({ includeKeywords: ['클라우드', '민원', '챗봇'], budgetMin: 50000000 })

let wrapper
beforeEach(() => {
  freezeNow()
  window.innerWidth = 1280
  window.dispatchEvent(new Event('resize'))
  useAuthStore().setLogin({
    accessToken: 't',
    member: {
      id: 1,
      name: '홍길동',
      email: 'a@b.com',
      role: 'OWNER',
      companyId: 10,
      companyName: '테스트(주)',
    },
  })
  vi.mocked(saveConditions).mockReset().mockResolvedValue(undefined)
  vi.mocked(getCategories).mockReset().mockResolvedValue({ groups: [], collectedAt: null })
  mockSummaryApis({ conditions: SAVED })
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.useRealTimers()
})

async function mountMe() {
  const blank = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: ['/me', '/me/watches', '/plans', '/company/conditions', '/recommended'].map((path) => ({
      path,
      component: blank,
    })),
  })
  router.push('/me')
  await router.isReady()
  wrapper = mount(
    { render: () => h(SectionShell, { section: 'manage' }, () => h(MyPageSummaryView)) },
    { global: { plugins: [router] } },
  )
  await flushPromises()
}
const box = () => wrapper.find('[data-testid="section-conditions"]')

describe('입찰 현황에서 저장하면 LNB 맞춤 조건 요약도 바뀐다 (FR-MYPAGE-01.7, #971 리뷰)', () => {
  it('/me에서 저장하면 상자 글자가 새 조건으로 바뀐다 (본문 줄 · 「조건 바꾸기」도 그대로 있다)', async () => {
    await mountMe()
    expect(box().text()).toContain('관심 2 · 제외 1')

    wrapper.findComponent(ConditionsBar).vm.$emit('saved', NEXT)
    await flushPromises()

    expect(box().text()).toContain('관심 3 · 예산 5,000만원 이상')
    expect(box().text()).not.toContain('관심 2')
    expect(box().text()).not.toContain('제외')
    const badges = wrapper
      .find('[data-testid="summary-conditions"]')
      .findAll('[data-testid="condition-badge"]')
      .map((b) => b.text())
    expect(badges.join(' ')).toContain('챗봇')
    expect(wrapper.find('[data-testid="conditions-toggle"]').text()).toBe('조건 바꾸기')
  })
})
