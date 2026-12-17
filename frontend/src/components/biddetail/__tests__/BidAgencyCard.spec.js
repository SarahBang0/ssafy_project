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

async function mountCard(agencyCode = '7010001', extra = {}) {
  wrapper = mount(BidAgencyCard, {
    props: { agencyCode, ...extra },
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

  // FR-BID-03.18이 03.16 5번(「최근 1년 공고」 · 「리뷰 평균」은 넣지 않는다)을 대신한다 (BID.md 03.18 2번).
  // 그래서 「두 칸이 없다」 대신 「키가 없으면 최근 1년 칸은 없고, 평균이 없으면 「-」」를 본다.
  it('서버가 두 값을 주지 않으면 「최근 1년 공고」 칸은 없고 「리뷰 평균」은 「-」', async () => {
    vi.mocked(getAgency).mockResolvedValue(agency())
    const w = await mountCard()

    expect(w.text()).not.toContain('최근 1년')
    expect(stat(w, 'recent-year').exists()).toBe(false)
    expect(stat(w, 'overall').text()).toBe('리뷰 평균-')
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

// FR-BID-03.18 기관 카드 두 값 (BID.md 03.18 2번, 서버 REVIEW-01.10 · 03.4 모양)
describe('BidAgencyCard 최근 1년 공고 · 리뷰 평균 (FR-BID-03.18)', () => {
  const withValues = (recentYearBidCount, overall, payment = 4.6) =>
    agency({
      recentYearBidCount,
      reviewSummary: {
        reviewCount: 18,
        companyCount: 9,
        averages: { change: 4.1, payment, communication: 3.9, overall },
      },
    })

  it('칸 순서는 시안대로 최근 1년 공고 · 진행 중 · 리뷰 · 리뷰 평균 · 대금 지급', async () => {
    vi.mocked(getAgency).mockResolvedValue(withValues(42, 4.3))
    const w = await mountCard()

    expect(w.findAll('.bid-agency__label').map((label) => label.text())).toEqual([
      '최근 1년 공고',
      '진행 중',
      '리뷰',
      '리뷰 평균',
      '대금 지급',
    ])
    expect(stat(w, 'recent-year').text()).toBe('최근 1년 공고42건')
    expect(stat(w, 'overall').text()).toBe('리뷰 평균4.3')
  })

  it('최근 1년 공고가 0이면 「0건」', async () => {
    vi.mocked(getAgency).mockResolvedValue(withValues(0, 4.3))
    const w = await mountCard()

    expect(stat(w, 'recent-year').text()).toBe('최근 1년 공고0건')
  })

  it('리뷰 평균은 소수 한 자리(4 → 「4.0」)', async () => {
    vi.mocked(getAgency).mockResolvedValue(withValues(5, 4))
    const w = await mountCard()
    expect(stat(w, 'overall').text()).toBe('리뷰 평균4.0')
  })

  it('리뷰가 없어 overall이 null이면 「-」이고 다른 칸은 그대로', async () => {
    vi.mocked(getAgency).mockResolvedValue(
      agency({
        recentYearBidCount: 7,
        reviewSummary: {
          reviewCount: 0,
          companyCount: 0,
          averages: { change: null, payment: null, communication: null, overall: null },
        },
      }),
    )
    const w = await mountCard()

    expect(stat(w, 'overall').text()).toBe('리뷰 평균-')
    expect(stat(w, 'payment').text()).toBe('대금 지급-')
    expect(stat(w, 'recent-year').text()).toBe('최근 1년 공고7건')
    expect(stat(w, 'reviews').text()).toBe('리뷰0건')
  })

  it('recentYearBidCount가 null이면 그 칸만 숨긴다', async () => {
    vi.mocked(getAgency).mockResolvedValue(withValues(null, 4.3))
    const w = await mountCard()

    expect(stat(w, 'recent-year').exists()).toBe(false)
    expect(stat(w, 'open').text()).toBe('진행 중2건')
    expect(stat(w, 'overall').text()).toBe('리뷰 평균4.3')
  })
})

// FR-BID-03.19 1번(배포 검수 42): 숫자 칸은 처음에 접혀 있고 「펼치기」 · 「접기」로 연다 · 닫는다
describe('BidAgencyCard 접기 · 펼치기 (FR-BID-03.19)', () => {
  it('처음에는 접혀 있고(기관명만 보임), 펼치기를 누르면 숫자 칸이 보이고 다시 누르면 접힌다', async () => {
    vi.mocked(getAgency).mockResolvedValue(agency())
    const wrapper = await mountCard()
    const toggle = wrapper.find('[data-testid="bid-agency-toggle"]')
    const stats = wrapper.find('#bid-agency-stats')
    const shown = () => stats.element.style.display !== 'none'

    expect(toggle.attributes('aria-expanded')).toBe('false')
    expect(toggle.attributes('aria-controls')).toBe('bid-agency-stats')
    expect(toggle.text()).toBe('기관 정보 펼치기')
    expect(shown()).toBe(false)

    await toggle.trigger('click')
    expect(toggle.attributes('aria-expanded')).toBe('true')
    expect(toggle.text()).toBe('접기')
    expect(shown()).toBe(true)

    await toggle.trigger('click')
    expect(shown()).toBe(false)
  })

  // 12/10 예진 결정 5: 제목 줄 오른쪽 화살표(펼치면 돌아감), 제목 줄 빈 곳을 눌러도 펼침, 기관명 링크는 펼치지 않음
  it('제목 줄 빈 곳을 누르면 펼치고 화살표가 돌며, 기관명 링크를 누르면 펼치지 않는다', async () => {
    vi.mocked(getAgency).mockResolvedValue(agency())
    const wrapper = await mountCard()
    const head = wrapper.find('[data-testid="bid-agency-head"]')
    const toggle = wrapper.find('[data-testid="bid-agency-toggle"]')
    const arrow = () => wrapper.find('[data-testid="bid-agency-arrow"]')

    expect(head.element.contains(toggle.element)).toBe(true)
    expect(arrow().classes()).not.toContain('bid-agency__arrow--open')

    await wrapper.find('.bid-agency__name').trigger('click')
    expect(toggle.attributes('aria-expanded')).toBe('false')

    await head.trigger('click')
    expect(toggle.attributes('aria-expanded')).toBe('true')
    expect(arrow().classes()).toContain('bid-agency__arrow--open')

    await head.trigger('click')
    expect(toggle.attributes('aria-expanded')).toBe('false')
  })
})

// FR-BID-03.22 3번(3차 검수 Z1): 제목 아래 줄에서 옮겨 온 공고번호가 기관명 바로 오른쪽에 작은 글자로 있다
describe('BidAgencyCard 공고번호 (FR-BID-03.22)', () => {
  it('공고번호가 기관명 링크 바로 뒤에 「공고번호 R26…」로 있고 기관 링크는 하나다', async () => {
    vi.mocked(getAgency).mockResolvedValue(agency())
    const w = await mountCard('7010001', { bidNoticeNo: 'R26BK01736987' })

    const title = w.find('.bid-agency__title')
    expect([...title.element.children].map((el) => el.className)).toEqual([
      expect.any(String),
      'bid-agency__no',
    ])
    expect(w.find('[data-testid="bid-agency-no"]').text()).toBe('공고번호 R26BK01736987')
    expect(w.findAllComponents(RouterLinkStub)).toHaveLength(1)
  })

  it('공고번호를 안 주면 그 글자가 없다', async () => {
    vi.mocked(getAgency).mockResolvedValue(agency())
    const w = await mountCard()

    expect(w.find('[data-testid="bid-agency-no"]').exists()).toBe(false)
  })
})
