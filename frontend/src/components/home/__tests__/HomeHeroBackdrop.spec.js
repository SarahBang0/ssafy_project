// FR-BID-01.61 (7차 추가 지시 S27): 홈 히어로에서만 배경(SiteBackdrop) 선 · 빛을 약 28% 연하게, 왼쪽 글자 뒤에 옅은 흰 빛.
// jsdom은 ::before · 그라데이션 · color-mix를 계산하지 못해 스타일 원문으로 고정하고, 실제 모양 · 경계선은 크롬 캡처로 본다.
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

const read = (path) => {
  const text = readFileSync(resolve(cwd(), path), 'utf8')
  return text.slice(text.indexOf('<style'))
}
// 선택자 하나의 규칙 본문 (처음 나오는 것)
const rule = (css, selector) => {
  const at = css.indexOf(`${selector} {`)
  if (at < 0) return null
  return css.slice(at, css.indexOf('\n}', at))
}

const HEROES = [
  {
    name: '로그인 전 HomeHero',
    file: 'src/components/HomeHero.vue',
    inner: '.home-hero__inner',
    text: '.home-hero__text',
    glow: '0.55',
  },
  {
    name: '로그인 후 HomeMain',
    file: 'src/components/home/HomeMain.vue',
    inner: '.home-main__inner',
    text: '.home-main__left',
    // FR-BID-01.71: 흰 빛 33% → 16.5%. 요구사항 변경으로 기대를 고침
    glow: '0.165',
  },
]

// 흰 막은 로그인 전 홈에만 있다. FR-BID-01.71: 로그인 전 28% → 11%, 로그인 후 없음. 요구사항 변경으로 기대를 고침
describe('첫 화면 흰 막 (FR-BID-01.61 · 01.71)', () => {
  const hero = '.home-hero'
  const veilPct = 11
  const css = read('src/components/HomeHero.vue')

  it(`[1] 히어로 구역 전체에 바탕색 ${veilPct}% 막을 깔아 뒤 배경 선 · 빛을 ${veilPct}% 연하게 한다`, () => {
    const veil = rule(css, `${hero}::before`)
    expect(veil).not.toBeNull()
    expect(veil).toMatch(/content:\s*''/)
    expect(veil).toMatch(/position:\s*absolute/)
    expect(veil).toMatch(/inset:\s*0/)
    expect(veil).toMatch(
      new RegExp(
        `background:\\s*color-mix\\(in srgb, var\\(--page-bg\\) ${veilPct}%, transparent\\)`,
      ),
    )
    expect(veil).toMatch(/pointer-events:\s*none/)
    expect(rule(css, hero)).toMatch(/position:\s*relative/)
  })

  it('[2] 막의 아래 끝은 경계선 없이 사라진다: 아래로 갈수록 0까지 꺾이는 곳 없는 마스크', () => {
    const veil = rule(css, `${hero}::before`)
    expect(veil).toMatch(/mask-image:\s*linear-gradient\(\s*to bottom/)
    expect(veil).toMatch(/transparent 100%\s*\)/)
  })

  it('[1] 로그인 후 HomeMain에는 흰 막이 없다', () => {
    const main = read('src/components/home/HomeMain.vue')
    expect(main).not.toContain('.home-main::before')
    // 장식 층(HomeHeroDrift)이 이 구역을 기준으로 깔린다
    expect(rule(main, '.home-main')).toMatch(/position:\s*relative/)
  })
})

describe.each(HEROES)(
  '$name 첫 화면 배경 (FR-BID-01.61 · 01.63)',
  ({ file, inner, text, glow: glowCenter }) => {
    const css = read(file)

    it('[3] 글자 · 그림(3D 찰떡)은 막 위에 온다', () => {
      expect(rule(css, inner)).toMatch(/position:\s*relative/)
      expect(rule(css, inner)).toMatch(/z-index:\s*1/)
    })

    it(`[4] 왼쪽 글자 덩어리 뒤에 가운데 흰색 ${glowCenter} → 바깥 0%인 타원 빛, 가장자리가 보이지 않는다`, () => {
      const glow = rule(css, `${text}::before`)
      expect(glow).not.toBeNull()
      expect(glow).toMatch(/position:\s*absolute/)
      expect(glow).toMatch(/z-index:\s*-1/)
      expect(glow).toMatch(/pointer-events:\s*none/)
      expect(glow).toMatch(
        new RegExp(
          `radial-gradient\\(\\s*ellipse closest-side,\\s*rgb\\(255 255 255 \\/ ${glowCenter.replace('.', '\\.')}\\) 0%`,
        ),
      )
      expect(glow).toMatch(/transparent 100%\s*\)/)
      // 글자 뒤 빛이 쌓임 기준(글자 덩어리) 안에서 글자 아래에 깔린다
      expect(rule(css, text)).toMatch(/position:\s*relative/)
      expect(rule(css, text)).toMatch(/isolation:\s*isolate|z-index:\s*1/)
    })

    // FR-BID-01.63: 가운데 값만 바꾸고 smoothstep 정지점 9개(12.5% 간격) 비율은 그대로라 둘레에 선이 생기지 않는다
    it('[4] 흰 빛 정지점은 가운데 값 × smoothstep 비율(1 · 0.957 · 0.844 · 0.684 · 0.5 · 0.316 · 0.156 · 0.043 · 0)이다', () => {
      const glow = rule(css, `${text}::before`)
      const alphas = [...glow.matchAll(/rgb\(255 255 255 \/ ([\d.]+)\) ([\d.]+)%/g)].map(
        ([, a, at]) => [Number(a), Number(at)],
      )
      const ratio = [1, 0.957, 0.844, 0.684, 0.5, 0.316, 0.156, 0.043]
      expect(alphas.map(([, at]) => at)).toEqual([0, 12.5, 25, 37.5, 50, 62.5, 75, 87.5])
      alphas.forEach(([a], i) => expect(a).toBeCloseTo(Number(glowCenter) * ratio[i], 2))
    })
  },
)

describe('다른 화면 배경은 그대로 (FR-BID-01.61)', () => {
  it('[5] SiteBackdrop 자체의 진하기(마스크 · 선 · 점)는 바꾸지 않는다', () => {
    const css = read('src/components/layout/SiteBackdrop.vue')
    expect(css).toMatch(/--backdrop-inner: rgb\(0 0 0 \/ 0\.04\);/)
    expect(css).toMatch(/fill-opacity: 0\.32;/)
    expect(css).not.toMatch(/home-hero|home-main/)
  })
})
