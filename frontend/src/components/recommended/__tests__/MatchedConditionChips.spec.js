import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import MatchedConditionChips from '@/components/recommended/MatchedConditionChips.vue'
import { toMatchedConditions } from '@/utils/matchedConditions'

// FR-MATCH-02.5 수용 기준 3~6. 말줄임 · 폭은 자동 테스트가 아니라 캡처로 본다 (수용 기준 11).
const mountChips = (keywords, category) =>
  mount(MatchedConditionChips, { props: { conditions: toMatchedConditions(keywords, category) } })
const items = (w) => w.findAll('[role="listitem"]')

describe('MatchedConditionChips (FR-MATCH-02.5)', () => {
  it.each([
    ['키워드 1개', ['A'], undefined, ['A']],
    ['키워드 3개', ['A', 'B', 'C'], undefined, ['A', 'B', 'C']],
  ])('%s: 모두 칩이고 「외」가 없다', (_name, keywords, category, shown) => {
    const w = mountChips(keywords, category)

    expect(items(w).map((c) => c.attributes('title'))).toEqual(shown)
    expect(w.text()).not.toContain('외')
  })

  it.each([
    ['키워드 4개', ['A', 'B', 'C', 'D'], undefined, 1, 'D', '외 1개: D'],
    [
      '키워드 3 + 분류(분류가 숨음)',
      ['A', 'B', 'C'],
      '소프트웨어개발',
      1,
      '소프트웨어개발',
      '외 1개: 분류 소프트웨어개발',
    ],
    [
      '키워드 4 + 분류',
      ['A', 'B', 'C', '데이터'],
      '소프트웨어개발',
      2,
      '데이터, 소프트웨어개발',
      '외 2개: 데이터, 분류 소프트웨어개발',
    ],
  ])('%s: 3개 + 「외 n」, title은 숨은 이름만', (_name, keywords, category, n, title, read) => {
    const w = mountChips(keywords, category)

    const all = items(w)
    expect(all).toHaveLength(4)
    expect(all.slice(0, 3).map((c) => c.attributes('title'))).toEqual(['A', 'B', 'C'])
    const more = all[3]
    expect(more.find('[aria-hidden="true"]').text()).toBe(`외 ${n}`)
    expect(more.attributes('title')).toBe(title)
    expect(more.find('.d-sr-only').text()).toBe(read)
  })

  it('분류만이면 분류 칩 1개: line 톤, 숨은 「분류 」, 보이는 글자 · title은 이름만. 키워드는 keyword 톤, 「외 n」은 버튼 · 링크가 아니다', () => {
    const only = mountChips([], '소프트웨어개발')
    expect(items(only)).toHaveLength(1)
    const cat = items(only)[0]
    expect(cat.classes()).toContain('ui-chip--line')
    expect(cat.find('.d-sr-only').text()).toBe('분류')
    expect(cat.find('.matched-chips__text').text()).toBe('소프트웨어개발')
    expect(cat.attributes('title')).toBe('소프트웨어개발')

    const w = mountChips(['A', 'B', 'C', 'D'])
    expect(items(w)[0].classes()).toContain('ui-chip--keyword')
    expect(items(w)[0].find('.d-sr-only').exists()).toBe(false)
    expect(w.find('.matched-chips').attributes()).toMatchObject({
      role: 'list',
      'aria-label': '맞은 조건',
    })
    expect(w.find('button, a, [role="button"], [tabindex]').exists()).toBe(false)
  })

  it('맞은 조건이 0개면 아무것도 그리지 않는다', () => {
    const w = mountChips([], undefined)

    expect(w.find('.matched-chips').exists()).toBe(false)
    expect(w.html()).not.toContain('role="list"')
  })
})
