import { describe, expect, it } from 'vitest'

import headerSource from '@/components/layout/AppHeader.vue?raw'

// FR-BID-01.49 1~2: 테스트는 CSS를 그리지 않아 스타일 블록 글자를 직접 읽는다 (deployReview.spec.js와 같은 방식)
const rule = (selectorPattern) => {
  const match = headerSource.match(new RegExp(`${selectorPattern}\\s*\\{([^}]*)\\}`))
  return match ? match[1] : null
}

describe('헤더 펼친 메뉴 고른 칸 띠 (FR-BID-01.49)', () => {
  it('1 고른 칸(열린 메뉴 · 마우스 · 키보드 초점)의 바탕은 그라데이션 없이 --teal-50 한 색이다', () => {
    const body = rule(
      '\\.app-header__panel-col--open,\\s*\\.app-header__panel-col:hover,\\s*\\.app-header__panel-col:focus-within',
    )
    expect(body).not.toBeNull()
    expect(body).toMatch(/background:\s*var\(--teal-50\)\s*;/)
    expect(body).not.toMatch(/gradient/)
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
    const body = rule(
      '\\.app-header__panel-col--open,\\s*\\.app-header__panel-col:hover,\\s*\\.app-header__panel-col:focus-within',
    )
    expect(body).toMatch(
      /background:\s*radial-gradient\([^;]*var\(--teal-50\)[^;]*transparent[^;]*\)\s*;/,
    )
    expect(body).not.toMatch(/background:\s*var\(--teal-50\)\s*;/)
  })
})
