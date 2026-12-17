import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

// FR-MYPAGE-01.25 (5차 검수 S8): LNB 머리칸은 --accent-deep 바탕 + 흰 글자.
// 테스트는 CSS를 그리지 않아 스타일 글자를 직접 읽는다 (deployReview43.spec.js와 같은 방식)
const read = (path) => readFileSync(resolve(cwd(), path), 'utf8')
const tokens = read('src/styles/tokens.css')
const sideNav = read('src/components/layout/SideNav.vue')

const tokenHex = (name) => tokens.match(new RegExp(`--${name}:\\s*(#[0-9a-fA-F]{6})`))[1]
function luminance(hex) {
  const [r, g, b] = [1, 3, 5].map((i) => {
    const c = parseInt(hex.slice(i, i + 2), 16) / 255
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4
  })
  return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

describe('LNB 머리칸 (FR-MYPAGE-01.25)', () => {
  it('1 --lnb-head 값은 --accent-deep을 가리키고 새 색 값을 적지 않는다', () => {
    expect(tokens).toMatch(/--lnb-head:\s*var\(--accent-deep\);/)
  })

  it('2 머리칸 글자는 --white, 굵기 700 · 크기 --fs-lnb-head 그대로, 바탕은 --lnb-head', () => {
    const head = sideNav.match(/\.side-nav__head \{([^}]*)\}/)[1]
    expect(head).toMatch(/color:\s*var\(--white\);/)
    expect(head).toMatch(/font-weight:\s*700;/)
    expect(head).toMatch(/font-size:\s*var\(--fs-lnb-head\);/)
    expect(head).toMatch(/background:\s*var\(--lnb-head\);/)
    expect(head).not.toMatch(/--accent-deeper/)
  })

  it('3 흰 글자와 --accent-deep 바탕 대비가 4.5:1 이상이다', () => {
    const ratio = 1.05 / (luminance(tokenHex('accent-deep')) + 0.05)
    expect(ratio).toBeGreaterThanOrEqual(4.5)
  })
})
