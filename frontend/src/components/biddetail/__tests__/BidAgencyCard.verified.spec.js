import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { getAgency } from '@/api/agencies'
import BidAgencyCard from '@/components/biddetail/BidAgencyCard.vue'

vi.mock('@/api/agencies')

// FR-REVIEW-04.10 (D-106): 참가가 확인된 리뷰가 없으면 「리뷰」 칸이 그렇게 알린다
const agency = (summary) => ({
  agencyCode: '7010001',
  agencyName: '서울특별시교육청',
  reviewSummary: {
    reviewCount: 3,
    companyCount: 0,
    averages: { change: null, payment: null, communication: null, overall: null },
    ...summary,
  },
  openBids: { items: [], totalCount: 2 },
  recentBids: { items: [], totalCount: 42 },
})

let wrapper
beforeEach(() => {
  vi.mocked(getAgency).mockReset()
})
afterEach(() => wrapper?.unmount())

async function reviewsText(summary) {
  vi.mocked(getAgency).mockResolvedValue(agency(summary))
  wrapper = mount(BidAgencyCard, {
    props: { agencyCode: '7010001' },
    global: { stubs: { RouterLink: RouterLinkStub } },
  })
  await flushPromises()
  return wrapper.find('[data-testid="bid-agency-reviews"]').text()
}

describe('BidAgencyCard 참가 확인 리뷰 (FR-REVIEW-04.10)', () => {
  it('확인된 리뷰가 0개이고 리뷰가 있으면 「n건 · 참가 확인 리뷰 없음」, 평균 · 대금 지급은 「-」', async () => {
    expect(await reviewsText({ verifiedCount: 0 })).toBe('리뷰3건 · 참가 확인 리뷰 없음')
    expect(wrapper.find('[data-testid="bid-agency-overall"]').text()).toBe('리뷰 평균-')
    expect(wrapper.find('[data-testid="bid-agency-payment"]').text()).toBe('대금 지급-')
  })

  it('verifiedCount 키가 없거나 0보다 크면 지금처럼 「n건」', async () => {
    expect(await reviewsText({})).toBe('리뷰3건')
    wrapper.unmount()
    expect(await reviewsText({ verifiedCount: 2 })).toBe('리뷰3건')
  })
})
