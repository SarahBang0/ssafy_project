import { describe, it, expect, vi } from 'vitest'

import router, { requireAuth } from '@/router'

vi.mock('@/api/auth')

describe('공고 상세 라우트 (FR-BID-03.12)', () => {
  it('[1] /bids/R26BK01736987이 bid-detail로 풀리고, 로그인이 필요 없다', () => {
    const resolved = router.resolve('/bids/R26BK01736987')

    expect(resolved.name).toBe('bid-detail')
    expect(resolved.params.bidNo).toBe('R26BK01736987')
    expect(resolved.meta.requiresAuth).toBeFalsy()
  })

  it('[1] 비로그인이어도 requireAuth가 true를 돌려준다', () => {
    // setup이 새 pinia를 두므로 로그인하지 않은 상태다
    const to = router.resolve('/bids/R26BK01736987')

    expect(requireAuth(to)).toBe(true)
  })
})
