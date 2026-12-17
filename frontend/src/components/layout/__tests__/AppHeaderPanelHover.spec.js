import { describe, expect, it } from 'vitest'

import headerSource from '@/components/layout/AppHeader.vue?raw'

// FR-BID-01.56 (5차 검수 S20): 테스트는 CSS를 그리지 않아 스타일 블록 · 템플릿 글자를 직접 읽는다 (AppHeaderPanelBand.spec.js와 같은 방식)
const rule = (selectorPattern) => {
  const match = headerSource.match(new RegExp(`${selectorPattern}\\s*\\{([^}]*)\\}`))
  return match ? match[1] : null
}

describe('헤더 펼친 메뉴 하위 항목 호버 · 초점 (FR-BID-01.56)', () => {
  it('1 마우스 · 키보드 초점이면 현재 페이지와 같은 --accent-deep 600이고 상자 바탕은 없다', () => {
    const body = rule(
      '\\.app-header__panel-link:hover,\\s*\\.app-header__panel-link:focus-visible,\\s*\\.app-header__panel-link--current',
    )
    expect(body).not.toBeNull()
    expect(body).toMatch(/color:\s*var\(--accent-deep\)\s*;/)
    expect(body).toMatch(/font-weight:\s*600\s*;/)
    expect(headerSource).not.toMatch(/\.app-header__panel-link:hover\s*\{[^}]*--teal-100/)
  })

  it('2 굵은 폭(700)을 보이지 않는 같은 글자로 미리 잡아 두어 굵어져도 옆이 밀리지 않는다', () => {
    expect(headerSource).toMatch(
      /class="app-header__panel-link"[\s\S]{0,400}:data-label="item\.title"/,
    )
    const body = rule('\\.app-header__panel-link::after')
    expect(body).not.toBeNull()
    expect(body).toMatch(/content:\s*attr\(data-label\)\s*\/\s*''\s*;/)
    expect(body).toMatch(/font-weight:\s*700\s*;/)
    expect(body).toMatch(/visibility:\s*hidden\s*;/)
    expect(body).toMatch(/height:\s*0\s*;/)
  })

  it('3 360 서랍 하위 항목도 현재 페이지 · 마우스 · 키보드 초점이면 --accent-deep 600, 회색 겹 상자 없음', () => {
    const title = rule(
      '\\.app-drawer :deep\\(\\.v-list-item--active \\.v-list-item-title\\),\\s*\\.app-drawer :deep\\(\\.v-list-item:hover \\.v-list-item-title\\),\\s*\\.app-drawer :deep\\(\\.v-list-item:focus-visible \\.v-list-item-title\\)',
    )
    expect(title).not.toBeNull()
    expect(title).toMatch(/color:\s*var\(--accent-deep\)\s*;/)
    expect(title).toMatch(/font-weight:\s*600\s*;/)
    const overlay = rule('\\.app-drawer :deep\\(\\.v-list-item__overlay\\)')
    expect(overlay).toMatch(/opacity:\s*0\s*(!important)?\s*;/)
  })
})
