// FR-BID-01.64 6번(12/21): 입찰 현황 더보기 링크가 UiMoreLink로 바뀌어 「›」 → 「→」로 기대 글자만 고쳤다 (주소 · 자리 기대는 그대로).
// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-MYPAGE-01.8(12/08): 찜 카드가 줄이 되어 .v-card → .watch-row. 확정 시안 C1에 맞춰 제목 · 문구 · 순서만 고쳤다 (「입찰 관리」→「입찰 현황」, 「찜한 공고 진행 · N건」→「찜한 공고 진행 N건」,
// 「입찰 보드 열기 →」→「입찰 진행 보드 열기 ›」, 「찜한 공고 · 마감순」→「· 마감 임박순」, 「전체 보기 →」→「전체 보기 ›」, 찜한 공고 구역은 두 박스 뒤로). 부르는 값 · 링크 주소는 그대로.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import {
  boardBody,
  freezeNow,
  mockSummaryApis,
  mountSummary,
  planCard,
  section,
  watchItem,
  watchesBody,
} from './mypageSummaryTestHelpers'

// FR-MYPAGE-01.2 수용 기준 5·6번과 7번(요약 쪽) ② 찜한 공고: 진행 중만·서버 순서·앞 3건·읽기 전용 카드
vi.mock('@/api/plans', () => ({ getBoard: vi.fn() }))
vi.mock('@/api/companies', () => ({ getConditions: vi.fn() }))
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const EMPTY_TEXT = '진행 중인 찜한 공고가 없습니다'
const PAST = '2026-12-02T17:00:00+09:00'

let wrapper

beforeEach(() => {
  freezeNow()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.useRealTimers()
})

const watches = () => section(wrapper, 'watches')
const titles = () =>
  watches()
    .findAll('h3')
    .map((h) => h.text())
const buttonTexts = () =>
  watches()
    .findAll('button, a')
    .map((e) => e.text())

async function mountWith(items) {
  mockSummaryApis({ watches: watchesBody(items) })
  wrapper = await mountSummary()
}

describe('FR-MYPAGE-01.2 ② 찜한 공고 [6]', () => {
  it('[6] [진행 A, 마감 지남 B, 포기 C, 진행 D, 진행 E, 진행 F]면 A·D·E만 서버 순서로 보인다', async () => {
    await mountWith([
      watchItem(1),
      watchItem(2, { closed: true }),
      watchItem(3, { gaveUpAt: '2026-12-01T09:00:00+09:00' }),
      watchItem(4),
      watchItem(5),
      watchItem(6),
    ])

    expect(titles()).toEqual(['찜한 공고 1', '찜한 공고 4', '찜한 공고 5'])
  })

  it('[6] 서버 순서를 다시 정렬하지 않는다 (마감이 늦은 것이 앞이어도 그대로)', async () => {
    await mountWith([
      watchItem(1, { closeAt: '2026-12-20T17:00:00+09:00' }),
      watchItem(2, { closeAt: '2026-12-04T17:00:00+09:00' }),
    ])

    expect(titles()).toEqual(['찜한 공고 1', '찜한 공고 2'])
  })

  it('[6] 진행 중이 2건이면 2건만 보인다', async () => {
    await mountWith([watchItem(1), watchItem(2, { closed: true }), watchItem(3)])

    expect(titles()).toEqual(['찜한 공고 1', '찜한 공고 3'])
  })

  it.each([
    ['찜이 0장', []],
    ['전부 마감 지남', [watchItem(1, { closed: true }), watchItem(2, { closed: true })]],
    [
      '전부 포기',
      [watchItem(1, { gaveUpAt: '2026-12-01T09:00:00+09:00' }), watchItem(2, { gaveUpAt: 'x' })],
    ],
  ])('[6] %s이면 빈 문구 한 줄이고 제목·「전체 보기 →」는 둔다', async (_name, items) => {
    await mountWith(items)

    expect(watches().text()).toContain(EMPTY_TEXT)
    expect(titles()).toEqual([])
    expect(watches().find('h2').text()).toBe('찜한 공고 · 마감 임박순')
    expect(buttonTexts()).toContain('전체 보기 →')
  })

  it('[6] gaveUpAt이 없는 키(undefined)여도 진행 중으로 본다', async () => {
    const item = watchItem(1)
    delete item.gaveUpAt

    await mountWith([item])

    expect(titles()).toEqual(['찜한 공고 1'])
  })

  it('[6] 진행 중인 찜이 있으면 빈 문구는 없다', async () => {
    await mountWith([watchItem(1)])

    expect(watches().text()).not.toContain(EMPTY_TEXT)
  })

  it('[6] closed는 서버 값을 쓴다: closed false인데 closeAt이 지금보다 앞이어도 보이고, closed true인데 closeAt이 미래여도 빠진다', async () => {
    await mountWith([
      watchItem(1, { closed: false, closeAt: PAST }),
      watchItem(2, { closed: true, closeAt: '2026-12-20T17:00:00+09:00' }),
    ])

    expect(titles()).toEqual(['찜한 공고 1'])
  })

  it('[6] 취소공고(canceled, closed false)도 보이고 「취소됨」 칩이 있으며 D-day 칩은 없다', async () => {
    await mountWith([watchItem(1, { canceled: true })])

    const card = watches().find('.watch-row')
    // FR-MYPAGE-01.14 (디자이너 검수 2차): 보드 단계 칩은 왼쪽 칸 단계 칩으로 옮겼다 (글자는 같다)
    expect(card.findAll('[data-testid="watch-chip"]').map((c) => c.text())).toEqual(['취소됨'])
    expect(card.find('[data-testid="watch-stage"]').text()).toBe('보드: 공고')
    expect(card.find('[data-testid="dday-chip"]').exists()).toBe(false)
  })

  it('[6] 「전체 보기 →」 링크가 /me/watches로 간다', async () => {
    await mountWith([watchItem(1)])

    const link = watches()
      .findAll('a')
      .find((a) => a.text() === '전체 보기 →')
    expect(link.attributes('href')).toBe('/me/watches')
  })

  it('[6] 카드의 D-day는 화면 now(2026-12-03 10:00) 기준이다', async () => {
    await mountWith([watchItem(1)])

    expect(watches().find('[data-testid="dday-chip"]').text()).toBe('D-2')
  })
})

describe('FR-MYPAGE-01.2 ② 읽기 전용 카드 [7][8]', () => {
  // FR-MYPAGE-01.30 83번(요구사항 변경): 입찰 현황 줄에는 메모와 「사전규격에서 넘어옴」 칩이 없다
  it('[7] 카드에 「♥ 찜 해제」·메모 「수정」이 없고 메모 · 「사전규격에서 넘어옴」 칩도 보이지 않는다', async () => {
    await mountWith([watchItem(1, { memo: '제안서 초안 12/02까지', fromPreSpec: true })])

    expect(watches().text()).not.toContain('제안서 초안 12/02까지')
    expect(watches().text()).not.toContain('사전규격에서 넘어옴')
    expect(buttonTexts()).not.toContain('♥ 찜 해제')
    expect(buttonTexts()).not.toContain('수정')
    expect(watches().find('textarea').exists()).toBe(false)
  })

  it('[7] 메모가 없는 카드에는 메모 줄이 없다', async () => {
    await mountWith([watchItem(1, { memo: null })])

    expect(watches().text()).not.toContain('메모')
  })

  // FR-MYPAGE-01.15 (디자이너 검수 2차): 찜한 공고 화면처럼 줄마다 있던 「보드에서 보기」를 뺐다.
  // 보드 가는 길은 「입찰 진행 보드 열기 →」(/plans) 하나다. 줄에는 버튼이 없는 것(읽기 전용)은 그대로 본다
  it('[8] 줄에는 「보드에서 보기」 · 버튼이 없고, 보드 가는 길은 위 「입찰 진행 보드 열기 →」 하나다', async () => {
    await mountWith([watchItem(1), watchItem(2)])

    const cards = watches().findAll('.watch-row')
    expect(cards).toHaveLength(2)
    for (const card of cards) {
      expect(card.text()).not.toContain('보드에서 보기')
      expect(card.findAll('button')).toHaveLength(0)
    }
    const open = wrapper.findAll('a').filter((a) => a.text().includes('입찰 진행 보드 열기'))
    expect(open).toHaveLength(1)
    expect(open[0].attributes('href')).toBe('/plans')
  })
})

// FR-MYPAGE-01.15 (디자이너 검수 2차): 찜한 공고 화면(10번)과 같은 줄 — 오른쪽 체크리스트 막대(보드 응답으로)
describe('FR-MYPAGE-01.15 ② 찜한 공고 체크리스트 막대', () => {
  it('보드 카드의 checklistDone/Total을 watchId로 붙이고, 보드에 없는 찜은 막대가 없다', async () => {
    mockSummaryApis({
      watches: watchesBody([watchItem(1), watchItem(2)]),
      board: boardBody([planCard(1, 'NOTICE', { checklistDone: 3, checklistTotal: 4 })]),
    })
    wrapper = await mountSummary()

    const rows = watches().findAll('.watch-row')
    expect(rows[0].find('[data-testid="watch-checklist"]').text()).toContain('체크리스트 3/4')
    expect(rows[1].find('[data-testid="watch-checklist"]').exists()).toBe(false)
  })
})
