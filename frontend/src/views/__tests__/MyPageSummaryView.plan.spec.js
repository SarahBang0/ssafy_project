import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import {
  boardBody,
  freezeNow,
  mockSummaryApis,
  mountSummary,
  planCard,
  section,
} from './mypageSummaryTestHelpers'

// FR-MYPAGE-01.2 수용 기준 4번 ① 찜한 공고 진행: 5칸 개수·합계·막대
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
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.useRealTimers()
})

const plan = () => section(wrapper, 'plan')
const stageTexts = () =>
  plan()
    .findAll('[data-testid="plan-stage"]')
    .map((e) => e.text())
const barActive = () =>
  plan()
    .findAll('[data-testid="plan-bar"]')
    .map((e) => e.attributes('data-active'))

describe('FR-MYPAGE-01.2 ① 찜한 공고 진행 [5]', () => {
  it('[5] 공고 2·준비 1이면 「3건」이고 5칸이 PLAN_STAGES 순서로 「사전규격 0」…처럼 글자로 보인다', async () => {
    mockSummaryApis({
      board: boardBody([planCard(1, 'NOTICE'), planCard(2, 'PREP'), planCard(3, 'NOTICE')]),
    })

    wrapper = await mountSummary()

    expect(plan().find('h2').text()).toBe('찜한 공고 진행 · 3건')
    expect(stageTexts()).toEqual(['사전규격 0', '공고 2', '준비 1', '투찰 0', '결과 0'])
  })

  it('[5] 합계는 5칸 개수의 합이다 (사전규격·투찰·결과 포함)', async () => {
    mockSummaryApis({
      board: boardBody([
        planCard(1, 'PRE_SPEC'),
        planCard(2, 'BID'),
        planCard(3, 'RESULT'),
        planCard(4, 'RESULT'),
      ]),
    })

    wrapper = await mountSummary()

    expect(plan().find('h2').text()).toBe('찜한 공고 진행 · 4건')
    expect(stageTexts()).toEqual(['사전규격 1', '공고 0', '준비 0', '투찰 1', '결과 2'])
  })

  it('[5] 마감 지난·취소 카드도 센다 (화면은 거르지 않는다)', async () => {
    mockSummaryApis({
      board: boardBody([
        planCard(1, 'NOTICE', { closed: true }),
        planCard(2, 'NOTICE', { canceled: true }),
        planCard(3, 'PREP'),
      ]),
    })

    wrapper = await mountSummary()

    expect(plan().find('h2').text()).toBe('찜한 공고 진행 · 3건')
    expect(stageTexts()).toContain('공고 2')
  })

  it('[5] items가 []이면 「0건」이고 5칸이 모두 0이며 구역은 그대로다', async () => {
    mockSummaryApis({ board: boardBody([]) })

    wrapper = await mountSummary()

    expect(plan().find('h2').text()).toBe('찜한 공고 진행 · 0건')
    expect(stageTexts()).toEqual(['사전규격 0', '공고 0', '준비 0', '투찰 0', '결과 0'])
    expect(plan().find('.retry-notice').exists()).toBe(false)
  })

  it('[5] 「입찰 보드 열기 →」 링크가 /plans로 간다', async () => {
    wrapper = await mountSummary()

    const link = plan()
      .findAll('a')
      .find((a) => a.text() === '입찰 보드 열기 →')
    expect(link.attributes('href')).toBe('/plans')
  })

  it('[5] 막대는 칸마다 하나씩 5개이고, 개수가 1 이상인 칸만 진한 표시다', async () => {
    mockSummaryApis({
      board: boardBody([planCard(1, 'NOTICE'), planCard(2, 'NOTICE'), planCard(3, 'RESULT')]),
    })

    wrapper = await mountSummary()

    expect(barActive()).toEqual(['false', 'true', 'false', 'false', 'true'])
    const bars = plan().findAll('[data-testid="plan-bar"]')
    expect(bars[1].classes()).toContain('bg-grey-darken-4')
    expect(bars[0].classes()).toContain('bg-grey-lighten-2')
    expect(bars[0].classes()).not.toContain('bg-grey-darken-4')
  })

  it('[5] 비어 있으면 막대 5개가 모두 연한 표시다', async () => {
    mockSummaryApis({ board: boardBody([]) })

    wrapper = await mountSummary()

    expect(barActive()).toEqual(['false', 'false', 'false', 'false', 'false'])
  })
})
