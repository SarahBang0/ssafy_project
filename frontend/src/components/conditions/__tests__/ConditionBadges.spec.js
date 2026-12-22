import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it } from 'vitest'

import ConditionBadges from '@/components/conditions/ConditionBadges.vue'

// FR-MATCH-01.21 조건 배지 컴포넌트 (화면 체크리스트 1~7번, 8·9번은 사람이 본다)

const EMPTY = {
  includeKeywords: [],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}
const ALL = {
  includeKeywords: ['시스템 구축', '유지관리', '챗봇'],
  excludeKeywords: ['공사'],
  budgetMin: 50000000,
  budgetMax: 500000000,
  categories: ['정보시스템 개발'],
  negotiationOnly: true,
}
const keywords = (prefix, count) => Array.from({ length: count }, (_, i) => `${prefix}${i + 1}`)
const MANY = {
  ...EMPTY,
  includeKeywords: keywords('관심', 7),
  categories: keywords('분류', 6),
}

// 포커스 확인을 위해 문서에 붙인다
let wrapper
const mountBadges = (props) => {
  wrapper = mount(ConditionBadges, { props, attachTo: document.body })
  return wrapper
}
afterEach(() => wrapper?.unmount())

const badgesIn = (kind) =>
  wrapper.findAll(`[data-testid="condition-group-${kind}"] [data-testid="condition-badge"]`)
const group = (kind) => wrapper.find(`[data-testid="condition-group-${kind}"]`)
const moreButtons = () => wrapper.findAll('[data-testid="condition-more"]')
const collapseButton = () => wrapper.find('[data-testid="condition-collapse"]')

describe('ConditionBadges (FR-MATCH-01.21)', () => {
  // FR-BID-01.64 3번(12/21): 값이 배지(점선 칩)에서 글자로 바뀌어 [1][2]의 「제외 배지만 점선」 기대를 뺐다 (묶음 순서 · 머리글 · 값 글자 기대는 그대로).
  it('[1][2] 묶음·머리글이 관심·제외·예산·분류·협상 순서이고 협상은 머리글이 없다', () => {
    mountBadges({ conditions: ALL })

    const groups = wrapper.findAll('[data-testid^="condition-group-"]')
    expect(groups.map((g) => g.attributes('data-testid'))).toEqual([
      'condition-group-include',
      'condition-group-exclude',
      'condition-group-budget',
      'condition-group-category',
      'condition-group-negotiation',
    ])
    expect(
      groups.map((g) => g.find('.text-caption').exists() && g.find('.text-caption').text()),
    ).toEqual(['관심', '제외', '예산', '분류', false])
    const badges = wrapper.findAll('[data-testid="condition-badge"]')
    expect(badges.map((b) => b.text())).toEqual([
      '시스템 구축',
      '유지관리',
      '챗봇',
      '공사',
      '5,000만원 ~ 5억원',
      '정보시스템 개발',
      '제안서 평가만',
    ])
    expect(wrapper.find('.condition-badge--exclude').exists()).toBe(false)
  })

  // FR-BID-01.64 3번: 묶음 이름만 민트 배지(.condition-badges__name), 값은 글자, 협상은 이름 없이 「제안서 평가만」이 같은 배지
  it('[FR-BID-01.64 3] 묶음 이름과 「제안서 평가만」이 이름 배지이고, 다른 값은 배지가 아니라 글자다', () => {
    mountBadges({ conditions: ALL })

    const names = wrapper.findAll('.condition-badges__name')
    expect(names.map((n) => n.text())).toEqual(['관심', '제외', '예산', '분류', '제안서 평가만'])
    const plain = wrapper
      .findAll('[data-testid="condition-badge"]')
      .filter((b) => !b.classes('condition-badges__name'))
    expect(plain.map((b) => b.text())).toEqual([
      '시스템 구축',
      '유지관리',
      '챗봇',
      '공사',
      '5,000만원 ~ 5억원',
      '정보시스템 개발',
    ])
    expect(wrapper.find('.v-chip').exists()).toBe(false)
  })

  it('[FR-BID-01.64 3] 묶음 사이에만 읽기 프로그램에 안 읽히는 작대기가 있다 (묶음 수 - 1개, 값 사이에는 없다)', () => {
    mountBadges({ conditions: ALL })

    const bars = wrapper.findAll('.condition-badges__bar')
    expect(bars).toHaveLength(4)
    expect(bars.every((b) => b.attributes('aria-hidden') === 'true')).toBe(true)
    expect(bars.every((b) => b.text() === '')).toBe(true)
    // 작대기는 각 묶음의 맨 앞(첫 묶음 제외)에 있고 값 칸 안에는 없다
    expect(
      wrapper.find('[data-testid="condition-group-include"] .condition-badges__bar').exists(),
    ).toBe(false)
    expect(wrapper.findAll('.condition-badges__values .condition-badges__bar')).toHaveLength(0)
  })

  it('[3] 관심 7개·분류 6개면 배지 5개와 「+2」·「+1」이 보이고 접근 이름이 붙는다', () => {
    mountBadges({ conditions: MANY })

    expect(badgesIn('include')).toHaveLength(5)
    expect(badgesIn('category')).toHaveLength(5)
    const more = moreButtons()
    expect(more.map((b) => b.text())).toEqual(['+2', '+1'])
    expect(more.map((b) => b.attributes('aria-label'))).toEqual([
      '관심 키워드 2개 더 보기',
      '분류 1개 더 보기',
    ])
    expect(collapseButton().exists()).toBe(false)
  })

  it('[3] 관심이 꼭 5개면 「+N」이 없다', () => {
    mountBadges({ conditions: { ...EMPTY, includeKeywords: keywords('관심', 5) } })

    expect(badgesIn('include')).toHaveLength(5)
    expect(moreButtons()).toHaveLength(0)
  })

  it('[4] 「+2」를 누르면 모두 보이고 「+N」은 사라지며 포커스가 「접기」로 간다', async () => {
    mountBadges({ conditions: MANY })

    await moreButtons()[0].trigger('click')

    expect(badgesIn('include')).toHaveLength(7)
    expect(badgesIn('category')).toHaveLength(6)
    expect(moreButtons()).toHaveLength(0)
    expect(collapseButton().text()).toBe('접기')
    expect(document.activeElement).toBe(collapseButton().element)
  })

  it('[5] 「접기」를 누르면 다시 5개씩 보이고 포커스가 첫 「+N」으로 간다', async () => {
    mountBadges({ conditions: MANY })
    await moreButtons()[0].trigger('click')

    await collapseButton().trigger('click')

    expect(badgesIn('include')).toHaveLength(5)
    expect(badgesIn('category')).toHaveLength(5)
    expect(collapseButton().exists()).toBe(false)
    expect(document.activeElement).toBe(moreButtons()[0].element)
  })

  it('[6] 펼친 뒤 새 conditions가 오면 다시 접힌다', async () => {
    mountBadges({ conditions: MANY })
    await moreButtons()[0].trigger('click')

    await wrapper.setProps({ conditions: { ...MANY } })

    expect(badgesIn('include')).toHaveLength(5)
    expect(moreButtons()).toHaveLength(2)
    expect(collapseButton().exists()).toBe(false)
  })

  it('[7] dimmedKinds의 배지만 흐리고 그 묶음마다 화면 읽기용 안내가 한 번씩 붙는다', () => {
    mountBadges({ conditions: ALL, dimmedKinds: ['category', 'negotiation'] })

    const dimmed = wrapper
      .findAll('[data-testid="condition-badge"]')
      .filter((b) => b.classes('condition-badge--dimmed'))
    expect(dimmed.map((b) => b.text())).toEqual(['정보시스템 개발', '제안서 평가만'])
    expect(wrapper.text().split('사전규격에는 적용되지 않습니다')).toHaveLength(3)
    expect(group('category').text()).toContain('사전규격에는 적용되지 않습니다')
    expect(group('negotiation').text()).toContain('사전규격에는 적용되지 않습니다')
    expect(group('include').text()).not.toContain('사전규격에는 적용되지 않습니다')
  })
})
