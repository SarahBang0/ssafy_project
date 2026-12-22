// FR-BID-01.64 6번(12/21): 입찰 현황 더보기 링크가 UiMoreLink로 바뀌어 「›」 → 「→」로 기대 글자만 고쳤다 (주소 · 자리 기대는 그대로).
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'

import {
  conditionsBody,
  freezeNow,
  mockSummaryApis,
  mountSummary,
  reportedCollectedAt,
  preSpecItem,
  preSpecsBody,
  section,
} from './mypageSummaryTestHelpers'

// FR-MYPAGE-01.3 수용 기준 4·5번: 사전규격 박스의 줄과 제목 옆 「○시 기준」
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

const box = () => section(wrapper, 'pre-specs')
const rows = () => box().findAll('[data-testid="pre-spec-row"]')
const pill = () => box().find('[data-testid="pre-specs-collected-at"]')

describe('FR-MYPAGE-01.3 사전규격 줄 [4]', () => {
  it('[4] 응답 순서 그대로 줄이 보인다 (다시 정렬하지 않는다)', async () => {
    mockSummaryApis({
      preSpecs: preSpecsBody([preSpecItem(3), preSpecItem(1), preSpecItem(2)]),
    })

    wrapper = await mountSummary()

    // FR-MYPAGE-01.10 (디자인 시안 v2): 줄 제목 글자 클래스가 text-subtitle-2에서 summary-box__row-title(1440 두 단계 크기)로 바뀌어 고침
    expect(rows().map((r) => r.find('.summary-box__row-title').text())).toEqual([
      '사전규격 3',
      '사전규격 1',
      '사전규격 2',
    ])
  })

  it('[4] 줄에는 사업명 · 수요기관 · 배정예산 · 「의견 D-N」 칩이 있다', async () => {
    mockSummaryApis({
      preSpecs: preSpecsBody([
        preSpecItem(1, {
          demandAgencyName: '○○부',
          budgetAmount: 1200000000,
          opinionCloseAt: '2026-12-07T18:00:00+09:00',
        }),
      ]),
    })

    wrapper = await mountSummary()

    const text = rows()[0].text()
    expect(text).toContain('사전규격 1')
    expect(text).toContain('○○부 · 배정예산 12억원')
    expect(rows()[0].find('[data-testid="dday-chip"]').text()).toBe('의견 D-4')
  })

  it('[4] 사업명이 길어도 「의견 D-N」 칩은 줄어들지 않는다 (flex-shrink-0, #564 리뷰)', async () => {
    mockSummaryApis({
      preSpecs: preSpecsBody([
        preSpecItem(1, { title: '가'.repeat(60), opinionCloseAt: '2026-12-07T18:00:00+09:00' }),
      ]),
    })

    wrapper = await mountSummary()

    expect(rows()[0].find('[data-testid="dday-chip"]').classes()).toContain('flex-shrink-0')
  })

  it('[4] 배정예산이 0·1원·null이면 「금액 미공개」다', async () => {
    mockSummaryApis({
      preSpecs: preSpecsBody([
        preSpecItem(1, { budgetAmount: 0 }),
        preSpecItem(2, { budgetAmount: 1 }),
        preSpecItem(3, { budgetAmount: null }),
      ]),
    })

    wrapper = await mountSummary()

    for (const row of rows()) {
      expect(row.text()).toContain('금액 미공개')
      expect(row.text()).not.toContain('배정예산')
    }
  })

  it('[4] 수요기관이 null이면 그 글자만 빠지고 금액은 남는다', async () => {
    mockSummaryApis({ preSpecs: preSpecsBody([preSpecItem(1, { demandAgencyName: null })]) })

    wrapper = await mountSummary()

    expect(rows()[0].text()).toContain('배정예산 12억원')
    expect(rows()[0].text()).not.toContain('·')
    expect(rows()[0].text()).not.toContain('null')
  })

  it('[4] opinionCloseAt이 null이면 칩이 없고 나머지는 보인다', async () => {
    mockSummaryApis({ preSpecs: preSpecsBody([preSpecItem(1, { opinionCloseAt: null })]) })

    wrapper = await mountSummary()

    expect(rows()[0].find('[data-testid="dday-chip"]').exists()).toBe(false)
    expect(rows()[0].text()).toContain('사전규격 1')
  })

  it('[4] 하트·찜 버튼이 없다', async () => {
    wrapper = await mountSummary()

    expect(box().find('button').exists()).toBe(false)
    expect(box().find('[aria-label="찜하기"]').exists()).toBe(false)
  })

  it('[4] 줄을 누르는 링크와 「사전규격 전체 보기 →」가 모두 /recommended/pre-specs로 간다', async () => {
    mockSummaryApis({ preSpecs: preSpecsBody([preSpecItem(1), preSpecItem(2)]) })

    wrapper = await mountSummary()

    const links = box().findAll('a')
    expect(links).toHaveLength(3)
    for (const link of links) {
      expect(link.attributes('href')).toBe('/recommended/pre-specs')
    }
    // FR-MYPAGE-01.10 (디자인 시안 v2): 링크 끝 화살표가 → 에서 › 로 바뀌어 고침. 주소 확인은 그대로다
    expect(links[2].text()).toBe('사전규격 전체 보기 →')
  })

  it('[4] 서버가 4건 이상 줘도 줄을 자르지 않는다 (서버가 3건까지)', async () => {
    mockSummaryApis({
      preSpecs: preSpecsBody([1, 2, 3, 4].map((n) => preSpecItem(n))),
    })

    wrapper = await mountSummary()

    expect(rows()).toHaveLength(4)
  })
})

// FR-MYPAGE-01.11 (디자이너 검수 12/08): 제목 옆 기준 시각 알약을 모두 없앴다. 사전규격 상자 알약도 없고,
// 묶음 틀(LNB 상자)로 넘기는 기준 시각 후보도 아니다 (보드 → 찜 → 마감 순서, [10]).
describe('FR-MYPAGE-01.3 사전규격 「○시 기준」 [5]', () => {
  it('[5] 응답 collectedAt이 있어도 사전규격 상자에 「○시 기준」 알약이 없다', async () => {
    mockSummaryApis({ preSpecs: preSpecsBody([], '2026-12-03T10:00:00+09:00') })

    wrapper = await mountSummary()

    expect(pill().exists()).toBe(false)
    expect(section(wrapper, 'pre-specs').text()).not.toContain('기준')
  })

  it('[5] 공고 쪽 값만 묶음 틀로 넘기고 사전규격 값은 넘기지 않는다', async () => {
    mockSummaryApis({
      board: { items: [], collectedAt: '2026-12-03T09:00:00+09:00' },
      preSpecs: preSpecsBody([], '2026-12-03T07:30:00+09:00'),
    })

    wrapper = await mountSummary()

    expect(reportedCollectedAt()).toContain('2026-12-03T09:00:00+09:00')
    expect(reportedCollectedAt()).not.toContain('2026-12-03T07:30:00+09:00')
    expect(pill().exists()).toBe(false)
  })

  it('[5] collectedAt이 null이어도 목록은 그대로 보이고 알약은 없다', async () => {
    mockSummaryApis({
      board: { items: [], collectedAt: '2026-12-03T09:00:00+09:00' },
      preSpecs: preSpecsBody([preSpecItem(1)], null),
    })

    wrapper = await mountSummary()

    expect(pill().exists()).toBe(false)
    expect(rows()).toHaveLength(1)
  })

  it('[5] 불러오기 전에는 알약이 없다', async () => {
    mockSummaryApis({ preSpecs: new Promise(() => {}) })

    wrapper = await mountSummary()

    expect(pill().exists()).toBe(false)
  })

  it('[5] 실패하면 알약이 없다', async () => {
    const failed = Promise.reject(
      new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }),
    )
    failed.catch(() => {})
    mockSummaryApis({ preSpecs: failed, conditions: conditionsBody() })

    wrapper = await mountSummary()

    expect(pill().exists()).toBe(false)
  })

  it('[5] 읽을 수 없는 값이면 알약이 없다', async () => {
    mockSummaryApis({ preSpecs: preSpecsBody([], '읽을 수 없음') })

    wrapper = await mountSummary()

    expect(pill().exists()).toBe(false)
  })
})
