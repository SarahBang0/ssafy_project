// FR-BOARD-03.5 글 속 「연결된 공고」 카드 (BOARD.md FR-BOARD-03.5 수용 기준 1~3 · 프론트 정한 것 2026-12-09)
import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import PostBidCard from '@/components/posts/PostBidCard.vue'

// 고정 시각 (KST 2026-12-04 10:00)
const NOW = new Date('2026-12-04T10:00:00+09:00')

function bid(overrides = {}) {
  return {
    bidNoticeNo: 'R26BK01736987',
    title: '2026 스마트 민원 안내 시스템 구축 용역',
    demandAgencyName: '서울특별시교육청',
    estimatedPrice: 120_000_000,
    budgetAmount: 132_000_000,
    closeAt: '2026-12-05T18:00:00+09:00',
    status: 'ACTIVE',
    ...overrides,
  }
}

function mountCard(props) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:pathMatch(.*)*', component: { template: '<p />' } }],
  })
  return mount(PostBidCard, { props: { now: NOW, ...props }, global: { plugins: [router] } })
}

// 칸 사이 간격은 CSS gap이라 글자에는 공백이 없다. 공백을 모두 빼고 비교한다 (PostDetailView.spec과 같다).
const norm = (text) => text.replace(/\s+/g, '')

describe('FR-BOARD-03.5 PostBidCard', () => {
  // FR-BOARD-01.14 C6: 「공고 보기 ›」는 뺐다 (카드 전체가 링크라서)
  it('카드 전체가 /bids/<bidNoticeNo> 링크이고 제목 · 「연결된 공고」가 있고 「공고 보기」는 없다', () => {
    const wrapper = mountCard({ bid: bid() })
    const link = wrapper.get('[data-testid="post-bid-card"]')
    expect(link.element.tagName).toBe('A')
    expect(link.attributes('href')).toBe('/bids/R26BK01736987')
    expect(link.text()).toContain('2026 스마트 민원 안내 시스템 구축 용역')
    expect(link.text()).toContain('연결된 공고')
    expect(link.text()).not.toContain('공고 보기')
  })

  it('정보 줄은 「수요기관 · 추정가격 · 마감」이고 D-day 칩이 보인다', () => {
    const wrapper = mountCard({ bid: bid() })
    expect(norm(wrapper.get('[data-testid="post-bid-meta"]').text())).toBe(
      norm('서울특별시교육청 · 추정가격 1억 2,000만원 · 마감 12/05 (토) 18:00'),
    )
    expect(wrapper.text()).toContain('D-1')
    expect(wrapper.find('[data-testid="post-bid-state"]').exists()).toBe(false)
  })

  it('추정가격이 없으면 배정예산을 쓴다 (공고 목록과 같은 코드)', () => {
    const wrapper = mountCard({ bid: bid({ estimatedPrice: null }) })
    expect(wrapper.get('[data-testid="post-bid-meta"]').text()).toContain('배정예산 1억 3,200만원')
  })

  it('금액 두 칸이 모두 없거나 1원 이하면 금액 칸과 그 구분점을 뺀다', () => {
    for (const [estimatedPrice, budgetAmount] of [
      [null, null],
      [1, 0],
    ]) {
      const wrapper = mountCard({ bid: bid({ estimatedPrice, budgetAmount }) })
      expect(norm(wrapper.get('[data-testid="post-bid-meta"]').text())).toBe(
        norm('서울특별시교육청 · 마감 12/05 (토) 18:00'),
      )
      expect(wrapper.text()).not.toContain('미공개')
    }
  })

  it('수요기관 · 마감이 없으면 그 칸과 구분점을 뺀다 (D-day 칩도 없다)', () => {
    const wrapper = mountCard({ bid: bid({ demandAgencyName: null, closeAt: null }) })
    expect(norm(wrapper.get('[data-testid="post-bid-meta"]').text())).toBe(
      norm('추정가격 1억 2,000만원'),
    )
    expect(wrapper.text()).not.toContain('미정')
    expect(wrapper.text()).not.toMatch(/D-/)
  })

  it('세 칸이 모두 없으면 정보 줄이 없다', () => {
    const wrapper = mountCard({
      bid: bid({ demandAgencyName: '', estimatedPrice: null, budgetAmount: null, closeAt: null }),
    })
    expect(wrapper.find('[data-testid="post-bid-meta"]').exists()).toBe(false)
  })

  it('마감이 지났으면 D-day 자리에 회색 「마감」', () => {
    const wrapper = mountCard({ bid: bid({ closeAt: '2026-12-04T09:59:00+09:00' }) })
    const state = wrapper.get('[data-testid="post-bid-state"]')
    expect(state.text()).toBe('마감')
    expect(state.classes()).toContain('ui-chip--mute')
  })

  it('취소된 공고는 마감 전이어도 회색 「취소됨」이고, 마감이 지났어도 「취소됨」이 먼저다', () => {
    for (const closeAt of ['2026-12-05T18:00:00+09:00', '2026-12-01T18:00:00+09:00']) {
      const wrapper = mountCard({ bid: bid({ status: 'CANCELED', closeAt }) })
      const state = wrapper.get('[data-testid="post-bid-state"]')
      expect(state.text()).toBe('취소됨')
      expect(state.classes()).toContain('ui-chip--mute')
      expect(wrapper.text()).not.toMatch(/D-\d/)
    }
  })

  it('마감 판단은 주입한 시각 기준이다 (마감 1분 전은 D-day)', () => {
    const wrapper = mountCard({
      bid: bid({ closeAt: '2026-12-04T10:01:00+09:00' }),
    })
    expect(wrapper.text()).toContain('D-day')
    expect(wrapper.find('[data-testid="post-bid-state"]').exists()).toBe(false)
  })

  it('bid가 null이거나 공고번호가 없으면 아무것도 그리지 않는다', () => {
    for (const value of [null, bid({ bidNoticeNo: null }), bid({ bidNoticeNo: '' })]) {
      const wrapper = mountCard({ bid: value })
      expect(wrapper.find('[data-testid="post-bid-card"]').exists()).toBe(false)
      expect(wrapper.text()).toBe('')
    }
  })
})
