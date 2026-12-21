// FR-BID-01.64 6번(12/21): 입찰 현황 더보기 링크가 UiMoreLink로 바뀌어 「›」 → 「→」로 기대 글자만 고쳤다 (주소 · 자리 기대는 그대로).
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import {
  freezeNow,
  mockSummaryApis,
  mountSummary,
  preSpecItem,
  preSpecsBody,
  recommendedBidItem,
  recommendedBidsBody,
  section,
  setOwner,
} from './mypageSummaryTestHelpers'

// FR-MYPAGE-01.21 (3차 배포 검수 Z4) 입찰 현황: 인사 문장 · 마감 줄 · 더 보기 링크. 모양(여백 · 색 · 크기)은 1920 · 1280 · 360 캡처로 사람이 본다.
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

const deadlineRow = () => section(wrapper, 'deadlines').find('[data-testid="deadline-row"]')

describe('FR-MYPAGE-01.21 인사 문장 [2]', () => {
  it('[2] 회사 이름만 청록 글자(.summary__company)이고 문장은 그대로다', async () => {
    setOwner()

    wrapper = await mountSummary()

    const desc = wrapper.find('.summary__desc')
    expect(desc.text()).toBe('테스트(주)에서 찜한 공고의 진행 상황입니다')
    expect(desc.find('.summary__company').text()).toBe('테스트(주)')
  })
})

describe('FR-MYPAGE-01.21 마감 줄 [3]', () => {
  it('[3] D-day 칩이 제목 링크 바로 앞, 같은 줄(같은 묶음 · 제목은 한 줄 덩어리가 아님)에 있다', async () => {
    wrapper = await mountSummary()

    const head = deadlineRow().find('[data-testid="deadline-head"]')
    const [first, second] = head.element.children
    expect(first.getAttribute('data-testid')).toBe('dday-chip')
    expect(second.tagName).toBe('A')
    expect(second.classList.contains('d-block')).toBe(false)
  })

  it('[3] 「n개 일치」는 줄 오른쪽 끝(줄의 마지막 칸)에 있고 검정 칩이 아닌 청록 글자다', async () => {
    mockSummaryApis({
      deadlines: recommendedBidsBody([recommendedBidItem(1, { score: 2 })]),
    })

    wrapper = await mountSummary()

    const row = deadlineRow()
    const score = row.find('[data-testid="score-chip"]')
    expect(score.text()).toBe('2개 일치')
    expect(score.classes()).toContain('summary-box__score')
    expect(score.element.closest('.v-chip')).toBeNull()
    expect(row.element.lastElementChild.contains(score.element)).toBe(true)
  })

  it('[3] 응답에 맞은 조건 이름이 없으면 「n개 일치」만 있고 칩이 없다', async () => {
    mockSummaryApis({
      deadlines: recommendedBidsBody([recommendedBidItem(1, { score: 2 })]),
    })

    wrapper = await mountSummary()

    expect(deadlineRow().find('.matched-chips').exists()).toBe(false)
  })

  it('[3] 맞은 조건 이름이 있으면 회색 「#조건」 칩 앞 3개와 「외 n」이 따른다', async () => {
    mockSummaryApis({
      deadlines: recommendedBidsBody([
        recommendedBidItem(1, {
          score: 5,
          matchedKeywords: ['AI', '클라우드', '보안', '데이터'],
          matchedCategory: '소프트웨어개발',
        }),
      ]),
    })

    wrapper = await mountSummary()

    const chips = deadlineRow().findAll('.matched-chips__chip')
    expect(chips).toHaveLength(4)
    expect(chips[0].text()).toBe('#AI')
    expect(chips[2].text()).toBe('#보안')
    expect(chips[3].text()).toContain('외 2')
  })
})

describe('FR-MYPAGE-01.21 더 보기 링크 [4]', () => {
  it('[4] 두 링크가 같은 부품 · 같은 클래스이고 각 상자의 마지막 칸(맨 아래)이다', async () => {
    mockSummaryApis({
      preSpecs: preSpecsBody([preSpecItem(1)]),
      deadlines: recommendedBidsBody([recommendedBidItem(1), recommendedBidItem(2)]),
    })

    wrapper = await mountSummary()

    for (const name of ['pre-specs', 'deadlines']) {
      const box = section(wrapper, name)
      const link = box.element.lastElementChild
      expect(link.tagName).toBe('A')
      expect(link.classList.contains('summary-more-link')).toBe(true)
      expect(box.classes()).toContain('summary-box')
    }
    expect(section(wrapper, 'pre-specs').find('.summary-more-link').text()).toBe(
      '사전규격 전체 보기 →',
    )
    expect(section(wrapper, 'deadlines').find('.summary-more-link').text()).toBe(
      '마감순으로 보기 →',
    )
  })
})
