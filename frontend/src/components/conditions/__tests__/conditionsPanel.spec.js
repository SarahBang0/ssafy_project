import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import barSource from '@/components/conditions/ConditionsBar.vue?raw'
import ConditionsForm from '@/components/conditions/ConditionsForm.vue'
import formSource from '@/components/conditions/ConditionsForm.vue?raw'

// FR-MATCH-01.27: 입찰 현황 조건 바꾸기 판 하나로 (테두리 없음 · --bg2 · 안쪽 상자 없음)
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

describe('입찰 현황 펼친 판 (FR-MATCH-01.27)', () => {
  it('boxed 펼친 판은 테두리가 없고 바탕이 --bg2이며 모서리는 그대로다', () => {
    const css = rule(barSource, '.conditions-bar--boxed .conditions-bar__box')

    expect(css).toMatch(/border:\s*(0|none)\s*;/)
    expect(css).toContain('background: var(--bg2)')
    expect(css).not.toContain('border-radius')
    expect(rule(barSource, '.conditions-bar__box')).toContain('border-radius: var(--radius-md)')
  })

  it('boxed가 아닌 판(맞춤 공고 줄)의 규칙은 그대로다: 윗선만, 바탕 지정 없음', () => {
    const css = rule(barSource, '.conditions-bar:not(.conditions-bar--boxed) .conditions-bar__box')

    expect(css).toContain('border-top: 1px solid var(--line)')
    expect(css).not.toContain('background')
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
