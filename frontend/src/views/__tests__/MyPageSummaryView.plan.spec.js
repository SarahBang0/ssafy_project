// FR-BID-01.64 6번(12/21): 입찰 현황 더보기 링크가 UiMoreLink로 바뀌어 「›」 → 「→」로 기대 글자만 고쳤다 (주소 · 자리 기대는 그대로).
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
// FR-MYPAGE-01.15 (디자이너 검수 2차): 칸 위 청록 막대를 뺐다. 「1건 이상만 진하게」는 0건 칸 숫자를 옅게 하는 칸 클래스로 본다
const emptyCells = () =>
  plan()
    .findAll('[data-testid="plan-stage"]')
    .map((e) => (e.classes().includes('summary-plan__cell--empty') ? 'false' : 'true'))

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

  it('[5] 「입찰 진행 보드 열기 →」 링크가 /plans로 간다', async () => {
    wrapper = await mountSummary()

    const link = plan()
      .findAll('a')
      .find((a) => a.text() === '입찰 진행 보드 열기 →')
    expect(link.attributes('href')).toBe('/plans')
  })

  // FR-MYPAGE-01.15 (디자이너 검수 2차): 막대를 빼서 막대 대신 칸의 진함(0건 칸만 옅게)을 본다. 막대는 없다
  it('[5] 칸 위 막대는 없고, 개수가 1 이상인 칸만 진한 표시다', async () => {
    mockSummaryApis({
      board: boardBody([planCard(1, 'NOTICE'), planCard(2, 'NOTICE'), planCard(3, 'RESULT')]),
    })

    wrapper = await mountSummary()

    expect(emptyCells()).toEqual(['false', 'true', 'false', 'false', 'true'])
    expect(plan().find('[data-testid="plan-bar"]').exists()).toBe(false)
  })

  it('[5] 비어 있으면 5칸이 모두 연한 표시다', async () => {
    mockSummaryApis({ board: boardBody([]) })

    wrapper = await mountSummary()

    expect(emptyCells()).toEqual(['false', 'false', 'false', 'false', 'false'])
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
