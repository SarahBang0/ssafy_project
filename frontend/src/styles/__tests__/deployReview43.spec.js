import { mount } from '@vue/test-utils'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import SideNav from '@/components/layout/SideNav.vue'
import UiButton from '@/components/ui/UiButton.vue'

// FR-BID-01.43 배포 검수 3차 공통 (테스트는 CSS를 그리지 않아 스타일 파일 글자를 직접 읽는다, deployReview.spec.js와 같은 방식)
const read = (path) => readFileSync(resolve(cwd(), path), 'utf8')
const tokens = read('src/styles/tokens.css')
const theme = read('src/styles/vuetify-theme.css')

describe('배포 검수 3차 공통 (FR-BID-01.43)', () => {
  it('1 UiButton primary: 바탕 --accent-deep · 마우스 올림 --accent-deeper · 글자 흰색(검정 --ink 아님)', () => {
    const wrapper = mount(UiButton, { props: { variant: 'primary' }, slots: { default: '저장' } })
    expect(wrapper.classes()).toContain('ui-btn--primary')
    const source = read('src/components/ui/UiButton.vue')
    expect(source).toMatch(
      /\.ui-btn--primary \{\s*background: var\(--accent-deep\) !important;\s*color: var\(--white\) !important;/,
    )
    expect(source).toMatch(/\.ui-btn--primary:hover \{\s*background: var\(--accent-deeper\)/)
    expect(source).not.toMatch(/\.ui-btn--primary \{[^}]*var\(--ink\)/)
  })

  it('1 Vuetify 채운 버튼(color="primary" · "grey-darken-4")도 청록, 쪽 번호 지금 쪽은 제외', () => {
    const rule = theme.match(
      /\.v-btn\.v-btn--variant-flat:is\(\.bg-primary, \.bg-grey-darken-4\):not\(\.list-pagination__btn\) \{([^}]*)\}/,
    )
    expect(rule).not.toBeNull()
    expect(rule[1]).toMatch(/background-color: var\(--accent-deep\) !important/)
    expect(rule[1]).toMatch(/color: var\(--white\) !important/)
    expect(theme).toMatch(
      /:not\(\.list-pagination__btn\):hover \{\s*background-color: var\(--accent-deeper\)/,
    )
    // 테마 primary는 입력 칸 초점 · 체크도 쓰므로 그대로 둔다
    expect(read('src/plugins/vuetify.js')).toMatch(/primary: '#111111'/)
  })

  it('1 화면에 따로 적은 검정 주 버튼(적용 · 회원가입)도 청록', () => {
    const filter = read('src/components/SearchFilterPanel.vue')
    expect(filter).toMatch(/\.filter-panel__apply \{[^}]*background: var\(--accent-deep\)/)
    const header = read('src/components/layout/AppHeader.vue')
    expect(header).toMatch(/\.app-header__signup \{[^}]*background: var\(--accent-deep\)/)
    expect(header).toMatch(/\.app-header__signup:hover \{\s*background: var\(--accent-deeper\)/)
  })

  it('2 LNB 머리칸: --lnb-head 바탕 + Bold (바탕 · 글자색은 FR-MYPAGE-01.25가 --accent-deep · --white로 바꿈)', () => {
    expect(tokens).toMatch(/--lnb-head:\s*var\(--accent-deep\);/)
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/:p(.*)*', component: { render: () => null } }],
    })
    const wrapper = mount(SideNav, {
      props: { title: '커뮤니티', groups: [] },
      global: { plugins: [router] },
    })
    expect(wrapper.find('.side-nav__head').text()).toBe('커뮤니티')
    const source = read('src/components/layout/SideNav.vue')
    expect(source).toMatch(
      /\.side-nav__head \{[^}]*font-weight: 700;[^}]*color: var\(--white\);\s*background: var\(--lnb-head\)/,
    )
  })

  it('3 목록 · 표 윗선: .ui-list · .ui-table는 1px --line (굵은 검정 윗선 없음)', () => {
    expect(tokens).toMatch(/\.ui-list \{[^}]*border-top: 1px solid var\(--line\)/)
    expect(tokens).toMatch(/\.ui-table \{[^}]*border-top: 1px solid var\(--line\)/)
    expect(tokens).not.toMatch(/border-top: 2px solid var\(--ink\)/)
  })
})
