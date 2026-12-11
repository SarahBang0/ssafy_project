import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import ReviewTabView from '@/views/posts/ReviewTabView.vue'

// FR-REVIEW-04.9: 기관 리뷰 탭 카드의 참가 배지 (대표 1개)
vi.mock('@/api/http', () => ({ default: { get: vi.fn() } }))

const get = vi.mocked(http.get)

const review = (id, over = {}) => ({
  reviewId: id,
  agencyCode: `A${id}`,
  agencyName: `기관${id}`,
  ratingChange: 4,
  ratingPayment: 4,
  ratingCommunication: 4,
  summaryLine: `한 줄 ${id}`,
  author: { companyId: 3, companyName: '다온시스템', withdrawn: false },
  mine: false,
  createdAt: '2026-12-03T10:00:00+09:00',
  updatedAt: '2026-12-03T10:00:00+09:00',
  ...over,
})

let wrapper

describe('FR-REVIEW-04.9 기관 리뷰 탭 배지', () => {
  beforeEach(() => get.mockReset())
  afterEach(() => wrapper?.unmount())

  it('participation이 있는 카드에 배지 1개, null 카드에는 없다', async () => {
    get.mockResolvedValue({
      items: [
        review(1, { participation: { bidNo: 'B1', bidTitle: '청사 보수 공사', otherCount: 0 } }),
        review(2, { participation: null }),
      ],
      page: 1,
      size: 8,
      totalCount: 2,
    })
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/posts', name: 'posts', component: ReviewTabView },
        { path: '/agencies/:agencyCode', component: { template: '<p />' } },
        { path: '/companies/:companyId', component: { template: '<p />' } },
      ],
    })
    await router.push('/posts?tab=reviews')
    wrapper = mount(RouterView, { global: { plugins: [router] } })
    await flushPromises()

    const badges = wrapper.findAll('.participation-badge')
    expect(badges).toHaveLength(1)
    expect(badges[0].text()).toBe('입찰 참가 · 청사 보수 공사')
    const rows = wrapper.findAll('li')
    expect(rows[0].find('.participation-badge').exists()).toBe(true)
    expect(rows[1].find('.participation-badge').exists()).toBe(false)
  })
})
