// FR-BID-01.64 6번(12/21): 입찰 현황 더보기 링크가 UiMoreLink로 바뀌어 「›」 → 「→」로 기대 글자만 고쳤다 (주소 · 자리 기대는 그대로).
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import {
  freezeNow,
  mockSummaryApis,
  mountSummary,
  recommendedBidItem,
  recommendedBidsBody,
  section,
} from './mypageSummaryTestHelpers'

// FR-MYPAGE-01.3 수용 기준 6·7번: 마감 박스의 D-3 거르기(테스트 시각 2026-12-03 10:00 KST)와 줄 내용
vi.mock('@/api/plans', () => ({ getBoard: vi.fn() }))
vi.mock('@/api/companies', () => ({ getConditions: vi.fn() }))
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

let wrapper

beforeEach(() => {
  freezeNow()
  mockSummaryApis()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.useRealTimers()
})

const box = () => section(wrapper, 'deadlines')
const rows = () => box().findAll('[data-testid="deadline-row"]')
const titles = () => rows().map((r) => r.find('a').text())

// 제목 「맞춤 공고 n」, 마감 closeAt인 항목
const bidClosing = (n, closeAt, overrides = {}) => recommendedBidItem(n, { closeAt, ...overrides })

describe('FR-MYPAGE-01.3 D-3 이내 거르기 [6]', () => {
  it.each([
    ['12/03 09:59:59 (마감 지남)', '2026-12-03T09:59:59+09:00', false],
    ['12/03 10:00:00 (정각은 마감 전, D-day)', '2026-12-03T10:00:00+09:00', true],
    ['12/03 23:59 (D-day)', '2026-12-03T23:59:00+09:00', true],
    ['12/04 17:00 (D-1)', '2026-12-04T17:00:00+09:00', true],
    ['12/05 09:00 (D-2)', '2026-12-05T09:00:00+09:00', true],
    ['12/06 23:59 (D-3, 72시간 넘어도 날짜 차이 3)', '2026-12-06T23:59:00+09:00', true],
    ['12/07 00:00 (D-4)', '2026-12-07T00:00:00+09:00', false],
    ['null (마감 없음)', null, false],
  ])('[6] closeAt %s → %s', async (_label, closeAt, shown) => {
    mockSummaryApis({ deadlines: recommendedBidsBody([bidClosing(1, closeAt)]) })

    wrapper = await mountSummary()

    expect(rows()).toHaveLength(shown ? 1 : 0)
  })

  it('[6] 서버 순서 그대로 보이고 D-3 밖은 건너뛴다 (다시 정렬하지 않는다)', async () => {
    mockSummaryApis({
      deadlines: recommendedBidsBody([
        bidClosing(1, '2026-12-06T12:00:00+09:00'),
        bidClosing(2, '2026-12-09T12:00:00+09:00'),
        bidClosing(3, '2026-12-03T18:00:00+09:00'),
      ]),
    })

    wrapper = await mountSummary()

    expect(titles()).toEqual(['맞춤 공고 1', '맞춤 공고 3'])
  })

  it('[6] D-3 이내가 4건 이상이면 앞 3줄만 보인다', async () => {
    mockSummaryApis({
      deadlines: recommendedBidsBody([
        bidClosing(1, '2026-12-03T18:00:00+09:00'),
        bidClosing(2, '2026-12-04T18:00:00+09:00'),
        bidClosing(3, '2026-12-05T18:00:00+09:00'),
        bidClosing(4, '2026-12-06T18:00:00+09:00'),
      ]),
    })

    wrapper = await mountSummary()

    expect(titles()).toEqual(['맞춤 공고 1', '맞춤 공고 2', '맞춤 공고 3'])
  })

  it('[6] 앞쪽 줄이 D-3 밖이어도 거른 뒤 앞 3줄을 센다', async () => {
    mockSummaryApis({
      deadlines: recommendedBidsBody([
        bidClosing(1, '2026-12-03T09:00:00+09:00'),
        bidClosing(2, '2026-12-04T18:00:00+09:00'),
        bidClosing(3, '2026-12-05T18:00:00+09:00'),
        bidClosing(4, '2026-12-06T18:00:00+09:00'),
        bidClosing(5, '2026-12-06T19:00:00+09:00'),
      ]),
    })

    wrapper = await mountSummary()

    expect(titles()).toEqual(['맞춤 공고 2', '맞춤 공고 3', '맞춤 공고 4'])
  })
})

describe('FR-MYPAGE-01.3 마감 줄 [7]', () => {
  it('[7] 줄에는 D-day 칩 · 공고명 링크 · 수요기관 · 가격 글자가 있다', async () => {
    mockSummaryApis({
      deadlines: recommendedBidsBody([
        bidClosing(1, '2026-12-04T17:00:00+09:00', {
          bidNoticeNo: 'R26BK01736987',
          demandAgencyName: '국세청',
          estimatedPrice: 120000000,
        }),
      ]),
    })

    wrapper = await mountSummary()

    const row = rows()[0]
    expect(row.find('[data-testid="dday-chip"]').text()).toBe('D-1')
    const link = row.find('a')
    expect(link.text()).toBe('맞춤 공고 1')
    expect(link.attributes('href')).toBe('/bids/R26BK01736987')
    expect(row.text()).toContain('국세청 · 추정가격 1억 2,000만원')
  })

  it('[7] 추정가가 없으면 배정예산, 둘 다 없으면 「금액 미공개」다', async () => {
    mockSummaryApis({
      deadlines: recommendedBidsBody([
        bidClosing(1, '2026-12-04T17:00:00+09:00', {
          estimatedPrice: null,
          budgetAmount: 50000000,
        }),
        bidClosing(2, '2026-12-04T17:00:00+09:00', { estimatedPrice: 0, budgetAmount: null }),
      ]),
    })

    wrapper = await mountSummary()

    expect(rows()[0].text()).toContain('배정예산 5,000만원')
    expect(rows()[1].text()).toContain('금액 미공개')
  })

  it('[7] 수요기관이 null이면 그 글자만 빠진다', async () => {
    mockSummaryApis({
      deadlines: recommendedBidsBody([
        bidClosing(1, '2026-12-04T17:00:00+09:00', { demandAgencyName: null }),
      ]),
    })

    wrapper = await mountSummary()

    expect(rows()[0].text()).toContain('추정가격 1억 2,000만원')
    expect(rows()[0].text()).not.toContain('·')
  })

  // FR-BID-01.64 바뀜 5 (요구사항 변경): 「n개 일치」를 맞춤 공고 줄처럼 뺐다. score가 있어도 「일치」 글자가 없다
  it.each([[2], [1]])(
    '[7] score %s여도 「n개 일치」가 없다 (FR-BID-01.64 바뀜 5)',
    async (score) => {
      mockSummaryApis({
        deadlines: recommendedBidsBody([bidClosing(1, '2026-12-04T17:00:00+09:00', { score })]),
      })

      wrapper = await mountSummary()

      expect(rows()[0].find('[data-testid="score-chip"]').exists()).toBe(false)
      expect(rows()[0].text()).not.toContain('일치')
    },
  )

  // FR-MYPAGE-01.21 Z4-3 (요구사항 변경): 「N개 일치」가 검정 칩에서 줄 오른쪽 끝의 작은 청록 글자로 바뀌어 flex-shrink-0 칩 기대를 D-day 칩 하나로 줄였다
  it('[7] 공고명이 길어도 D-day 칩은 줄어들지 않는다 (flex-shrink-0, #564 리뷰)', async () => {
    mockSummaryApis({
      deadlines: recommendedBidsBody([
        bidClosing(1, '2026-12-04T17:00:00+09:00', { title: '가'.repeat(60), score: 2 }),
      ]),
    })

    wrapper = await mountSummary()

    expect(rows()[0].find('[data-testid="dday-chip"]').classes()).toContain('flex-shrink-0')
  })

  it.each([[0], [null], [undefined]])('[7] score %s이면 칩이 없다', async (score) => {
    mockSummaryApis({
      deadlines: recommendedBidsBody([bidClosing(1, '2026-12-04T17:00:00+09:00', { score })]),
    })

    wrapper = await mountSummary()

    expect(rows()[0].find('[data-testid="score-chip"]').exists()).toBe(false)
    expect(rows()[0].text()).not.toContain('일치')
  })

  it('[7] 박스 아래 「마감순으로 보기 →」는 /recommended?sort=closeAt이다', async () => {
    wrapper = await mountSummary()

    const link = box()
      .findAll('a')
      // FR-MYPAGE-01.10 (디자인 시안 v2): 화살표 → 를 › 로 바꿔 고침
      .find((a) => a.text() === '마감순으로 보기 →')
    expect(link.attributes('href')).toBe('/recommended?sort=closeAt')
  })

  it('[7] 하트·찜 버튼이 없다', async () => {
    wrapper = await mountSummary()

    expect(box().find('button').exists()).toBe(false)
  })
})
