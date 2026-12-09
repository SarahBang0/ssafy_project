import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'

import {
  boardBody,
  freezeNow,
  mockSummaryApis,
  mountSummary,
  reportedCollectedAt,
  watchesBody,
} from './mypageSummaryTestHelpers'

// FR-MYPAGE-01.2 수용 기준 3번: 기준 시각 = 보드 → 찜 목록 순서로 처음 null이 아닌 collectedAt.
// FR-MYPAGE-01.11 (디자이너 검수 12/08): h1 옆 알약을 없애고 그 값을 묶음 틀(LNB 상자)로 넘긴다. 상자 글자는 SectionShell 테스트가 본다.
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

const pill = () => wrapper.find('[data-testid="collected-at"]')
const lastReported = () => reportedCollectedAt().at(-1)
const failure = () => {
  const rejected = Promise.reject(
    new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }),
  )
  rejected.catch(() => {})
  return rejected
}

describe('FR-MYPAGE-01.2 ○시 기준 [3]', () => {
  it('[3] 보드 collectedAt이 있으면 그 값이다 (찜 값이 달라도)', async () => {
    mockSummaryApis({
      board: boardBody([], '2026-12-03T10:00:00+09:00'),
      watches: watchesBody([], '2026-12-03T09:00:00+09:00'),
    })

    wrapper = await mountSummary()

    expect(lastReported()).toBe('2026-12-03T10:00:00+09:00')
    expect(pill().exists()).toBe(false)
  })

  it('[3] 보드가 실패하면 찜 응답의 값이다', async () => {
    mockSummaryApis({
      board: failure(),
      watches: watchesBody([], '2026-12-03T09:00:00+09:00'),
    })

    wrapper = await mountSummary()

    expect(lastReported()).toBe('2026-12-03T09:00:00+09:00')
    expect(pill().exists()).toBe(false)
  })

  it('[3] 보드 collectedAt이 null이면 찜 응답의 값이다', async () => {
    mockSummaryApis({
      board: boardBody([], null),
      watches: watchesBody([], '2026-12-03T09:00:00+09:00'),
    })

    wrapper = await mountSummary()

    expect(lastReported()).toBe('2026-12-03T09:00:00+09:00')
    expect(pill().exists()).toBe(false)
  })

  it('[3] 찜이 실패해도 보드 값이 보인다', async () => {
    mockSummaryApis({ board: boardBody([], '2026-12-03T10:00:00+09:00'), watches: failure() })

    wrapper = await mountSummary()

    expect(lastReported()).toBe('2026-12-03T10:00:00+09:00')
    expect(pill().exists()).toBe(false)
  })

  it('[3] 둘 다 null이면 넘기지 않고 알약도 없다', async () => {
    mockSummaryApis({ board: boardBody([], null), watches: watchesBody([], null) })

    wrapper = await mountSummary()

    expect(reportedCollectedAt()).toEqual([])
    expect(pill().exists()).toBe(false)
  })

  it('[3] 둘 다 실패하면 넘기지 않고 알약도 없다', async () => {
    mockSummaryApis({ board: failure(), watches: failure() })

    wrapper = await mountSummary()

    expect(reportedCollectedAt()).toEqual([])
    expect(pill().exists()).toBe(false)
  })

  it('[3] 응답 전(로딩)에는 넘기지 않고 알약도 없다', async () => {
    mockSummaryApis({ board: new Promise(() => {}), watches: new Promise(() => {}) })

    wrapper = await mountSummary()

    expect(reportedCollectedAt()).toEqual([])
    expect(pill().exists()).toBe(false)
  })

  it('[3] 읽을 수 없는 값이면 알약이 없다', async () => {
    mockSummaryApis({ board: boardBody([], '읽을 수 없음'), watches: watchesBody([]) })

    wrapper = await mountSummary()

    expect(pill().exists()).toBe(false)
  })
})
