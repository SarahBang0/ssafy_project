import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

// 12/10 예진 결정 8 (FR-BID-03.19): 「✦ AI 분석」 바탕을 --accent-deep으로 바꿔 흰 글자 대비 4.5:1 이상.
// 테스트는 CSS를 그리지 않아 스타일 글자를 직접 읽는다 (deployReview.spec.js와 같은 방식)
const read = (path) => readFileSync(resolve(cwd(), path), 'utf8')
const tokens = read('src/styles/tokens.css')
const button = read('src/components/ui/UiAiButton.vue')

const tokenHex = (name) => tokens.match(new RegExp(`--${name}:\\s*(#[0-9a-fA-F]{6})`))[1]
function contrastWithWhite(hex) {
  const [r, g, b] = [1, 3, 5].map((i) => {
    const c = parseInt(hex.slice(i, i + 2), 16) / 255
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4
  })
  return 1.05 / (0.2126 * r + 0.7152 * g + 0.0722 * b + 0.05)
}

describe('UiAiButton 바탕 대비 (예진 결정 8)', () => {
  it('바탕은 --accent-deep, 마우스 올림은 --accent-deeper이고 둘 다 흰 글자와 4.5:1 이상이다', () => {
    expect(button).toMatch(/\.ui-ai-btn\.v-btn\s*\{[^}]*background:\s*var\(--accent-deep\);/)
    expect(button).toMatch(/:focus-visible\s*\{\s*background:\s*var\(--accent-deeper\);/)
    expect(contrastWithWhite(tokenHex('accent-deep'))).toBeGreaterThanOrEqual(4.5)
    expect(contrastWithWhite(tokenHex('accent-deeper'))).toBeGreaterThanOrEqual(4.5)
  })
})
