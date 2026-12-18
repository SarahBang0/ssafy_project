import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

// FR-BID-01.36 배포 검수 1.5차 홈 (H1 · H3 · H4). 테스트는 CSS를 그리지 않아 스타일 글자를 직접 읽는다 (deployReview15.spec.js와 같은 방식)
const read = (path) => readFileSync(resolve(cwd(), path), 'utf8')
const rule = (css, selector) => {
  const at = css.indexOf(`${selector} {`)
  if (at < 0) throw new Error(`규칙이 없습니다: ${selector}`)
  return css.slice(at, css.indexOf('}', at))
}

describe('배포 검수 1.5차 홈 (FR-BID-01.36)', () => {
  // FR-BID-01.62(12/18 예진): 마우스 · 초점 때 바탕을 --teal-100으로 채우던 것을 그만두고(바탕 그대로), 전환 160 → 150ms
  it('H1 키워드 칩은 --teal-50, 마우스 · 초점이면 2px 떠오르고 바탕은 그대로, 동작 줄이기면 떠오르지 않는다', () => {
    const hero = read('src/components/HomeHero.vue')
    expect(rule(hero, '.home-hero__keyword')).toMatch(/background:\s*var\(--teal-50\)/)
    expect(rule(hero, '.home-hero__keyword')).toMatch(/transform 150ms/)
    const lifted = rule(hero, '.home-hero__keyword:hover,\n.home-hero__keyword:focus-visible')
    expect(lifted).toMatch(/translateY\(-2px\)/)
    expect(lifted).not.toMatch(/background/)
    expect(lifted).not.toMatch(/underline/)
    const reduced = hero.slice(hero.indexOf('@media (prefers-reduced-motion: reduce)'))
    expect(reduced).toMatch(/\.home-hero__keyword:focus-visible \{\s*transform:\s*none/)
  })

  it('H3 왼쪽 분야 카드 묶음은 오른쪽 목록 높이로 늘어나고 진행선은 3초다 (FR-BID-01.42에서 3.5 → 3초)', () => {
    const fields = read('src/components/home/HomeTodayFields.vue')
    expect(rule(fields, '.today-fields')).toMatch(/align-items:\s*stretch/)
    expect(rule(fields, '.today-fields__tab')).toMatch(/flex:\s*1 1 0/)
    expect(rule(fields, '.today-fields__progress')).toMatch(/today-fields-progress 3s /)
  })

  it('H4 세 칸 사이 64px · 그림 125px · ㄱ자 모서리 4px · 뒤 흰 판이 칸 양옆으로 넓다', () => {
    const intro = read('src/components/home/HomeIntro.vue')
    expect(rule(intro, '.home-intro__steps')).toMatch(/gap:\s*64px/)
    expect(rule(intro, '.home-intro__img')).toMatch(/width:\s*125px/)
    expect(rule(intro, '.home-intro__step::before')).toMatch(
      /border-radius:\s*0 var\(--radius-sm\) 0 0/,
    )
    expect(rule(intro, '.home-intro__steps::before')).toMatch(/inset:\s*-48px -160px/)
  })
})
