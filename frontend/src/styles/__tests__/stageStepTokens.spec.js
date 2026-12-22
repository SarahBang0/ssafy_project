import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

// FR-MYPAGE-01.30 43번: 입찰 진행 보드 단계 칩 색 (테스트는 CSS를 그리지 않아 tokens.css 글자를 읽어 var()를 풀어 계산한다)
const tokens = readFileSync(resolve(cwd(), 'src/styles/tokens.css'), 'utf8')

const hex = (name) => {
  const value = tokens.match(new RegExp(`\\n\\s*${name}:\\s*([^;]+);`))?.[1].trim()
  if (!value) throw new Error(`변수가 없습니다: ${name}`)
  const ref = value.match(/^var\((--[\w-]+)\)$/)
  return ref ? hex(ref[1]) : value
}
const luminance = (color) => {
  const [r, g, b] = [1, 3, 5]
    .map((at) => parseInt(color.slice(at, at + 2), 16) / 255)
    .map((c) => (c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4))
  return 0.2126 * r + 0.7152 * g + 0.0722 * b
}
const contrast = (a, b) => {
  const [low, high] = [luminance(a), luminance(b)].sort((x, y) => x - y)
  return (high + 0.05) / (low + 0.05)
}

describe('단계 칩 색 (FR-MYPAGE-01.30)', () => {
  it('1 → 5단계로 갈수록 바탕이 짙어지고, 단계마다 글자 명암비가 4.5:1 이상이다', () => {
    const steps = [1, 2, 3, 4, 5]
    for (const n of steps) {
      expect(
        contrast(hex(`--step-${n}-bg`), hex(`--step-${n}-fg`)),
        `${n}단계`,
      ).toBeGreaterThanOrEqual(4.5)
    }
    const shades = steps.map((n) => luminance(hex(`--step-${n}-bg`)))
    expect(shades).toEqual([...shades].sort((a, b) => b - a))
    expect(new Set(shades).size).toBe(5)
  })
})
