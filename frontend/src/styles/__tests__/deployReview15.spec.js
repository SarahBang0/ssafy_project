import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

// FR-BID-01.35 배포 검수 1.5차 공통 (테스트는 CSS를 그리지 않아 스타일 파일 글자를 직접 읽는다, deployReview.spec.js와 같은 방식)
const read = (path) => readFileSync(resolve(cwd(), path), 'utf8')
const tokens = read('src/styles/tokens.css')
const theme = read('src/styles/vuetify-theme.css')
const rule = (css, selector) => {
  const at = css.indexOf(`${selector} {`)
  if (at < 0) throw new Error(`규칙이 없습니다: ${selector}`)
  return css.slice(at, css.indexOf('}', at))
}

describe('배포 검수 1.5차 공통 (FR-BID-01.35)', () => {
  it('G1 마우스 초점에는 테두리가 없고, Vuetify 버튼의 두 번째 테두리 · 탭 회색 상자를 끈다', () => {
    expect(rule(theme, ':focus:not(:focus-visible)')).toMatch(/outline:\s*none/)
    expect(rule(theme, '.v-btn::after')).toMatch(/display:\s*none/)
    expect(rule(theme, '.v-tab.v-btn > .v-btn__overlay')).toMatch(/display:\s*none/)
    expect(rule(theme, '.v-btn:focus-visible')).toMatch(
      /outline:\s*2px solid var\(--accent-strong\)/,
    )
  })

  it('G2 입력 칸은 테두리 없이 --field-bg(FR-MYPAGE-01.29), 누르면 청록 1px, 조건 칸 높이 40', () => {
    expect(
      rule(theme, ':is(.v-application, .v-overlay-container) .v-field.v-field--variant-outlined'),
    ).toMatch(/background:\s*var\(--field-bg\)/)
    expect(rule(theme, '.v-field--variant-outlined .v-field__outline')).toMatch(
      /--v-field-border-opacity:\s*0/,
    )
    expect(theme).toMatch(
      /\.v-field--variant-outlined\.v-field--focused \.v-field__outline \{\s*color:\s*var\(--accent-strong\)/,
    )
    expect(tokens).toMatch(/--field-h:\s*40px/)
    expect(rule(tokens, '.ui-field-label')).toMatch(/color:\s*var\(--sub\)/)
  })

  it('입력 칸 바탕은 --bg보다 연한 --field-bg이고, 페이지 바탕 위 칸과 못 고르는 칸은 --bg를 유지한다 (FR-MYPAGE-01.29)', () => {
    expect(tokens).toMatch(/--field-bg:\s*#f7f7f8;/)
    expect(tokens).toMatch(/--bg:\s*#f2f2f2;/)
    expect(rule(tokens, '.ui-field-on-page')).toMatch(/--field-bg:\s*var\(--bg\)/)
    expect(
      rule(theme, ':is(.v-application, .v-overlay-container) .v-field.v-field--disabled'),
    ).toMatch(/--field-bg:\s*var\(--bg\)/)
    for (const [path, selector] of [
      ['src/components/ui/UiSelect.vue', '\n.ui-select__field'],
      ['src/components/ui/UiRangeField.vue', '\n.ui-range'],
    ]) {
      expect(rule(read(path), selector)).toMatch(/background:\s*var\(--field-bg\)/)
    }
    for (const view of ['FollowingView', 'admin/CollectLogsView']) {
      expect(read(`src/views/${view}.vue`)).toContain('ui-field-on-page')
    }
    // FR-MYPAGE-01.30: 조건 바꾸기 상자 · 맞춤 조건 수정은 흰 카드 위라 --field-bg를 그대로 쓴다
    for (const view of ['CompanyConditionsView', 'MyPageSummaryView']) {
      expect(read(`src/views/${view}.vue`)).not.toContain('ui-field-on-page')
    }
  })

  it('내 정보 두 표의 값 칸은 --white 바탕이고 그 안 입력칸은 --field-bg다 (FR-MYPAGE-01.29)', () => {
    for (const [path, selector] of [
      ['src/components/mypage/MyInfoCard.vue', '\n.my-info-card__value'],
      ['src/components/mypage/PasswordField.vue', '\n.password-field__value'],
    ]) {
      expect(rule(read(path), selector)).toMatch(/background:\s*var\(--white\)/)
    }
    expect(read('src/views/MyPageView.vue')).not.toContain('ui-field-on-page')
  })

  it('G3 보조 버튼은 테두리 없이 --bg, 마우스 올리면 --bg-hover (Vuetify outlined · UiButton line 모두)', () => {
    const base = rule(theme, ':is(.v-application, .v-overlay-container) .v-btn--variant-tonal')
    expect(base).toMatch(/background:\s*var\(--bg\)/)
    expect(base).toMatch(/border:\s*0/)
    expect(theme).toMatch(
      /--variant-tonal:not\(\.text-error\):hover \{\s*background:\s*var\(--bg-hover\)/,
    )
    const button = read('src/components/ui/UiButton.vue')
    expect(rule(button, '.ui-btn--line')).toMatch(/background:\s*var\(--bg\)/)
    expect(rule(button, '.ui-btn--line:hover')).toMatch(/var\(--bg-hover\)/)
  })

  it('G6 로그인 버튼 마우스 올림 · 현재 화면, 검색 · 알림 종 마우스 올림은 --teal-50', () => {
    const header = read('src/components/layout/AppHeader.vue')
    expect(header).toMatch(
      /\.app-header__text-btn:hover,\s*\.app-header__text-btn\.v-btn--active \{\s*background:\s*var\(--teal-50\)/,
    )
    expect(tokens).toMatch(/\.ui-icon-hover\.v-btn:hover,[^{]*\{\s*background:\s*var\(--teal-50\)/)
    expect(read('src/components/layout/HeaderSearch.vue')).toMatch(/class="ui-icon-hover"/)
    expect(read('src/components/notification/NotificationBell.vue')).toMatch(/ui-icon-hover/)
  })

  it('G7 푸터는 위 선 없이 --teal-50 바탕 + 위로 퍼지는 청록 그림자', () => {
    const footer = rule(read('src/components/layout/AppFooter.vue'), '.app-footer')
    expect(footer).toMatch(/background:\s*var\(--teal-50\)/)
    expect(footer).toMatch(/box-shadow:\s*var\(--shadow-footer\)/)
    expect(footer).not.toMatch(/border-top/)
    expect(tokens).toMatch(/--shadow-footer:\s*0 -\d+px/)
  })

  it('G5 링크 효과: 마우스 올리면 빛이 한 번 지나가고, 동작 줄이기면 움직이지 않는다', () => {
    expect(tokens).toMatch(
      /ui-more-link:hover \.ui-more-link__text,[^{]*\{\s*animation:\s*ui-more-glint [^;]* 1 /,
    )
    const reduce = tokens.slice(
      tokens.indexOf('@media (prefers-reduced-motion: reduce)', tokens.indexOf('ui-more-glint')),
    )
    expect(reduce.slice(0, 600)).toMatch(/animation:\s*none/)
  })
})
