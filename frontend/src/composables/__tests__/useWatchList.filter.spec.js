import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises } from '@vue/test-utils'

import { getWatches } from '@/api/watches'
import { useWatchList } from '../useWatchList.js'

// FR-WATCH-03.10: load(쪽, { status, type })는 값이 있을 때만 보내고, 응답 counts를 받는다.
// TODO(API): counts는 서버 FR-WATCH-03.9(#1121, develop 머지 전) 모양(WATCH.md 정한 것 33번)의 가짜 값이다.
vi.mock('@/api/watches', () => ({ getWatches: vi.fn() }))

const COUNTS = { all: 7, active: 3, closed: 1, stopped: 3 }
const response = (fields = {}) => ({
  items: [],
  page: 1,
  size: 20,
  totalCount: 0,
  collectedAt: '2026-12-09T10:00:00+09:00',
  ...fields,
})

describe('useWatchList 거르기 · counts (FR-WATCH-03.10)', () => {
  beforeEach(() => {
    vi.mocked(getWatches).mockReset()
  })

  it('status · type은 값이 있을 때만 보낸다', async () => {
    vi.mocked(getWatches).mockResolvedValue(response())
    const state = useWatchList()
    state.load(1, { status: 'ACTIVE', type: 'BID' })
    state.load(2, { status: undefined, type: '' })
    await flushPromises()
    expect(getWatches).toHaveBeenNthCalledWith(1, {
      page: 1,
      sort: 'closeAt',
      status: 'ACTIVE',
      type: 'BID',
    })
    expect(vi.mocked(getWatches).mock.calls[1][0]).toEqual({ page: 2, sort: 'closeAt' })
  })

  it('counts가 네 키 모두 수이면 그대로, 아니면 null', async () => {
    const state = useWatchList()
    vi.mocked(getWatches).mockResolvedValueOnce(response({ counts: COUNTS }))
    state.load(1)
    await flushPromises()
    expect(state.counts.value).toEqual(COUNTS)

    for (const counts of [
      undefined,
      null,
      { all: 1, active: 1, closed: 0 },
      { ...COUNTS, all: '7' },
    ]) {
      vi.mocked(getWatches).mockResolvedValueOnce(response({ counts }))
      state.load(1)
      await flushPromises()
      expect(state.counts.value).toBeNull()
    }
  })

  it('retry는 마지막 쪽 · 거르기로 다시 부른다', async () => {
    vi.mocked(getWatches).mockRejectedValueOnce(new Error('x'))
    vi.mocked(getWatches).mockResolvedValueOnce(response())
    const state = useWatchList()
    state.load(3, { status: 'CLOSED', type: 'PRE_SPEC' })
    await flushPromises()
    state.retry()
    await flushPromises()
    expect(vi.mocked(getWatches).mock.calls[1][0]).toEqual({
      page: 3,
      sort: 'closeAt',
      status: 'CLOSED',
      type: 'PRE_SPEC',
    })
  })
})
