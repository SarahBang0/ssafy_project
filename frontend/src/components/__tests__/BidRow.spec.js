import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import BidRow from '@/components/BidRow.vue'

// FR-MATCH-02.6 M1(1.5차): 「n개 일치」와 칩 묶음이 왼쪽 칸 · 정보 줄에서 제목 바로 위 한 줄(.bid-row__match)로 옮겨 위치 기대값을 고침.
//   개수 · 칩 개수 · 0개면 없음 검사는 그대로다.
// FR-BID-01.64 바뀜 2(피그마 33, 요구사항 변경): 맞춤 줄은 「n개 일치」 줄과 공고번호가 없고, 맞은 조건은 기관 이름 옆 「#AI」 글자다.
//   「n개 일치」 · .bid-row__match · bid-row--score를 기대하던 세 검사를 새 모양으로 고쳤다.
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
    // FR-BID-03.24 (#1588): 「협상」 → 「협상 계약」
    expect(chips).toEqual(['D-2', '협상 계약'])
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

  it('맞춤 줄은 「n개 일치」가 없다 (맞은 조건이 있어도 0개여도, 01.64 바뀜 2)', () => {
    expect(mountRow({ matchedKeywords: ['AI', '클라우드'] }).text()).not.toContain('개 일치')
    expect(mountRow({ matchedKeywords: [] }).text()).not.toContain('개 일치')
  })
})

// FR-MYPAGE-01.13 (디자이너 검수 2차): 줄은 3칸. 왼쪽 칸에 D-day(맞춤이면 아래 「n개 일치」),
// 가운데 칩과 제목이 한 줄(칩을 제목 위 따로 쌓지 않음), 오른쪽 금액 · 마감 · 하트
describe('BidRow 3칸 (FR-MYPAGE-01.13)', () => {
  it('왼쪽 칸에 D-day가 있고, 칩과 제목은 가운데 같은 머리 줄에 있다', () => {
    const w = mountRow({ changed: true })

    const cols = [...w.find('.bid-row').element.children].map((el) => el.className.split(' ')[0])
    expect(cols).toEqual(['bid-row__left', 'bid-row__main', 'bid-row__right', 'bid-row__watch'])
    expect(w.find('.bid-row__left').text()).toBe('D-2')
    const head = w.find('.bid-row__head')
    expect(head.find('.bid-row__chips').text()).toContain('협상 계약')
    expect(head.find('.bid-row__chips').text()).toContain('변경됨')
    expect(head.find('h3').exists()).toBe(true)
    expect(w.find('.bid-row__main').find('.bid-row__dday').exists()).toBe(false)
  })

  it('맞춤이어도 왼쪽 칸은 D-day만이고, 가운데 칸은 머리 줄(제목)로 시작한다 (01.64 바뀜 2)', () => {
    const w = mountRow({ matchedKeywords: ['AI', '클라우드', '데이터'] })

    expect(w.find('.bid-row__left').text()).toBe('D-2')
    const main = w.find('.bid-row__main').element
    expect(main.firstElementChild.classList).toContain('bid-row__head')
    expect(w.find('.bid-row__match').exists()).toBe(false)
  })

  it('협상도 변경도 아니면 칩 묶음이 없고 제목만 있다', () => {
    const w = mountRow({ bid: { ...BID, isNegotiation: false } })

    expect(w.find('.bid-row__chips').exists()).toBe(false)
    expect(w.find('.bid-row__head h3').text()).toBe('스마트 행정 시스템 구축')
  })
})

// FR-MATCH-02.5: 맞은 조건은 키워드 + 분류 (01.64 바뀜 2: 칩 대신 기관 이름 옆 「#키워드」 글자, 공고번호 없음)
describe('BidRow 맞은 조건 (FR-MATCH-02.5 · FR-BID-01.64 바뀜 2)', () => {
  it('맞춤 줄은 정보 줄이 「기관 이름」 다음 「#AI #소프트웨어개발」 글자이고 공고번호가 없다', () => {
    const w = mountRow({
      matchedKeywords: ['AI'],
      matchedCategory: '소프트웨어개발',
      score: 5,
    })

    const meta = w.find('.bid-row__meta')
    expect(meta.element.firstElementChild.textContent).toBe('○○광역시')
    const tags = meta.find('.matched-chips--plain')
    expect(tags.exists()).toBe(true)
    expect(meta.element.firstElementChild.nextElementSibling).toBe(tags.element)
    expect(tags.findAll('[role="listitem"]').map((t) => t.text().replace(/\s+/g, ''))).toEqual([
      '#AI',
      '#분류소프트웨어개발',
    ])
    expect(meta.findAll('.ui-chip')).toHaveLength(0)
    expect(w.text()).not.toContain('공고번호')
    expect(w.classes()).toContain('bid-row--matched')
  })

  it('맞춤 줄인데 맞은 조건이 0개면 기관 이름만 있고 공고번호 · 「#」 글자가 없다', () => {
    const w = mountRow({ matchedKeywords: [], matchedCategory: ' ' })

    expect(w.find('.bid-row__meta').text()).toBe('○○광역시')
    expect(w.find('.matched-chips').exists()).toBe(false)
    expect(w.text()).not.toContain('개 일치')
  })

  it('맞춤 줄이 아니면(속성 없음 · score만 있음) 공고번호가 그대로고 「#」 글자가 없다', () => {
    for (const props of [{}, { score: 5 }]) {
      const w = mountRow(props)

      expect(w.find('.bid-row__meta').text()).toContain('공고번호 R26BK00000001')
      expect(w.find('.matched-chips').exists()).toBe(false)
      expect(w.classes()).not.toContain('bid-row--matched')
    }
  })
})
