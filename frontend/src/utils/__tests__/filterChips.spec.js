import { describe, expect, it } from 'vitest'

import { toFilterChips } from '../filterChips.js'

// FR-BID-02.22 [3] 접힌 「조건 검색」의 적용 조건 칩
describe('toFilterChips (FR-BID-02.22)', () => {
  it('빈 필터는 칩이 없다', () => {
    expect(toFilterChips({})).toEqual([])
    expect(toFilterChips({ negotiation: false, includeClosed: false })).toEqual([])
  })

  it('최소만 있으면 「금액: 1억원 ~」, 끝 날짜만 있으면 「마감일: ~ 12/10」', () => {
    const chips = toFilterChips({ minPrice: 100000000, closeTo: '2026-12-10' })

    expect(chips.map((c) => c.label)).toEqual(['금액: 1억원 ~', '마감일: ~ 12/10'])
    expect(chips.map((c) => c.keys)).toEqual([
      ['minPrice', 'maxPrice'],
      ['closeFrom', 'closeTo'],
    ])
  })
})
