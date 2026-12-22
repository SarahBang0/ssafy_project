// FR-BID-01.53 (D-111): 홈은 한 구역씩 넘기지 않고 자유 스크롤한다.
// jsdom은 CSS를 그리지 않으므로 규칙 글자로 본다 (모양 · 휠 동작은 크롬 캡처와 작은 휠 연속 확인으로 본다)
import { existsSync, readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'

import { describe, expect, it } from 'vitest'

import homeSectionsSource from '@/components/HomeSections.vue?raw'
import homeHeroSource from '@/components/HomeHero.vue?raw'
import homeIntroSource from '@/components/home/HomeIntro.vue?raw'
import homeMainSource from '@/components/home/HomeMain.vue?raw'
import homeMatchedSource from '@/components/home/HomeMatched.vue?raw'
import homeViewSource from '@/views/HomeView.vue?raw'

// CSS 파일은 ?raw로 읽으면 테스트 설정에서 빈 글자가 되므로 파일을 직접 읽는다
const tokensSource = readFileSync(resolve(cwd(), 'src/styles/tokens.css'), 'utf8')

const style = (source) => source.slice(source.indexOf('<style'))
// header(예: '@media (max-width: 599.98px)')로 시작하는 블록마다 중괄호 안 글자를 모은다
function blocks(source, header) {
  const found = []
  let from = 0
  while ((from = source.indexOf(header, from)) !== -1) {
    const open = source.indexOf('{', from)
    let depth = 1
    let i = open + 1
    while (depth > 0 && i < source.length) {
      if (source[i] === '{') depth++
      if (source[i] === '}') depth--
      i++
    }
    found.push(source.slice(open + 1, i - 1))
    from = i
  }
  return found
}
// 선택자 규칙 하나의 몸통 (가장 바깥 · 미디어 쿼리 안 모두)
const rules = (css, selector) =>
  [
    ...css.matchAll(
      new RegExp(`(^|\\n)\\s*${selector.replace(/\./g, '\\.')}\\s*\\{([^}]*)\\}`, 'g'),
    ),
  ].map((m) => m[2])

describe('홈 자유 스크롤 규칙 (FR-BID-01.53)', () => {
  it('[1] 홈 스타일에 한 구역씩 넘김(scroll-snap · 부드러운 스크롤 · home-snap-root)이 없다', () => {
    const css = style(homeViewSource)
    expect(css).not.toMatch(/scroll-snap/)
    expect(css).not.toMatch(/scroll-behavior/)
    expect(homeViewSource).not.toMatch(/home-snap/)
  })

  it('[2] 첫 화면(히어로 · 로그인 메인)만 폭 960 · 높이 700 이상에서 「화면 − 헤더」 높이, 내용 세로 가운데다', () => {
    const [first] = blocks(
      style(homeViewSource),
      '@media (min-width: 960px) and (min-height: 700px)',
    )
    expect(first).toBeDefined()
    expect(first).toMatch(/\.home-hero,\s*\.home-main\s*\{/)
    expect(first).toMatch(/min-height:\s*calc\(100svh - var\(--header-h\)\)/)
    expect(first).toMatch(/justify-content:\s*center/)
    expect(first).not.toMatch(/home-sections|home-intro|home-matched/)
  })

  it('[3] 아래 구역은 한 화면 높이가 없다: 어느 홈 구역에도 100svh · 100vh 높이 · home-snap이 없다', () => {
    for (const source of [homeSectionsSource, homeIntroSource, homeMatchedSource]) {
      expect(style(source)).not.toMatch(/100s?vh/)
      expect(source).not.toMatch(/home-snap|data-snap-label/)
    }
    for (const source of [homeHeroSource, homeMainSource]) {
      expect(source).not.toMatch(/home-snap|data-snap-label/)
    }
  })

  it('[3] 마감 임박 · 오늘 띠, 맞춤 공고, 서비스 소개는 위아래 여백을 같은 토큰 --home-section-pad로 쓰고 폭마다 따로 덮지 않는다', () => {
    const cases = [
      [homeSectionsSource, '.home-sections__band'],
      [homeMatchedSource, '.home-matched'],
      [homeIntroSource, '.home-intro'],
    ]
    for (const [source, selector] of cases) {
      const bodies = rules(style(source), selector)
      expect(bodies.length).toBeGreaterThan(0)
      expect(bodies.join('\n')).toMatch(/padding-block:\s*var\(--home-section-pad\)/)
      // 다른 숫자 여백(padding-block: 72px · padding: 56px … 같은 덮어쓰기)이 없다
      for (const body of bodies) {
        expect(body).not.toMatch(/padding-block:\s*\d/)
        expect(body).not.toMatch(/padding:\s*\d+px\s+var/)
      }
    }
  })

  // FR-BID-01.67 (요구사항 변경): 전 값은 128 · 104 · 56px
  it('[3] --home-section-pad는 1440 이상 88px, 1440 미만 72px, 600 미만 44px이다', () => {
    const root = blocks(tokensSource, ':root')[0]
    expect(root).toMatch(/--home-section-pad:\s*88px/)
    const under1440 = blocks(tokensSource, '@media (max-width: 1439.98px)').join('\n')
    expect(under1440).toMatch(/--home-section-pad:\s*72px/)
    const under600 = blocks(tokensSource, '@media (max-width: 599.98px)').join('\n')
    expect(under600).toMatch(/--home-section-pad:\s*44px/)
  })

  // FR-BID-01.60 (요구사항 변경, 6차 지시 S26): 전에는 점 표시 파일이 없고 홈이 부르지 않는다고 기대했다. 자유 스크롤 그대로 점 표시만 되살린다
  it('[6] 오른쪽 세로 구역 점 표시(HomeScrollProgress)를 홈이 부르고, 구역 표시는 data-home-section이다', () => {
    expect(existsSync(resolve(cwd(), 'src/components/home/HomeScrollProgress.vue'))).toBe(true)
    expect(homeViewSource).toMatch(/<HomeScrollProgress \/>/)
    for (const source of [
      homeHeroSource,
      homeMainSource,
      homeMatchedSource,
      homeSectionsSource,
      homeIntroSource,
    ]) {
      expect(source).toMatch(/data-home-section="[^"]+"/)
    }
  })
})
