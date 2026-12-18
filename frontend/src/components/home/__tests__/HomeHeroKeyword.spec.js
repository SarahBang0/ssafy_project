// FR-BID-01.62 (7차 추가 지시 S28): 홈 히어로 키워드 칩에 옅은 청록 테두리, 마우스 · 초점이면 바탕을 채운다.
// 12/18 14:20 예진 정정: 평소 테두리 = 이전 호버 테두리(--accent 50%). 호버 · 초점은 바탕 채움(--teal-100) + 같은 테두리, 160ms.
// jsdom은 CSS를 그리지 않아 스타일 원문으로 고정하고(homeReview15.spec.js와 같은 방식), 크기 · 모양은 크롬 캡처로 본다.
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

const hero = readFileSync(resolve(cwd(), 'src/components/HomeHero.vue'), 'utf8')
const theme = readFileSync(resolve(cwd(), 'src/styles/vuetify-theme.css'), 'utf8')
const themeRule = (selector) => {
  const at = theme.indexOf(`${selector} {`)
  if (at < 0) throw new Error(`규칙이 없습니다: ${selector}`)
  return theme.slice(at, theme.indexOf('}', at))
}
const rule = (selector) => {
  const at = hero.indexOf(`${selector} {`)
  if (at < 0) throw new Error(`규칙이 없습니다: ${selector}`)
  return hero.slice(at, hero.indexOf('}', at))
}

describe('홈 히어로 키워드 칩 테두리 (FR-BID-01.62)', () => {
  // 12/18 14:34 예진 정정: 평소 테두리 = 마우스 · 초점 바탕색 --teal-100
  it('[1] 1px 테두리 --teal-100(마우스 · 초점 바탕과 같은 토큰), 바탕 · 글자색 · 모서리는 그대로', () => {
    const chip = rule('.home-hero__keyword')
    expect(chip).toMatch(/border:\s*1px solid var\(--teal-100\);/)
    expect(chip).toMatch(/background:\s*var\(--teal-50\);/)
    expect(chip).toMatch(/color:\s*var\(--stage-result-bg\);/)
    expect(chip).toMatch(/border-radius:\s*var\(--radius-sm\);/)
  })

  it('[2] 테두리 1px만큼 안쪽 여백을 줄여 칩 크기 · 줄바꿈이 그대로다 (7px 16px → 6px 15px)', () => {
    expect(rule('.home-hero__keyword')).toMatch(/padding:\s*6px 15px;/)
  })

  // 12/18 14:34 예진 정정: 테두리는 채운 바탕과 같은 색 그대로(묻혀 안 보이게), 두께 1px 그대로, 키보드 초점 링은 그대로
  it('[3] 마우스를 올리거나 키보드 초점이면 바탕 --teal-100 채움 + 테두리도 --teal-100(1px 그대로), 초점 링을 지우지 않는다, 160ms', () => {
    const lifted = rule('.home-hero__keyword:hover,\n.home-hero__keyword:focus-visible')
    expect(lifted).toMatch(/background:\s*var\(--teal-100\);/)
    expect(lifted).toMatch(/border-color:\s*var\(--teal-100\);/)
    // 주석은 빼고 선언만 본다
    expect(lifted.replace(/\/\*[\s\S]*?\*\//g, '')).not.toMatch(
      /border(-width)?:|accent-deep|outline/,
    )
    expect(rule('.home-hero__keyword')).toMatch(/border-color 160ms ease/)
  })

  // 12/18 예진: 키보드 초점 링은 버튼(.v-btn)과 같은 청록 2px(사이트 공통 규칙 파일에서 같은 값)
  it('[4] 키보드 초점 링은 사이트 공통 규칙에서 버튼과 같은 값(2px solid --accent-strong, 2px 띄움)이다', () => {
    const decl = (css) =>
      css
        .split('\n')
        .map((line) => line.trim())
        .filter((line) => line.startsWith('outline'))
    const chip = themeRule('.home-hero__keyword:focus-visible')
    expect(chip).toMatch(/outline:\s*2px solid var\(--accent-strong\);/)
    expect(chip).toMatch(/outline-offset:\s*2px;/)
    expect(decl(chip)).toEqual(decl(themeRule('.v-btn:focus-visible')))
  })
})
