import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import SearchBox from '@/components/SearchBox.vue'

// FR-BID-02.28 (2차 추가 지시 X4 · X5). 테스트는 CSS를 그리지 않아 스타일 글자를 직접 읽는다 (homeReview15.spec.js와 같은 방식)
const read = (path) => readFileSync(resolve(cwd(), path), 'utf8')
const rule = (css, selector) => {
  const at = css.indexOf(`${selector} {`)
  if (at < 0) throw new Error(`규칙이 없습니다: ${selector}`)
  return css.slice(at, css.indexOf('}', at))
}

describe('공고 검색 검색창 · 분류 칸 (FR-BID-02.28)', () => {
  it('X4 hero가 아닌 검색창은 흰 바탕을 덮지 않아 G2 회색 칸(--field-bg)이고 모서리 6, 히어로는 흰 바탕 · 모서리 4 그대로', () => {
    const plain = mount(SearchBox)
    expect(plain.find('.v-field').classes()).not.toContain('bg-white')
    const hero = mount(SearchBox, { props: { hero: true } })
    expect(hero.find('.v-field').classes()).toContain('bg-white')

    const css = read('src/components/SearchBox.vue')
    expect(rule(css, '\n.search-box__field :deep(.v-field)')).toMatch(
      /border-radius:\s*var\(--radius-md\)/,
    )
    // 높이는 옆 「검색」 버튼과 같은 --ctl-h (1440 미만 40). 히어로(--search-h 48)는 그대로
    expect(rule(css, '.search-box:not(.search-box--hero) .search-box__field')).toMatch(
      /--v-input-control-height:\s*var\(--ctl-h\)/,
    )
    expect(
      rule(css, '.search-box:not(.search-box--hero) .search-box__field :deep(.v-field__input)'),
    ).toMatch(/min-height:\s*var\(--ctl-h\)/)
    expect(rule(css, '.search-box--hero .search-box__field :deep(.v-field)')).toMatch(
      /border-radius:\s*var\(--radius-sm\)/,
    )
  })

  it('X5 조건 칸 고르기(분류 · 맞춤 조건 중분류)의 자리 글자 input은 칸 높이만큼 늘어 세로 가운데에 있다', () => {
    const tokens = read('src/styles/tokens.css')
    expect(rule(tokens, '.ui-field.v-select .v-field__input > input')).toMatch(/height:\s*100%/)
  })
})
