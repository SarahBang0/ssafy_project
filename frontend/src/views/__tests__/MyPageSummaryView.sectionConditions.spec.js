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

import { formatCollectedShort } from '@/utils/dateText'

import {
  COLLECTED_AT,
  conditionsBody,
  freezeNow,
  mockSummaryApis,
} from './mypageSummaryTestHelpers'

// #971 리뷰: 입찰 현황(/me)에서 맞춤 조건을 저장하면 본문 맞춤 조건 줄(MATCH-01.25)이 바로 새 조건이고 「조건 바꾸기」는 그대로다.
// FR-MYPAGE-01.11 (디자이너 검수 12/08): LNB 「맞춤 조건 요약」을 없앴다. 대신 LNB 아래에 기준 시각 상자가 있다 (틀과 화면을 함께 그려 확인).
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
const conditionsBox = () => wrapper.find('[data-testid="section-conditions"]')
const collectedBox = () => wrapper.find('[data-testid="section-collected"]')

describe('입찰 현황 틀 안 (FR-MYPAGE-01.7 · FR-MYPAGE-01.11)', () => {
  it('LNB에 맞춤 조건 요약이 없고, 보드 기준 시각이 LNB 상자에 보인다', async () => {
    await mountMe()

    expect(conditionsBox().exists()).toBe(false)
    expect(wrapper.text()).not.toContain('맞춤 조건 요약')
    expect(collectedBox().text()).toContain(`기준 시각 ${formatCollectedShort(COLLECTED_AT)}`)
    expect(collectedBox().text()).toContain('나라장터 공공데이터를 2시간마다 수집하여 갱신합니다')
    // FR-MYPAGE-01.12: 입찰 현황 맞춤 조건은 옅은 미색 상자(boxed)
    expect(wrapper.find('[data-testid="summary-conditions"]').classes()).toContain(
      'conditions-bar--boxed',
    )
  })

  it('/me에서 저장하면 본문 줄이 새 조건으로 바뀌고 「조건 바꾸기」도 그대로 있다 (LNB 요약 없음)', async () => {
    await mountMe()

    wrapper.findComponent(ConditionsBar).vm.$emit('saved', NEXT)
    await flushPromises()

    const badges = wrapper
      .find('[data-testid="summary-conditions"]')
      .findAll('[data-testid="condition-badge"]')
      .map((b) => b.text())
    expect(badges.join(' ')).toContain('챗봇')
    expect(wrapper.find('[data-testid="conditions-toggle"]').text()).toBe('조건 바꾸기')
    expect(conditionsBox().exists()).toBe(false)
  })
})
