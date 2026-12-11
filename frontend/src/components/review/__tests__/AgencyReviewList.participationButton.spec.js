import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getParticipationCandidates } from '@/api/agencies'
import { getProfile } from '@/api/companies'
import { getAgencyReviews } from '@/api/reviews'
import AgencyReviewList from '@/components/review/AgencyReviewList.vue'

vi.mock('@/api/reviews')
vi.mock('@/api/companies', () => ({ getProfile: vi.fn() }))
vi.mock('@/api/agencies', () => ({
  getParticipationCandidates: vi.fn(),
  confirmParticipation: vi.fn(),
}))

// FR-REVIEW-04.8: 참가가 확인되지 않은 내 리뷰 줄의 「참가 확인」 단추 · 사업자번호 안내
const review = (id, over = {}) => ({
  reviewId: id,
  ratingChange: 4,
  ratingPayment: 5,
  ratingCommunication: 3,
  content: `내용 ${id}`,
  createdAt: '2026-12-01T10:00:00+09:00',
  updatedAt: '2026-12-01T10:00:00+09:00',
  mine: false,
  author: { companyId: 7, companyName: '○○건설', withdrawn: false },
  ...over,
})
const participation = { bidNo: 'B1', bidTitle: '청사 보수 공사', otherCount: 0 }
const NOTE = '회사 프로필에 사업자번호를 넣으면 참가를 확인할 수 있습니다'

let wrapper
async function mountList(items) {
  getAgencyReviews.mockResolvedValue({ items, page: 1, size: 8, totalCount: items.length })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:p(.*)*', component: { render: () => null } }],
  })
  wrapper = mount(AgencyReviewList, {
    props: { agencyCode: '7010000' },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  await flushPromises()
}
const rows = () => wrapper.findAll('li.agency-reviews__row')

describe('FR-REVIEW-04.8 기관 리뷰 목록 참가 확인 단추', () => {
  beforeEach(() => {
    vi.mocked(getProfile).mockReset()
    vi.mocked(getParticipationCandidates).mockReset()
    vi.mocked(getParticipationCandidates).mockReturnValue(new Promise(() => {}))
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener: () => {},
      removeEventListener: () => {},
    })
  })
  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  it('사업자번호가 있으면 확인 안 된 내 리뷰에만 단추가 있고, 눌러도 줄이 펼쳐지지 않는다. 프로필은 한 번만 부른다', async () => {
    vi.mocked(getProfile).mockResolvedValue({ businessNo: '1234567890' })
    await mountList([
      review(11, { mine: true }),
      review(12, { mine: true, participation }),
      review(13, { mine: true }),
      review(14),
    ])

    expect(getProfile).toHaveBeenCalledTimes(1)
    expect(rows().map((row) => row.find('.agency-reviews__participate').exists())).toEqual([
      true,
      false,
      true,
      false,
    ])
    expect(rows()[0].find('.agency-reviews__participate').text()).toBe('참가 확인')
    expect(wrapper.text()).not.toContain(NOTE)

    await rows()[0].find('.agency-reviews__participate').trigger('click')
    await flushPromises()
    expect(rows()[0].find('.agency-reviews__detail').isVisible()).toBe(false)
  })

  it.each([[null], ['  ']])(
    '사업자번호가 %j이면 단추 대신 안내가 있고, 안내를 눌러도 펼쳐지지 않는다',
    async (businessNo) => {
      vi.mocked(getProfile).mockResolvedValue({ businessNo })
      await mountList([review(11, { mine: true })])

      expect(wrapper.find('.agency-reviews__participate').exists()).toBe(false)
      expect(rows()[0].text()).toContain(NOTE)

      await rows()[0].find('.agency-reviews__no-business-no').trigger('click')
      expect(rows()[0].find('.agency-reviews__detail').isVisible()).toBe(false)
    },
  )

  it('프로필을 불러오는 중이면 단추 · 안내가 모두 없고, 실패하면 단추를 보인다', async () => {
    let fail
    vi.mocked(getProfile).mockReturnValue(
      new Promise((_, reject) => {
        fail = reject
      }),
    )
    await mountList([review(11, { mine: true })])

    expect(wrapper.find('.agency-reviews__participate').exists()).toBe(false)
    expect(wrapper.text()).not.toContain(NOTE)

    fail(new ApiError({ code: 'NETWORK_ERROR', message: '', status: 0 }))
    await flushPromises()
    expect(wrapper.find('.agency-reviews__participate').exists()).toBe(true)
    expect(wrapper.text()).not.toContain(NOTE)
  })

  it('확인 안 된 내 리뷰가 없으면 프로필을 부르지 않는다', async () => {
    await mountList([review(11, { mine: true, participation }), review(12)])

    expect(getProfile).not.toHaveBeenCalled()
    expect(wrapper.find('.agency-reviews__participate').exists()).toBe(false)
  })
})
