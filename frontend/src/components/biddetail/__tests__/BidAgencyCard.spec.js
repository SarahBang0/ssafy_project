import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
import { getAgency } from '@/api/agencies'
import BidAgencyCard from '@/components/biddetail/BidAgencyCard.vue'

vi.mock('@/api/agencies')

// FR-BID-03.16 공고 상세 기관 요약 카드 (디자이너 검수 2차, 시안 377:4873). 응답은 07 「기관 상세」 모양.
const agency = (over = {}) => ({
  agencyCode: '7010001',
  agencyName: '서울특별시교육청',
  reviewSummary: {
    reviewCount: 18,
    companyCount: 9,
    averages: { change: 4.1, payment: 4.6, communication: 3.9 },
  },
  openBids: { items: [], totalCount: 2 },
  recentBids: { items: [], totalCount: 42 },
  ...over,
})

let wrapper
beforeEach(() => {
  vi.mocked(getAgency).mockReset()
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

async function mountCard(agencyCode = '7010001') {
  wrapper = mount(BidAgencyCard, {
    props: { agencyCode },
    global: { stubs: { RouterLink: RouterLinkStub } },
  })
  await flushPromises()
  return wrapper
}

const stat = (w, key) => w.find(`[data-testid="bid-agency-${key}"]`)

describe('BidAgencyCard (FR-BID-03.16)', () => {
  it('기관 코드로 한 번 불러 기관명(기관 상세 링크) · 진행 중 · 리뷰 · 대금 지급을 보인다', async () => {
    vi.mocked(getAgency).mockResolvedValue(agency())
    const w = await mountCard()

    expect(getAgency).toHaveBeenCalledTimes(1)
    expect(getAgency).toHaveBeenCalledWith('7010001')
    const link = w.findComponent(RouterLinkStub)
    expect(link.text()).toBe('서울특별시교육청')
    expect(link.props('to')).toBe('/agencies/7010001')
    expect(stat(w, 'open').text()).toBe('진행 중2건')
    expect(stat(w, 'reviews').text()).toBe('리뷰18건')
    expect(stat(w, 'payment').text()).toBe('대금 지급4.6')
  })

  it('리뷰가 없으면 리뷰 0건 · 대금 지급 「-」(평균 null)', async () => {
    vi.mocked(getAgency).mockResolvedValue(
      agency({
        reviewSummary: {
          reviewCount: 0,
          companyCount: 0,
          averages: { change: null, payment: null, communication: null },
        },
      }),
    )
    const w = await mountCard()

    expect(stat(w, 'reviews').text()).toBe('리뷰0건')
    expect(stat(w, 'payment').text()).toBe('대금 지급-')
  })

  it('시안의 「최근 1년 공고」 · 「리뷰 평균」은 셀 API가 없어 없다', async () => {
    vi.mocked(getAgency).mockResolvedValue(agency())
    const w = await mountCard()

    expect(w.text()).not.toContain('최근 1년')
    expect(w.text()).not.toContain('리뷰 평균')
  })

  it('기관 코드가 없으면 부르지 않고 카드도 없다', async () => {
    const w = await mountCard(null)

    expect(getAgency).not.toHaveBeenCalled()
    expect(w.find('[data-testid="bid-agency-card"]').exists()).toBe(false)
  })

  it('부르는 중이면 카드가 없다', async () => {
    vi.mocked(getAgency).mockReturnValue(new Promise(() => {}))
    const w = await mountCard()
    expect(w.find('[data-testid="bid-agency-card"]').exists()).toBe(false)
  })

  it('실패(404)면 카드가 없다', async () => {
    vi.mocked(getAgency).mockRejectedValueOnce(
      new ApiError({ code: 'AGENCY_NOT_FOUND', status: 404, message: 'x' }),
    )
    const w = await mountCard()
    expect(w.find('[data-testid="bid-agency-card"]').exists()).toBe(false)
  })
})
