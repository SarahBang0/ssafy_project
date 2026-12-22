import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import SummaryPlanProgress from '@/components/mypage/SummaryPlanProgress.vue'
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

  // 요구사항 바뀜(FR-MYPAGE-01.32): 01.31의 그라데이션을 빼고 흰 바탕만 남긴다
  it('[FR-MYPAGE-01.32] 칸 바탕은 그라데이션 없는 --white이고 0건 칸도 같다', () => {
    expect(base).toMatch(/background:\s*var\(--white\);/)
    expect(style).not.toMatch(/gradient/)
    // 테두리 · 그림자는 그대로
    expect(base).toMatch(/border:\s*1px solid var\(--card-border\);/)
    expect(base).toMatch(/box-shadow:\s*var\(--shadow-card\);/)
    // 0건 칸 규칙은 바탕을 따로 바꾸지 않는다
    const emptyRules = [...style.matchAll(/\.summary-plan__cell--empty[^{]*\{([^}]*)\}/g)]
    expect(emptyRules.length).toBeGreaterThan(0)
    for (const [, body] of emptyRules) expect(body).not.toMatch(/background/)
  })

  it('[FR-MYPAGE-01.32] 숫자 쪽(오른쪽) 여백이 이름 쪽보다 넓다: 넓은 칸 16 · 24px, 좁은 칸 12 · 16px', () => {
    const paddings = [...style.matchAll(/\.summary-plan__text\s*\{([^}]*)\}/g)].map(
      ([, body]) => body.match(/padding:\s*([^;]+);/)?.[1],
    )
    expect(paddings).toEqual(['12px 24px 16px 16px', '10px 16px 12px 12px'])
  })

  it('[FR-MYPAGE-01.32] 이름과 숫자 사이는 8px이고, 세 자리 수가 있는 칸 묶음만 좁은 폭용 표시가 붙는다', () => {
    expect(style).toMatch(/\.summary-plan__text\s*\{[^}]*gap:\s*8px;/)

    const long = (count) =>
      mount(SummaryPlanProgress, {
        props: {
          status: 'ready',
          data: { items: Array.from({ length: count }, () => ({ stage: 'PREP' })) },
        },
        global: { stubs: { UiMoreLink: true } },
      })
        .find('.summary-plan__stages')
        .classes('summary-plan__stages--long')
    expect([long(99), long(100)]).toEqual([false, true])
  })
})
