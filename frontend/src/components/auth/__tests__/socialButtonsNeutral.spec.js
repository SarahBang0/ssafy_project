import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

// FR-USER-10.22 (2차 추가 지시 X2): 구글 · 네이버 버튼은 구글 Neutral 테마(바탕 --bg, 테두리 없음, 마우스 올림 · 키보드 초점 그림자).
// 테스트는 CSS를 그리지 않아 스타일 글자를 직접 읽는다 (homeReview15.spec.js와 같은 방식)
const read = (path) => readFileSync(resolve(cwd(), path), 'utf8')
const rule = (css, selector) => {
  const at = css.indexOf(`${selector} {`)
  if (at < 0) throw new Error(`규칙이 없습니다: ${selector}`)
  return css.slice(at, css.indexOf('}', at))
}

describe('구글 · 네이버 버튼 Neutral 테마 (FR-USER-10.22)', () => {
  it.each([
    ['google', 'src/components/auth/GoogleLoginButton.vue'],
    ['naver', 'src/components/auth/NaverLoginButton.vue'],
  ])(
    '%s 버튼은 바탕 --bg · 테두리 없음이고, 마우스 올림과 키보드 초점에 카드 들림 그림자, 초점 테두리는 :focus-visible에만 있다',
    (name, path) => {
      const tokens = read('src/styles/tokens.css')
      expect(tokens).toMatch(/--google-btn-bg:\s*var\(--bg\);/)
      expect(tokens).toMatch(/--naver-btn-bg:\s*var\(--google-btn-bg\);/)

      const css = read(path)
      const btn = rule(css, `.${name}-login__btn`)
      expect(btn).toMatch(new RegExp(`background:\\s*var\\(--${name}-btn-bg\\)`))
      expect(btn).toMatch(/border:\s*none/)
      const lifted = rule(
        css,
        `.${name}-login__btn:hover:not(:disabled),\n.${name}-login__btn:focus-visible`,
      )
      expect(lifted).toMatch(/box-shadow:\s*var\(--shadow-card-lift\)/)
      expect(css).toMatch(
        new RegExp(
          `\\.${name}-login__btn:focus-visible \\{\\s*outline:\\s*2px solid var\\(--accent\\)`,
        ),
      )
      expect(css).not.toMatch(new RegExp(`\\.${name}-login__btn:focus\\s*\\{`))
    },
  )
})
