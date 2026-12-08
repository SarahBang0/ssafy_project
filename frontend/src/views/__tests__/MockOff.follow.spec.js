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

  it('회사 화면은 가짜 데이터 스위치와 상관없이 서버 카드를 부르고 「준비 중입니다」가 없다 (FR-FOLLOW-01.5)', async () => {
    const card = vi.spyOn(companyCards, 'getCompanyCard').mockResolvedValue({
      companyId: 3,
      companyName: '다온',
      industry: null,
      regionName: null,
      scale: null,
      directProduction: null,
      licenses: [],
      joinedAt: '2026-11-03T10:00:00+09:00',
      followerCount: 0,
      followingCount: 0,
      following: false,
    })
    const empty = { items: [], page: 1, size: 20, totalCount: 0 }
    vi.spyOn(companyCards, 'getCompanyPosts').mockResolvedValue(empty)
    vi.spyOn(companyCards, 'getCompanyReviews').mockResolvedValue(empty)
    await mountAt('/companies/3')

    expect(card).toHaveBeenCalledWith(3)
    expect(wrapper.find('[data-testid="not-ready"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="mock-note"]').exists()).toBe(false)
    expect(wrapper.find('h1').text()).toContain('다온')
  })

  it('관심 기업은 가짜 데이터 스위치와 상관없이 서버 목록을 부르고 「준비 중입니다」가 없다 (FR-FOLLOW-01.6)', async () => {
    const empty = { items: [], page: 1, size: 20, totalCount: 0 }
    const mine = vi.spyOn(companyCards, 'getMyFollowing').mockResolvedValue(empty)
    const theirs = vi.spyOn(companyCards, 'getMyFollowers').mockResolvedValue(empty)
    await mountAt('/me/follows')

    expect(mine).toHaveBeenCalled()
    expect(theirs).toHaveBeenCalled()
    expect(wrapper.find('[data-testid="not-ready"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="mock-note"]').exists()).toBe(false)
    expect(wrapper.find('[data-tab="following"]').exists()).toBe(true)
  })
})
