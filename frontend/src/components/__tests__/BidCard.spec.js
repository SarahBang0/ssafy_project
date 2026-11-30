import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import BidCard from '@/components/BidCard.vue'

const NOW = new Date('2026-12-03T10:00:00+09:00')

const sampleBid = {
  bidNoticeNo: 'R26BK01774739',
  bidNoticeOrd: '000',
  title: '2026년 스마트 민원 안내 시스템 구축 용역',
  demandAgencyName: '○○광역시 ○○구',
  estimatedPrice: 120000000,
  budgetAmount: null,
  closeAt: '2026-12-03T17:00:00+09:00',
  noticeKind: '등록공고',
  isNegotiation: false,
  watched: false,
}

let router

beforeEach(async () => {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids/:bidNo', component: { template: '<div />' } },
    ],
  })
  router.push('/')
  await router.isReady()
})

afterEach(() => {
  vi.useRealTimers()
})

function mountCard(bidOverrides = {}, props = {}) {
  return mount(BidCard, {
    props: { bid: { ...sampleBid, ...bidOverrides }, now: NOW, ...props },
    global: { plugins: [router] },
  })
}

describe('BidCard', () => {
  it('now를 주지 않으면 현재 시각으로 D-day와 마감 줄을 만든다', () => {
    vi.useFakeTimers()
    vi.setSystemTime(new Date('2026-12-03T10:00:00+09:00'))
    const wrapper = mount(BidCard, {
      props: { bid: { ...sampleBid, closeAt: '2026-12-04T10:00:00+09:00' } },
      global: { plugins: [router] },
    })

    expect(wrapper.text()).toContain('D-1')
    expect(wrapper.text()).toContain('마감 12/04 (금) 10:00')
  })

  it('공고명·수요기관·금액 줄·마감 줄을 보여 준다', () => {
    const wrapper = mountCard()

    expect(wrapper.text()).toContain('2026년 스마트 민원 안내 시스템 구축 용역')
    expect(wrapper.text()).toContain('○○광역시 ○○구')
    expect(wrapper.text()).toContain('추정가격 1억 2,000만원')
    expect(wrapper.text()).toContain('마감 12/03 (목) 17:00')
  })

  it.each([
    ['2026-12-03T17:00:00+09:00', 'D-day'],
    ['2026-12-04T10:00:00+09:00', 'D-1'],
    ['2026-12-03T09:59:00+09:00', '마감'],
  ])('마감 %s이면 D-day 배지는 「%s」다', (closeAt, expected) => {
    const wrapper = mountCard({ closeAt })

    const chips = wrapper.findAll('.v-chip').map((chip) => chip.text())
    expect(chips).toContain(expected)
  })

  // 마감 임박 = D-3 이내 (BID.md FR-BID-01 정한 것 2번). 홈 「마감 임박」 기준이 바뀌면 여기도 바뀐다.
  it.each([
    ['2026-12-03T17:00:00+09:00', 'D-day', 'bg-error'],
    ['2026-12-06T10:00:00+09:00', 'D-3', 'bg-error'],
    ['2026-12-07T10:00:00+09:00', 'D-4', 'text-primary'],
    ['2026-12-03T09:59:00+09:00', '마감', 'text-grey'],
  ])(
    '마감 %s이면 「%s」 배지에 %s 클래스가 붙는다 (D-3 이내만 빨강)',
    (closeAt, label, colorClass) => {
      const wrapper = mountCard({ closeAt })

      const ddayChip = wrapper.findAll('.v-chip')[0]
      expect(ddayChip.text()).toBe(label)
      expect(ddayChip.classes()).toContain(colorClass)
    },
  )

  it('closeAt이 null이면 D-day 배지는 없고 「마감일 미정」이 보인다', () => {
    const wrapper = mountCard({ closeAt: null })

    const chips = wrapper.findAll('.v-chip').map((chip) => chip.text())
    expect(chips).toEqual(['등록공고'])
    expect(wrapper.text()).toContain('마감일 미정')
  })

  it('종류 배지는 noticeKind를 그대로 보여 주고 null이면 배지가 없다', () => {
    const withKind = mountCard({ noticeKind: '등록공고' })
    expect(withKind.findAll('.v-chip').map((chip) => chip.text())).toContain('등록공고')

    const withoutKind = mountCard({ noticeKind: null })
    expect(withoutKind.findAll('.v-chip').map((chip) => chip.text())).toEqual(['D-day'])
  })

  it('「협상」 배지는 isNegotiation이 true일 때만 보인다', () => {
    const negotiation = mountCard({ isNegotiation: true })
    expect(negotiation.findAll('.v-chip').map((chip) => chip.text())).toContain('협상')

    const normal = mountCard({ isNegotiation: false })
    expect(normal.text()).not.toContain('협상')
  })

  it('demandAgencyName이 null이면 수요기관 줄이 없다', () => {
    const wrapper = mountCard({ demandAgencyName: null })

    expect(wrapper.find('.bid-card__agency').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('○○광역시')
  })

  it('공고명은 /bids/<bidNoticeNo>로 가는 링크이고 누르면 그 경로로 이동한다', async () => {
    const wrapper = mountCard()

    const link = wrapper.find('a')
    expect(link.attributes('href')).toBe('/bids/R26BK01774739')
    expect(link.text()).toBe('2026년 스마트 민원 안내 시스템 구축 용역')

    await link.trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.path).toBe('/bids/R26BK01774739')
  })

  it('watched가 false면 빈 하트·「찜하기」, true면 찬 하트·「찜 해제」다', () => {
    const notWatched = mountCard({ watched: false })
    const emptyButton = notWatched.find('button[aria-label="찜하기"]')
    expect(emptyButton.exists()).toBe(true)
    expect(emptyButton.find('.mdi-heart-outline').exists()).toBe(true)
    expect(emptyButton.find('.mdi-heart').exists()).toBe(false)

    const watched = mountCard({ watched: true })
    const filledButton = watched.find('button[aria-label="찜 해제"]')
    expect(filledButton.exists()).toBe(true)
    expect(filledButton.find('.mdi-heart').exists()).toBe(true)
    expect(filledButton.find('.mdi-heart-outline').exists()).toBe(false)
  })

  it('하트를 누르면 toggle-watch가 bidNoticeNo와 함께 한 번 올라오고 경로는 그대로다', async () => {
    const wrapper = mountCard()

    await wrapper.find('button[aria-label="찜하기"]').trigger('click')
    await flushPromises()

    expect(wrapper.emitted('toggle-watch')).toEqual([['R26BK01774739']])
    expect(router.currentRoute.value.path).toBe('/')
  })
})
