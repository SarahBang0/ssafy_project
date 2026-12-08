import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import BidRow from '@/components/BidRow.vue'

// FR-BID-02.22 [4] 공고 한 줄 (확정 시안 B1): D-day · 협상 · 「변경됨」 · 제목 · 기관 · 공고번호 · 금액 · 마감 · 하트, 「등록공고」 배지 없음
const NOW = new Date('2026-12-03T10:00:00+09:00')
const BID = {
  bidNoticeNo: 'R26BK00000001',
  bidNoticeOrd: '000',
  title: '스마트 행정 시스템 구축',
  demandAgencyName: '○○광역시',
  estimatedPrice: 120000000,
  budgetAmount: null,
  closeAt: '2026-12-05T10:00:00+09:00',
  noticeKind: '등록공고',
  isNegotiation: true,
  watched: false,
}

function mountRow(props = {}) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:p(.*)*', component: { template: '<div />' } }],
  })
  return mount(BidRow, { props: { bid: BID, now: NOW, ...props }, global: { plugins: [router] } })
}

describe('BidRow (FR-BID-02.22)', () => {
  it('[4] 제목 링크 · 기관 · 공고번호 · 금액 · 마감 · D-day · 협상이 보이고 「등록공고」는 없다', () => {
    const w = mountRow()

    expect(w.find('h3 a').attributes('href')).toBe('/bids/R26BK00000001')
    expect(w.find('h3').text()).toBe('스마트 행정 시스템 구축')
    expect(w.text()).toContain('○○광역시')
    expect(w.text()).toContain('공고번호 R26BK00000001')
    expect(w.find('.bid-row__price-label').text()).toBe('추정가격')
    expect(w.find('.bid-row__price').text()).toBe('1억 2,000만원')
    expect(w.find('.bid-row__deadline').text()).toContain('마감 12/05')
    const chips = w.findAll('.ui-chip').map((c) => c.text())
    expect(chips).toEqual(['D-2', '협상'])
    expect(w.text()).not.toContain('등록공고')
  })

  it('[4] 금액이 없으면 이름 없이 「금액 미공개」 하나다', () => {
    const w = mountRow({ bid: { ...BID, estimatedPrice: null } })

    expect(w.find('.bid-row__price-label').exists()).toBe(false)
    expect(w.find('.bid-row__price').text()).toBe('금액 미공개')
  })

  it('[4] changed면 「변경됨」 링크가 상세의 변경 내역으로 간다', () => {
    const w = mountRow({ changed: true })

    const badge = w.find('a[aria-label="변경됨, 변경 내역 보기"]')
    expect(badge.attributes('href')).toBe('/bids/R26BK00000001#bid-changes')
  })

  it('[4] 하트를 누르면 공고번호로 toggle-watch, 찜이면 「찜 해제」 라벨', async () => {
    const w = mountRow({ watched: true })

    const heart = w.find('.bid-row__heart')
    expect(heart.attributes('aria-label')).toBe('찜 해제')
    await heart.trigger('click')
    expect(w.emitted('toggle-watch')).toEqual([['R26BK00000001']])
  })

  it('맞춤 점수가 1 이상이면 「n개 일치」, 0이면 없다', () => {
    expect(mountRow({ score: 2 }).text()).toContain('2개 일치')
    expect(mountRow({ score: 0 }).text()).not.toContain('개 일치')
  })
})
