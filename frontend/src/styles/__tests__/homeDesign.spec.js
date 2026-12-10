import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

// 테스트는 CSS를 그리지 않아 스타일 파일 글자를 직접 읽어 확인한다 (settings.spec.js와 같은 방식).
// FR-BID-01.20 A1 · D1
const tokens = readFileSync(resolve(cwd(), 'src/styles/tokens.css'), 'utf8')
const theme = readFileSync(resolve(cwd(), 'src/styles/vuetify-theme.css'), 'utf8')

describe('홈 공통 디자인 (FR-BID-01.20)', () => {
  it('A1 글자 토큰: 헤더 메뉴 · 본문 기본 16, 히어로 검색 17 · 추천 칩 15, 어떤 글자 토큰도 14px 미만이 없다', () => {
    expect(tokens).toMatch(/--fs-menu:\s*16px/) // 1440 미만 (1440 이상은 시안 17)
    expect(tokens).toMatch(/--fs-body:\s*16px/)
    expect(tokens).toMatch(/--fs-hero-input:\s*17px/)
    expect(tokens).toMatch(/--fs-hero-sub:\s*15px/)
    const sizes = [...tokens.matchAll(/--fs-[\w-]+:\s*(\d+)px/g)].map((m) => Number(m[1]))
    expect(sizes.length).toBeGreaterThan(20)
    expect(Math.min(...sizes)).toBeGreaterThanOrEqual(14)
  })

  it('D1 tabindex="-1" 제목에 프로그램이 준 초점은 테두리가 없다 (Tab으로 갈 수 없는 제목만, 다른 요소의 focus-visible 링은 그대로)', () => {
    expect(theme).toMatch(/:is\(h1, h2, h3\)\[tabindex='-1'\]:focus\s*\{\s*outline:\s*none/)
    expect(theme).not.toMatch(/(^|\n)\s*:focus-visible\s*\{\s*outline:\s*none/)
  })
})

// BUG-1309: 뼈대 화면은 자리를 차지한 채 300ms 동안 투명했다가 나타난다 (빠른 응답이면 번쩍이지 않는다)
describe('뼈대 화면 늦게 보이기 (BUG-1309)', () => {
  it('.ui-skeleton-delay는 처음 투명하고 300ms 뒤에 나타나는 애니메이션이다', () => {
    const rule = tokens.match(/\.ui-skeleton-delay\s*\{([^}]*)\}/)
    expect(rule).not.toBeNull()
    expect(rule[1]).toMatch(/opacity:\s*0/)
    expect(rule[1]).toMatch(/animation:[^;]*300ms/)
    expect(rule[1]).not.toMatch(/display:\s*none|visibility:\s*hidden/)
  })
})
