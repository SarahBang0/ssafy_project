import { describe, expect, it } from 'vitest'

import headerSource from '@/components/layout/AppHeader.vue?raw'

// FR-BID-01.49 1~2: 테스트는 CSS를 그리지 않아 스타일 블록 글자를 직접 읽는다 (deployReview.spec.js와 같은 방식)
const rule = (selectorPattern) => {
  const match = headerSource.match(new RegExp(`${selectorPattern}\\s*\\{([^}]*)\\}`))
  return match ? match[1] : null
}

describe('헤더 펼친 메뉴 고른 칸 띠 (FR-BID-01.49)', () => {
  // 01.55가 01.49 1번의 「한 색」을 그라데이션으로 바꿈: 여기서는 바탕 규칙이 있다는 것만 본다
  it('1 고른 칸의 바탕 규칙은 --open 하나뿐이고(:hover · :focus-within 칸 규칙 없음) --teal-50을 쓴다', () => {
    // BUG-1681: 강조는 --open 하나 (#1681)
    const body = rule('\\.app-header__panel-col--open')
    expect(body).not.toBeNull()
    expect(body).toMatch(/var\(--teal-50\)/)
    expect(headerSource).not.toMatch(/\.app-header__panel-col:(hover|focus-within)/)
  })

  it('2 열 사이에 틈이 없고, 칸 위아래 여백은 칸 안쪽에 있어 띠가 판 위 끝~아래 끝을 채운다', () => {
    const inner = rule('\\.app-header__panel-inner')
    expect(inner).not.toMatch(/gap|padding-(top|bottom)|padding:/)
    const panel = rule('\\.app-header__panel')
    expect(panel).not.toMatch(/padding/)
    const col = rule('\\.app-header__panel-col')
    expect(col).toMatch(/padding:\s*\d+px\s+\d+px\s+\d+px/)
  })

  // FR-BID-01.55 (5차 검수 S19): 폭은 두고 바탕은 가운데가 가장 진하고 좌우 · 아래로 투명해지는 그라데이션
  it('01.55 고른 칸 바탕은 --teal-50에서 투명으로 옅어지는 그라데이션이다(단색 아님)', () => {
    // BUG-1681: 강조는 --open 하나 (#1681)
    const body = rule('\\.app-header__panel-col--open')
    expect(body).not.toBeNull()
    // FR-BID-01.65 1-2 요구사항 변경: 원형 → 위→아래 세로 선형
    expect(body).toMatch(
      /background:\s*linear-gradient\([^;]*var\(--teal-50\)[^;]*transparent[^;]*\)\s*;/,
    )
    expect(body).not.toMatch(/background:\s*var\(--teal-50\)\s*;/)
  })

  // FR-BID-01.57 (6차 지시 S23, #1648 후속): 01.55 그라데이션이 넓은 열 위에서 너무 연했다. 가운데 위는 --teal-100(한 단계 진하게)
  it('01.57 고른 칸 바탕은 가운데 위가 --teal-100에서 시작해 --teal-50을 거쳐 투명으로 옅어진다', () => {
    // BUG-1681: 강조는 --open 하나 (#1681)
    const body = rule('\\.app-header__panel-col--open')
    expect(body).not.toBeNull()
    // FR-BID-01.65 1-2 요구사항 변경: 원형(ellipse at 50% 0%) → 세로 선형(180deg)
    // FR-BID-01.65 바뀜 1 요구사항 변경: 위 끝 --teal-100 → 그 절반(color-mix 50%), 가운데 --teal-50도 같은 비율
    expect(body).toMatch(
      /linear-gradient\(\s*180deg,\s*color-mix\(in srgb, var\(--teal-100\) 50%, transparent\) 0%,[^;]*var\(--teal-50\)[^;]*transparent 100%\s*\)/,
    )
  })

  // FR-BID-01.65 바뀜 1 (12/22 예진): 열린 칸 글자가 민트 바탕 위에서 흐려 보였다
  it('01.65 바뀜 1 열린 칸의 항목 글자는 --ink이고, 청록 굵게 규칙보다 약해(:where) 마우스 · 초점 · 현재 쪽은 청록 그대로다', () => {
    const inkAt = headerSource.search(
      /:where\(\.app-header__panel-col--open\)\s+\.app-header__panel-link\s*\{/,
    )
    expect(inkAt).toBeGreaterThan(-1)
    expect(rule(':where\\(\\.app-header__panel-col--open\\)\\s+\\.app-header__panel-link')).toMatch(
      /color:\s*var\(--ink\)/,
    )
    // 같은 강도에서는 뒤 규칙이 이긴다: 기본 --sub 규칙 뒤, 청록 굵게 규칙 앞
    const base = headerSource.search(/\n\.app-header__panel-link\s*\{/)
    const teal = headerSource.search(
      /\.app-header__panel-link:hover,\s*\.app-header__panel-link:focus-visible/,
    )
    expect(base).toBeLessThan(inkAt)
    expect(inkAt).toBeLessThan(teal)
  })
})
