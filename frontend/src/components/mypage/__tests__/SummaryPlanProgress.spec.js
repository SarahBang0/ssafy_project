import { describe, expect, it } from 'vitest'

import source from '@/components/mypage/SummaryPlanProgress.vue?raw'

// jsdom은 배치와 그라데이션을 계산하지 못하므로 규칙을 소스로 본다 (BidRow.container.spec과 같은 방식).
const style = source.slice(source.indexOf('<style')).replace(/\/\*[\s\S]*?\*\//g, '')
const MEDIA = /@media\s*\(max-width:\s*599\.98px\)\s*\{/

// `.summary-plan__cell {` 규칙의 본문 (0건 칸 `--empty` 규칙은 걸리지 않는다)
const cellRule = (css) => css.match(/\.summary-plan__cell\s*\{([^}]*)\}/)?.[1] ?? ''

const base = cellRule(style.slice(0, style.search(MEDIA)))
const narrow = cellRule(style.slice(style.search(MEDIA)))

describe('SummaryPlanProgress 다섯 칸 (FR-MYPAGE-01.31)', () => {
  it('[FR-MYPAGE-01.31] 칸 높이는 76px, 600px 미만에서는 60px다', () => {
    expect(base).toMatch(/min-height:\s*76px;/)
    expect(narrow).toMatch(/min-height:\s*60px;/)
  })

  it('[FR-MYPAGE-01.31] 칸 바탕은 왼쪽 위에서 시작하는 --teal-50 → --white 그라데이션이고 0건 칸도 같다', () => {
    expect(base).toMatch(
      /background:\s*radial-gradient\(\s*60% 50% at 0 0,\s*var\(--teal-50\),\s*var\(--white\)\s*\);/,
    )
    // 테두리 · 그림자는 그대로
    expect(base).toMatch(/border:\s*1px solid var\(--card-border\);/)
    expect(base).toMatch(/box-shadow:\s*var\(--shadow-card\);/)
    // 0건 칸 규칙은 바탕을 따로 바꾸지 않는다
    const emptyRules = [...style.matchAll(/\.summary-plan__cell--empty[^{]*\{([^}]*)\}/g)]
    expect(emptyRules.length).toBeGreaterThan(0)
    for (const [, body] of emptyRules) expect(body).not.toMatch(/background/)
  })
})
