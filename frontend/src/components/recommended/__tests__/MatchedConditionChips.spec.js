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

  it('분류만이면 분류 칩 1개: soft 톤, 숨은 「분류 」, 보이는 글자 · title은 이름만. 키워드도 soft 톤, 「외 n」은 버튼 · 링크가 아니다', () => {
    const only = mountChips([], '소프트웨어개발')
    expect(items(only)).toHaveLength(1)
    const cat = items(only)[0]
    expect(cat.classes()).toContain('ui-chip--soft')
    expect(cat.find('.d-sr-only').text()).toBe('분류')
    expect(cat.find('.matched-chips__text').text()).toBe('소프트웨어개발')
    expect(cat.attributes('title')).toBe('소프트웨어개발')

    const w = mountChips(['A', 'B', 'C', 'D'])
    expect(items(w)[0].classes()).toContain('ui-chip--soft')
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

  // FR-BID-01.38 P6: 모든 칩은 같은 회색 바탕, 키워드 · 분류 앞에만 보이는 「#」
  it('P6 키워드 칩은 「#이름」으로 보이고 「#」은 읽기 프로그램에서 숨겨진다', () => {
    const chip = items(mountChips(['AI']))[0]

    expect(chip.text()).toBe('#AI')
    const hash = chip.find('[aria-hidden="true"]')
    expect(hash.text()).toBe('#')
    // 접근성 이름 = aria-hidden을 뺀 글자: 이름만
    const read = chip
      .findAll('span')
      .filter((s) => !s.element.closest('[aria-hidden="true"]'))
      .map((s) => s.text())
      .join('')
    expect(read).toBe('AI')
    expect(chip.attributes('title')).toBe('AI')
  })

  it('P6 분류 칩도 「#」이 앞에 붙고 숨은 「분류」 글자는 그대로이며, 키워드 · 분류 모두 회색(soft) 칩이다', () => {
    const w = mountChips(['AI'], '소프트웨어개발')
    const [kw, cat] = items(w)

    expect(cat.text()).toContain('#')
    expect(cat.find('[aria-hidden="true"]').text()).toBe('#')
    expect(cat.find('.d-sr-only').text()).toBe('분류')
    expect(cat.find('.matched-chips__text').text()).toBe('소프트웨어개발')
    expect([kw, cat].map((c) => c.classes().includes('ui-chip--soft'))).toEqual([true, true])
  })

  it('P6 「외 n」 칩은 같은 회색 칩이고 「#」이 없다', () => {
    const w = mountChips(['A', 'B', 'C', 'D'])
    const more = items(w)[3]

    expect(more.classes()).toContain('ui-chip--soft')
    expect(more.text()).not.toContain('#')
    expect(more.find('[aria-hidden="true"]').text()).toBe('외 1')
  })
})

// FR-BID-01.64 바뀜 2: plain이면 칩 대신 「#디자인 #AI」 글자. 3개 · 「외 n」 · 읽기 규칙은 칩과 같다
describe('MatchedConditionChips plain (FR-BID-01.64 바뀜 2)', () => {
  const mountPlain = (keywords, category) =>
    mount(MatchedConditionChips, {
      props: { plain: true, conditions: toMatchedConditions(keywords, category) },
    })

  it('칩(UiChip) 없이 「#이름」 글자이고, 분류 앞 숨은 「분류 」 · 목록 이름 「맞은 조건」이 칩과 같다', () => {
    const w = mountPlain(['디자인'], 'AI')

    expect(w.find('.ui-chip').exists()).toBe(false)
    expect(w.attributes('role')).toBe('list')
    expect(w.attributes('aria-label')).toBe('맞은 조건')
    expect(items(w).map((t) => t.text().replace(/\s+/g, ''))).toEqual(['#디자인', '#분류AI'])
    expect(items(w)[1].find('.d-sr-only').text()).toBe('분류')
  })

  it('4개 이상이면 앞 3개 + 「외 n」이고 읽기 문구 · title이 칩 모드와 같다, 0개면 그리지 않는다', () => {
    const plain = mountPlain(['A', 'B', 'C', '데이터'], '소프트웨어개발')
    const chips = mountChips(['A', 'B', 'C', '데이터'], '소프트웨어개발')

    expect(items(plain)).toHaveLength(4)
    const more = plain.find('.matched-chips__more')
    expect(more.attributes('title')).toBe(chips.find('.matched-chips__more').attributes('title'))
    expect(more.find('.d-sr-only').text()).toBe('외 2개: 데이터, 분류 소프트웨어개발')
    expect(mountPlain([], null).html()).toBe('<!--v-if-->')
  })
})
