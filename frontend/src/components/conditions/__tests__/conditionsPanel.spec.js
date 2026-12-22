import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import barSource from '@/components/conditions/ConditionsBar.vue?raw'
import ConditionsForm from '@/components/conditions/ConditionsForm.vue'
import formSource from '@/components/conditions/ConditionsForm.vue?raw'

// FR-MATCH-01.27 · FR-MYPAGE-01.30: 조건 바꾸기 상자 (흰 바탕 + 옅은 선, 안쪽 상자 없음)
// 테스트는 CSS를 그리지 않아 스타일 글자를 직접 읽는다 (homeReview15.spec.js와 같은 방식)
const rule = (css, selector) => {
  const at = css.indexOf(`${selector} {`)
  if (at < 0) throw new Error(`규칙이 없습니다: ${selector}`)
  return css.slice(at, css.indexOf('}', at))
}

const EMPTY = {
  includeKeywords: [],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}

function mountForm(props = {}) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/', component: { render: () => null } }],
  })
  return mount(ConditionsForm, {
    props: { conditions: EMPTY, ...props },
    global: { plugins: [router] },
  })
}

// 요구사항 변경(FR-MYPAGE-01.30): 「--bg2 판」 · 「맞춤 줄은 윗선만」 · 민트 정리안 상자 기대를 흰 상자 하나로 바꿨다
describe('조건 바꾸기 상자 (FR-MYPAGE-01.30)', () => {
  it('세 곳의 상자는 흰 바탕 + 1px --line이고, 화면별 덮어쓰기 · 민트 판 · 민트 선 · --bg2가 없다', () => {
    const box = rule(barSource, '.conditions-bar__box')
    const page = rule(formSource, '.conditions-form__card--page')

    expect(box).toContain('background: var(--white)')
    expect(box).toContain('border: 1px solid var(--line)')
    expect(box).toContain('border-radius: var(--radius-md)')
    expect(page).toContain('background: var(--white)')
    for (const css of [box, page]) expect(css).toContain('padding: 20px 24px')
    expect(barSource).not.toMatch(/\.conditions-bar__box\s+:deep|--boxed\) \.conditions-bar__box/)
    for (const source of [barSource, formSource]) {
      expect(source).not.toMatch(/var\(--(teal-100|bg2)\)/)
    }
  })

  it('협상 체크 모양(18px 네모)은 폼이 정해 세 곳에 같이 쓴다', () => {
    const square = rule(formSource, '.conditions-form :deep(.ui-toggle-chip::before)')

    expect(square).toContain('width: 18px')
    expect(barSource).not.toContain('ui-toggle-chip')
    for (const inBox of [true, false]) {
      expect(mountForm({ inBox }).find('.v-card').classes()).toContain('conditions-form')
    }
  })
})

describe('ConditionsForm 안쪽 카드 바탕 (FR-MATCH-01.27)', () => {
  it('inBox 카드는 투명 바탕 클래스를 달고, 그 규칙은 바탕을 투명으로 둔다', () => {
    const wrapper = mountForm({ inBox: true })

    expect(wrapper.find('.v-card').classes()).toContain('conditions-form__card--in-box')
    expect(rule(formSource, '.conditions-form__card--in-box')).toContain('background: transparent')
  })

  it('inBox가 아닌 카드(맞춤 조건 화면)는 그대로 테두리 카드다', () => {
    const wrapper = mountForm()

    const card = wrapper.find('.v-card')
    expect(card.classes()).not.toContain('conditions-form__card--in-box')
    expect(card.classes()).toContain('v-card--variant-outlined')
  })
})
