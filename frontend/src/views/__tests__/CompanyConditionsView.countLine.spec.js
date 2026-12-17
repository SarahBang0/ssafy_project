// FR-USER-03.18 맞춤 조건 안내 줄: 문장은 왼쪽, 「맞춤 공고 보기 →」는 같은 회색 줄 오른쪽 끝 (UiMoreLink, 가운뎃점 없음)
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getCategories } from '@/api/categories'
import { getConditions } from '@/api/companies'
import { getRecommendedBids } from '@/api/recommended'
import UiMoreLink from '@/components/ui/UiMoreLink.vue'
import { useAuthStore } from '@/stores/auth'
import CompanyConditionsView from '@/views/CompanyConditionsView.vue'
import viewSource from '@/views/CompanyConditionsView.vue?raw'

vi.mock('@/api/companies')
vi.mock('@/api/categories')
vi.mock('@/api/recommended')

const CONDITIONS = {
  includeKeywords: ['클라우드'],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}

let wrapper
async function mountView() {
  useAuthStore().setLogin({ accessToken: 'a', member: { name: '홍길동', role: 'OWNER' } })
  vi.mocked(getConditions).mockResolvedValue(CONDITIONS)
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/company/conditions')
  wrapper = mount(CompanyConditionsView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}
const countLine = () => wrapper.find('[data-testid="conditions-match-count"]')

describe('CompanyConditionsView 건수 안내 줄 (FR-USER-03.18)', () => {
  beforeEach(() => {
    vi.mocked(getConditions).mockReset()
    vi.mocked(getRecommendedBids).mockReset()
    vi.mocked(getRecommendedBids).mockResolvedValue({
      items: [],
      page: 1,
      size: 1,
      totalCount: 1234,
    })
    vi.mocked(getCategories).mockResolvedValue({ groups: [] })
  })
  afterEach(() => wrapper?.unmount())

  it('[1] 가운뎃점(·)이 없고, 문장과 링크가 따로 있다', async () => {
    await mountView()

    const text = countLine().text()
    expect(text).not.toContain('·')
    expect(text).toContain('이 조건에 맞는 공고가 지금 1,234건 있습니다')
    expect(countLine().find('strong').text()).toBe('1,234건')
  })

  it('[2] 링크는 UiMoreLink이고 「맞춤 공고 보기 →」, 가는 곳은 /recommended다', async () => {
    await mountView()

    const link = countLine().findComponent(UiMoreLink)
    expect(link.exists()).toBe(true)
    expect(link.props('to')).toBe('/recommended')
    expect(link.attributes('href')).toBe('/recommended')
    expect(link.text()).toBe('맞춤 공고 보기 →')
  })

  it('[3] 줄은 양 끝 배치(flex · space-between · 가운데 맞춤 · 줄바꿈 허용)이고 링크는 줄 끝(margin-left: auto)이다', () => {
    const style = viewSource.slice(viewSource.indexOf('<style'))
    const rule = style.match(/\.company-conditions__count\s*\{([^}]*)\}/)?.[1] ?? ''

    expect(rule).toMatch(/display:\s*flex/)
    expect(rule).toMatch(/justify-content:\s*space-between/)
    expect(rule).toMatch(/align-items:\s*center/)
    expect(rule).toMatch(/flex-wrap:\s*wrap/)
    expect(style).toMatch(
      /\.company-conditions__count\s+\.ui-more-link\s*\{[^}]*margin-left:\s*auto/,
    )
  })

  it('[4] 회색 바탕 · 여백은 그대로다', () => {
    const style = viewSource.slice(viewSource.indexOf('<style'))
    const rule = style.match(/\.company-conditions__count\s*\{([^}]*)\}/)?.[1] ?? ''

    expect(rule).toMatch(/padding:\s*12px 16px/)
    expect(rule).toMatch(/background:\s*var\(--bg\)/)
  })
})
