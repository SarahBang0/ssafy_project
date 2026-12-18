import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, describe, expect, it } from 'vitest'

import CategoryField from '@/components/conditions/CategoryField.vue'
import SearchFilterPanel from '@/components/SearchFilterPanel.vue'

// FR-BID-02.29 분류 고르기 칸: 열림 테두리 청록 1px · 목록 모양 (공고 검색 「분류」 · 맞춤 조건 「관심 분류」 공통).
// jsdom은 CSS를 그리지 않아 모양은 tokens.css 글자와 목록 class · 칸 구조로 확인한다 (searchReview2.spec.js와 같은 방식).
globalThis.visualViewport ??= {
  width: 1024,
  height: 768,
  offsetLeft: 0,
  offsetTop: 0,
  scale: 1,
  addEventListener() {},
  removeEventListener() {},
}

const ITEMS = [
  { type: 'subheader', title: '용역' },
  { title: 'SW 및 시스템 개발 (2)', value: 'SW 및 시스템 개발' },
  { title: '교육서비스 (1)', value: '교육서비스' },
]

const tokens = readFileSync(resolve(cwd(), 'src/styles/tokens.css'), 'utf8')
const rule = (selector) => {
  const at = tokens.indexOf(`${selector} {`)
  if (at < 0) throw new Error(`규칙이 없습니다: ${selector}`)
  return tokens.slice(at, tokens.indexOf('}', at))
}

const wrappers = []
afterEach(() => {
  wrappers.splice(0).forEach((w) => w.unmount())
})

async function openMenu(component, props) {
  const wrapper = mount(component, { props, attachTo: document.body })
  wrappers.push(wrapper)
  await wrapper.find('.v-field').trigger('mousedown')
  await flushPromises()
  await new Promise((resolve) => setTimeout(resolve, 50))
  return wrapper
}
const rows = () => [...document.body.querySelectorAll('.ui-category-menu .v-list-item')]
const rowOf = (name) =>
  rows().find((el) => el.querySelector('.ui-category-menu__name')?.textContent === name)

describe('분류 고르기 칸 (FR-BID-02.29)', () => {
  // FR-BID-02.30이 앞선다: .ui-field 한정 → 사이트 전체 outlined 칸 (앱 · 팝업 틀 안)
  it('1번 열림 테두리: outlined 칸이 초점이어도 청록 1px (Vuetify 2px · .text-primary를 특이도와 !important로 이긴다), 오류 칸은 제외', () => {
    const css = rule(
      ':is(.v-application, .v-overlay-container)\n  .v-field--variant-outlined.v-field--focused:not(.v-field--error)\n  .v-field__outline',
    )
    expect(css).toMatch(/--v-field-border-width:\s*1px/)
    expect(css).toMatch(/color:\s*var\(--accent-strong\)\s*!important/)
  })

  it('2 · 3번 목록: 두 칸 모두 공통 class .ui-category-menu 안에 그려지고 묶음 제목은 --sub 작은 글자 · 바탕 없음', async () => {
    await openMenu(SearchFilterPanel, { categories: ITEMS })
    expect(document.body.querySelectorAll('.ui-category-menu .v-list-subheader')).toHaveLength(1)
    wrappers.splice(0).forEach((w) => w.unmount())

    await openMenu(CategoryField, { items: ITEMS, inputId: 'cat' })
    expect(document.body.querySelectorAll('.ui-category-menu .v-list-subheader')).toHaveLength(1)

    const head = rule('.ui-category-menu .v-list-subheader.v-list-subheader')
    expect(head).toMatch(/color:\s*var\(--sub\)/)
    expect(head).toMatch(/background:\s*none/)
    expect(rule('.v-menu > .v-overlay__content.v-select__content.ui-category-menu')).toMatch(
      /box-shadow:\s*var\(--shadow-float\)/,
    )
  })

  it('4번 건수: 이름과 「(2)」가 따로 감싸이고 글자는 「이름 (건수)」 그대로, 값은 이름', async () => {
    await openMenu(SearchFilterPanel, { categories: ITEMS })

    const row = rowOf('SW 및 시스템 개발')
    expect(row.querySelector('.ui-category-menu__count').textContent).toBe('(2)')
    expect(row.textContent.trim()).toBe('SW 및 시스템 개발 (2)')
    expect(rule('.ui-category-menu .ui-category-menu__count')).toMatch(/color:\s*var\(--sub\)/)
  })

  it('2번 고른 항목: 공고 검색은 고른 값, 맞춤 조건은 이미 넣은 항목 오른쪽에 ✓(읽지 않음)가 있고 다른 항목엔 없다', async () => {
    await openMenu(SearchFilterPanel, { categories: ITEMS, filter: { category: '교육서비스' } })
    const picked = rowOf('교육서비스')
    expect(picked.classList).toContain('v-list-item--active')
    expect(
      picked.querySelector('.lucide-check').closest('.v-icon').getAttribute('aria-hidden'),
    ).toBe('true')
    expect(rowOf('SW 및 시스템 개발').querySelector('.lucide-check')).toBeNull()
    wrappers.splice(0).forEach((w) => w.unmount())

    await openMenu(CategoryField, { items: ITEMS, inputId: 'cat2', modelValue: ['교육서비스'] })
    expect(
      rowOf('교육서비스')
        .querySelector('.lucide-check')
        .closest('.v-icon')
        .getAttribute('aria-hidden'),
    ).toBe('true')
    expect(rowOf('SW 및 시스템 개발').querySelector('.lucide-check')).toBeNull()
  })
})
