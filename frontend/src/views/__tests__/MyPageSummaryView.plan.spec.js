// FR-MYPAGE-01.8(12/08): 확정 시안 C1에 맞춰 제목 · 문구 · 순서만 고쳤다 (「입찰 관리」→「입찰 현황」, 「찜한 공고 진행 · N건」→「찜한 공고 진행 N건」,
// 「입찰 보드 열기 →」→「입찰 진행 보드 열기 ›」, 「찜한 공고 · 마감순」→「· 마감 임박순」, 「전체 보기 →」→「전체 보기 ›」, 찜한 공고 구역은 두 박스 뒤로). 부르는 값 · 링크 주소는 그대로.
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

    expect(plan().find('h2').text()).toBe('찜한 공고 진행 3건')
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

    expect(plan().find('h2').text()).toBe('찜한 공고 진행 4건')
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

    expect(plan().find('h2').text()).toBe('찜한 공고 진행 3건')
    expect(stageTexts()).toContain('공고 2')
  })

  it('[5] items가 []이면 「0건」이고 5칸이 모두 0이며 구역은 그대로다', async () => {
    mockSummaryApis({ board: boardBody([]) })

    wrapper = await mountSummary()

    expect(plan().find('h2').text()).toBe('찜한 공고 진행 0건')
    expect(stageTexts()).toEqual(['사전규격 0', '공고 0', '준비 0', '투찰 0', '결과 0'])
    expect(plan().find('.retry-notice').exists()).toBe(false)
  })

  it('[5] 「입찰 진행 보드 열기 ›」 링크가 /plans로 간다', async () => {
    wrapper = await mountSummary()

    const link = plan()
      .findAll('a')
      .find((a) => a.text() === '입찰 진행 보드 열기 ›')
    expect(link.attributes('href')).toBe('/plans')
  })

  it('[5] 막대는 칸마다 하나씩 5개이고, 개수가 1 이상인 칸만 진한 표시다', async () => {
    mockSummaryApis({
      board: boardBody([planCard(1, 'NOTICE'), planCard(2, 'NOTICE'), planCard(3, 'RESULT')]),
    })

    wrapper = await mountSummary()

    expect(barActive()).toEqual(['false', 'true', 'false', 'false', 'true'])
    const bars = plan().findAll('[data-testid="plan-bar"]')
    // FR-MYPAGE-01.10 (디자인 시안 v2): 진한 막대가 검정(bg-grey-darken-4)에서 청록(summary-plan__bar--on)으로 바뀌어 클래스 이름을 고침
    expect(bars[1].classes()).toContain('summary-plan__bar--on')
    expect(bars[0].classes()).toContain('summary-plan__bar--off')
    expect(bars[0].classes()).not.toContain('summary-plan__bar--on')
  })

  it('[5] 비어 있으면 막대 5개가 모두 연한 표시다', async () => {
    mockSummaryApis({ board: boardBody([]) })

    wrapper = await mountSummary()

    expect(barActive()).toEqual(['false', 'false', 'false', 'false', 'false'])
  })
})

// BUG-682: 360px에서 「사전규격 0」만 두 줄로 나뉘던 문제. jsdom은 줄바꿈을 계산하지 못해 구조로 확인한다.
describe('BUG-682 찜한 공고 진행 칸 글자', () => {
  it('[BUG-682] 다섯 칸 모두 이름과 숫자가 따로 감싸여 있어 좁은 폭에서 같은 모양으로 두 줄이 되고, 칸 글자는 「사전규격 0」처럼 한 덩어리다', async () => {
    // Given: 공고 2·준비 1인 보드
    mockSummaryApis({
      board: boardBody([planCard(1, 'NOTICE'), planCard(2, 'PREP'), planCard(3, 'NOTICE')]),
    })

    // When
    wrapper = await mountSummary()

    // Then: 다섯 칸 모두 이름 요소·숫자 요소가 하나씩이고, 칸 글자는 공백 하나로 이어 읽힌다
    const stages = plan().findAll('[data-testid="plan-stage"]')
    expect(stages).toHaveLength(5)
    const names = stages.map((s) => s.findAll('[data-testid="plan-stage-name"]'))
    const counts = stages.map((s) => s.findAll('[data-testid="plan-stage-count"]'))
    expect(names.map((found) => found.length)).toEqual([1, 1, 1, 1, 1])
    expect(counts.map((found) => found.length)).toEqual([1, 1, 1, 1, 1])
    expect(names.map(([name]) => name?.text())).toEqual([
      '사전규격',
      '공고',
      '준비',
      '투찰',
      '결과',
    ])
    expect(counts.map(([count]) => count?.text())).toEqual(['0', '2', '1', '0', '0'])
    expect(stageTexts()).toEqual(['사전규격 0', '공고 2', '준비 1', '투찰 0', '결과 0'])
  })
})
