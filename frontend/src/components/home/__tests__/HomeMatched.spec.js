import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { watchBid } from '@/api/watches'
import HomeMatched from '@/components/home/HomeMatched.vue'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/watches', () => ({
  watchBid: vi.fn(),
  unwatchBid: vi.fn(),
  watchPreSpec: vi.fn(),
  unwatchPreSpec: vi.fn(),
}))

// FR-BID-01.18 로그인 메인 2구역 「우리 회사 맞춤 공고」 (디자이너 검수 2차, 시안 377:10884).
// 응답은 07 맞춤 목록(BidSummary + score) · 보드(PlanCard) · 홈(today.totalCount) 모양.
// FR-BID-01.37 L6로 바뀐 것: 줄이 맞춤 목록과 같은 BidRow가 되어 「n개 일치」의 n은 score가 아니라 맞은 조건 칩 개수
//   (matchedKeywords + matchedCategory, FR-MATCH-02.5)다. 그래서 줄 데이터에 07 맞춤 목록의 matchedKeywords · matchedCategory를 넣고
//   (score 2 = 키워드 1 + 분류 1), 「점수 0」 줄은 맞은 조건이 없는 줄로 바꿨다. 금액은 BidRow가 이름(추정가격)과 금액을 나눠 그려 금액만 본다.

const NOW = new Date('2026-12-08T10:00:00+09:00')
const bid = (n, over = {}) => ({
  bidNoticeNo: `R26BK0000000${n}`,
  title: `맞춤 공고 ${n}`,
  estimatedPrice: 120000000,
  budgetAmount: null,
  closeAt: '2026-12-11T18:00:00+09:00',
  score: 2,
  matchedKeywords: ['클라우드'],
  matchedCategory: '소프트웨어개발',
  ...over,
})

let wrapper
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

function mountMatched(props) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:pathMatch(.*)*', component: { template: '<div />' } }],
  })
  wrapper = mount(HomeMatched, {
    props: { status: 'ready', now: NOW, ...props },
    global: { plugins: [router] },
  })
  return wrapper
}

describe('HomeMatched (FR-BID-01.18)', () => {
  // FR-BID-01.19 (예진 지시 12/09, 시안 377:10797): 줄 수 기준이 5 → 4로 바뀌어 기대값을 고침. 5건이 와도 4줄만 보이는지를 그대로 확인한다
  it('상위 4건만 줄로 보이고, 줄마다 「n개 일치」 · D-day · 제목 링크 · 금액이다', () => {
    const w = mountMatched({ items: [1, 2, 3, 4, 5, 6].map((n) => bid(n)), totalCount: 6 })

    const rows = w.findAll('.home-matched__row')
    expect(rows).toHaveLength(4)
    expect(rows.map((row) => row.find('a').attributes('href'))).toEqual(
      [1, 2, 3, 4].map((n) => `/bids/R26BK0000000${n}`),
    )
    expect(rows[0].text()).toContain('2개 일치')
    expect(rows[0].text()).toContain('D-3')
    expect(rows[0].find('a').attributes('href')).toBe('/bids/R26BK00000001')
    expect(rows[0].text()).toContain('추정가격')
    expect(rows[0].text()).toContain('1억 2,000만원')
    expect(w.find('h2').text()).toBe('우리 회사 맞춤 공고')
    expect(w.find('a[href="/company/conditions"]').text()).toBe('맞춤 조건 바꾸기 →')
  })

  it('점수가 0이면 「n개 일치」 글자가 없다 (100점 환산 없음)', () => {
    const w = mountMatched({
      items: [bid(1, { score: 0, matchedKeywords: [], matchedCategory: null })],
    })

    expect(w.find('.home-matched__row').text()).not.toContain('일치')
  })

  it('요약 칸은 받은 값만: 오늘 새 공고 · 우리 회사 맞춤 · 찜 진행 중', () => {
    const w = mountMatched({ items: [bid(1)], totalCount: 23, todayCount: 128, board: [{}, {}] })

    expect(w.findAll('.home-matched__stat').map((s) => s.text())).toEqual([
      '오늘 새 공고128건',
      '우리 회사 맞춤23건',
      '찜 진행 중2건',
    ])
  })

  it('값이 없는 칸은 빠지고, 셋 다 없으면 요약 줄이 없다', () => {
    let w = mountMatched({ items: [bid(1)], totalCount: 0, todayCount: null, board: null })
    expect(w.findAll('.home-matched__stat').map((s) => s.text())).toEqual(['우리 회사 맞춤0건'])
    wrapper.unmount()

    w = mountMatched({ items: [] })
    expect(w.find('.home-matched__stats').exists()).toBe(false)
  })

  it('회사명이 있으면 「FOR 회사명」, 없으면 그 줄이 없다', () => {
    let w = mountMatched({ items: [], companyName: '(주)한빛소프트' })
    expect(w.find('.home-matched__eyebrow').text()).toBe('FOR (주)한빛소프트')
    wrapper.unmount()

    w = mountMatched({ items: [] })
    expect(w.find('.home-matched__eyebrow').exists()).toBe(false)
  })

  it('불러오는 중 · 실패 · 0건은 각각 안내 한 줄이고 줄 목록이 없다', () => {
    let w = mountMatched({ status: 'loading' })
    expect(w.text()).toContain('맞춤 공고를 불러오는 중입니다')
    wrapper.unmount()

    w = mountMatched({ status: 'error' })
    expect(w.text()).toContain('맞춤 공고를 불러오지 못했습니다')
    expect(w.find('a[href="/recommended"]').exists()).toBe(true)
    wrapper.unmount()

    w = mountMatched({ items: [] })
    expect(w.text()).toContain('아직 맞춤 공고가 없습니다')
    expect(w.find('.home-matched__list').exists()).toBe(false)
  })

  // FR-BID-01.24: 「이번 주 마감」은 값이 있을 때만 생긴다 (아래 describe). 값을 넘기지 않으면 지금처럼 없다
  it('이번 주 마감 값을 받지 않으면 그 칸이 없고, 키워드 탭은 셀 API가 없어 없다', () => {
    const w = mountMatched({ items: [bid(1)], totalCount: 1, todayCount: 1, board: [] })

    expect(w.text()).not.toContain('이번 주 마감')
    expect(w.find('[role="tablist"]').exists()).toBe(false)
  })
})

// FR-BID-01.24 2구역 요약에 「이번 주 마감 n」 (맞춤 응답 closingThisWeekCount, FR-BID-01.23)
describe('HomeMatched 이번 주 마감 (FR-BID-01.24)', () => {
  it('값을 받으면 「우리 회사 맞춤」 다음 칸에 「이번 주 마감 n건」이다', () => {
    const w = mountMatched({
      items: [bid(1)],
      totalCount: 23,
      closingThisWeekCount: 4,
      todayCount: 128,
      board: [{}, {}],
    })

    expect(w.findAll('.home-matched__stat').map((s) => s.text())).toEqual([
      '오늘 새 공고128건',
      '우리 회사 맞춤23건',
      '이번 주 마감4건',
      '찜 진행 중2건',
    ])
    expect(w.find('[data-testid="home-stat-closing-week"]').text()).toContain('4건')
  })

  it('0이면 「0건」으로 보인다', () => {
    const w = mountMatched({ items: [], totalCount: 0, closingThisWeekCount: 0 })

    expect(w.find('[data-testid="home-stat-closing-week"]').text()).toBe('이번 주 마감0건')
  })

  // FR-BID-01.37 L6: 줄이 맞춤 목록과 같은 BidRow라 하트도 같은 찜 동작이다
  it('줄의 하트를 누르면 그 공고를 찜하고, 실패하면 하트 옆에 「찜하지 못했습니다」다', async () => {
    useAuthStore().setLogin({ accessToken: 'access-token', member: { id: 1, name: '홍길동' } })
    watchBid.mockResolvedValueOnce(null).mockRejectedValueOnce(new Error('x'))
    const w = mountMatched({ items: [bid(1, { watched: false }), bid(2, { watched: false })] })
    const rows = w.findAll('.home-matched__row')

    await rows[0].find('button[aria-label="찜하기"]').trigger('click')
    await flushPromises()
    expect(watchBid).toHaveBeenCalledWith('R26BK00000001')
    expect(rows[0].find('button[aria-label="찜 해제"]').exists()).toBe(true)

    await rows[1].find('button[aria-label="찜하기"]').trigger('click')
    await flushPromises()
    expect(rows[1].find('[data-testid="watch-message"]').text()).toBe('찜하지 못했습니다')
  })
})
