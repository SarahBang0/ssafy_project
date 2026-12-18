// FR-BID-01.62 (7차 추가 지시 S28): 홈 히어로 키워드 칩에 옅은 청록 테두리, 마우스 · 초점이면 조금 진하게.
// jsdom은 CSS를 그리지 않아 스타일 원문으로 고정하고(homeReview15.spec.js와 같은 방식), 크기 · 모양은 크롬 캡처로 본다.
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

const hero = readFileSync(resolve(cwd(), 'src/components/HomeHero.vue'), 'utf8')
const rule = (selector) => {
  const at = hero.indexOf(`${selector} {`)
  if (at < 0) throw new Error(`규칙이 없습니다: ${selector}`)
  return hero.slice(at, hero.indexOf('}', at))
}

describe('홈 히어로 키워드 칩 테두리 (FR-BID-01.62)', () => {
  it('[1] 1px 테두리 --accent 25%, 바탕 · 글자색 · 모서리는 그대로', () => {
    const chip = rule('.home-hero__keyword')
    expect(chip).toMatch(
      /border:\s*1px solid color-mix\(in srgb, var\(--accent\) 25%, transparent\);/,
    )
    expect(chip).toMatch(/background:\s*var\(--teal-50\);/)
    expect(chip).toMatch(/color:\s*var\(--stage-result-bg\);/)
    expect(chip).toMatch(/border-radius:\s*var\(--radius-sm\);/)
  })

  it('[2] 테두리 1px만큼 안쪽 여백을 줄여 칩 크기 · 줄바꿈이 그대로다 (7px 16px → 6px 15px)', () => {
    expect(rule('.home-hero__keyword')).toMatch(/padding:\s*6px 15px;/)
  })

  // 12/18 예진 5548 확인 뒤 바꿈: 마우스 · 초점이면 바탕은 채우지 않고(그대로) 테두리 · 글자만 --accent-deep, 전환 0.15초
  it('[3] 마우스를 올리거나 키보드 초점이면 바탕은 그대로, 테두리(1px) · 글자만 --accent-deep으로 0.15초', () => {
    const lifted = rule('.home-hero__keyword:hover,\n.home-hero__keyword:focus-visible')
    expect(lifted).toMatch(/border-color:\s*var\(--accent-deep\);/)
    expect(lifted).toMatch(/color:\s*var\(--accent-deep\);/)
    expect(lifted).not.toMatch(/background/)
    expect(lifted).not.toMatch(/border-width|border:/)
    const chip = rule('.home-hero__keyword')
    expect(chip).toMatch(/border-color 150ms ease/)
    expect(chip).toMatch(/color 150ms ease/)
    expect(chip).not.toMatch(/160ms/)
  })
})
