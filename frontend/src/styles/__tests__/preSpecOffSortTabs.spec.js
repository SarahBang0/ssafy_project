import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

// FR-BID-01.72 (테스트는 CSS를 그리지 않아 스타일 파일 글자를 직접 읽는다)
const read = (path) => readFileSync(resolve(cwd(), path), 'utf8')
const tokens = read('src/styles/tokens.css')

describe('FR-BID-01.72 스타일', () => {
  it('못 쓰는 칸 · 칩은 tokens.css 이름의 빗금 바탕 · 글자색이고 흐리게 하지 않는다', () => {
    expect(tokens).toMatch(
      /--field-off-bg: repeating-linear-gradient\(135deg, #ececee 0 5px, #e0e0e3 5px 6px\);/,
    )
    expect(tokens).toMatch(/--field-off-fg: #5f5f5f;/)
    const panel = read('src/components/SearchFilterPanel.vue')
    expect(panel).toMatch(
      /\.filter-panel__category--off :deep\(\.v-field\.v-field--disabled\) \{\s*opacity: 1;\s*background: var\(--field-off-bg\);/,
    )
    expect(panel).toMatch(
      /\.filter-panel__actions \.filter-panel__off-chip\.ui-toggle-chip--disabled \{\s*opacity: 1;\s*background: var\(--field-off-bg\);\s*color: var\(--field-off-fg\);\s*cursor: not-allowed;/,
    )
  })

  it('탭 선은 UiTabs와 같은 값이고 회색 선은 안쪽 그림자, 초점 테두리는 탭 안쪽이다', () => {
    const line = tokens.match(/\.ui-sort-tabs__bar \.v-tab\.v-btn::before \{([^}]*)\}/)[1]
    const uiTabs = read('src/components/ui/UiTabs.vue').match(
      /\.ui-tabs__tab::after \{([^}]*)\}/,
    )[1]
    expect(line.replace(/\s+/g, ' ')).toBe(uiTabs.replace(/\s+/g, ' '))
    expect(tokens).toMatch(/\.ui-sort-tabs__bar \{[^}]*box-shadow: inset 0 -1px 0 var\(--line\);/)
    expect(tokens).not.toMatch(/\.ui-sort-tabs__bar \{[^}]*border-bottom/)
    expect(tokens).toMatch(/height: calc\(var\(--v-tabs-height\) \+ 1px\);/)
    expect(tokens).toMatch(/\.v-tab\.v-btn:focus-visible \{\s*outline-offset: -2px;/)
  })
})
