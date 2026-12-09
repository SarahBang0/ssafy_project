import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

// 테스트는 CSS를 그리지 않아(스타일 파일이 빈 글이 된다) 설정 파일 글자를 직접 읽어 확인한다.
// FR-MYPAGE-01.9 (디자인 시안 v2, D-95): 본문 폭이 「1280 이상 1012px 고정」(#978)에서 「최대 1176 가운데, 좁으면 좌우 150」으로 바뀌어
// v-container 폭은 settings.scss의 단계 값이 아니라 vuetify-theme.css가 tokens.css 변수로 정한다. 글꼴은 Pretendard (D-96, D-95 1절을 되돌림).
const settings = readFileSync(resolve(cwd(), 'src/styles/settings.scss'), 'utf8')
const theme = readFileSync(resolve(cwd(), 'src/styles/vuetify-theme.css'), 'utf8')
const tokens = readFileSync(resolve(cwd(), 'src/styles/tokens.css'), 'utf8')

describe('Vuetify SASS 설정 (settings.scss)', () => {
  it('앱 글꼴 첫째는 Pretendard Variable이다', () => {
    expect(settings).toMatch(/\$body-font-family:\s*\(\s*'Pretendard Variable'/)
  })

  it('v-container 최대 폭은 본문 폭 변수(--content-max · --page-gutter)를 쓴다', () => {
    expect(theme).toMatch(/\.v-container\s*\{[^}]*var\(--content-max\)[^}]*var\(--page-gutter\)/)
    expect(tokens).toMatch(/--content-max:\s*1176px/)
    expect(tokens).toMatch(/--page-gutter:\s*150px/)
  })
})
