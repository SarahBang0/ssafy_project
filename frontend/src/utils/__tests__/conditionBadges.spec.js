import { describe, expect, it } from 'vitest'
import { toConditionBadgeGroups } from '../conditionBadges.js'

// FR-MATCH-01.21 조건 배지 규칙 순수 함수 (수용 기준 1~4)
// 결과는 toEqual로 전체 목록을 비교한다. 묶음이 더 있거나 모자라거나 순서가 다르면 실패한다.

// 저장한 적 없는 응답 모양 (getConditions 6키)
const EMPTY_CONDITIONS = {
  includeKeywords: [],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}

describe('toConditionBadgeGroups (FR-MATCH-01.21)', () => {
  it('[1] 6키가 모두 있으면 관심·제외·예산·분류·협상 다섯 묶음이 이 순서로 나온다', () => {
    const conditions = {
      includeKeywords: ['시스템 구축', '유지관리', '챗봇'],
      excludeKeywords: ['공사'],
      budgetMin: 50000000,
      budgetMax: 500000000,
      categories: ['정보시스템 개발'],
      negotiationOnly: true,
    }

    expect(toConditionBadgeGroups(conditions)).toEqual([
      { kind: 'include', title: '관심', values: ['시스템 구축', '유지관리', '챗봇'] },
      { kind: 'exclude', title: '제외', values: ['공사'] },
      { kind: 'budget', title: '예산', values: ['5,000만원 ~ 5억원'] },
      { kind: 'category', title: '분류', values: ['정보시스템 개발'] },
      { kind: 'negotiation', title: null, values: ['제안서 평가만'] },
    ])
  })

  it('[2] 제외 키워드만 있으면 제외 묶음 하나만 나온다', () => {
    const conditions = { ...EMPTY_CONDITIONS, excludeKeywords: ['공사'] }

    expect(toConditionBadgeGroups(conditions)).toEqual([
      { kind: 'exclude', title: '제외', values: ['공사'] },
    ])
  })

  it.each([
    ['하한만 5,000만원', '5,000만원 이상', { budgetMin: 50000000, budgetMax: null }],
    ['상한만 3억원', '3억원 이하', { budgetMin: null, budgetMax: 300000000 }],
    ['하한 0', '0원 이상', { budgetMin: 0, budgetMax: null }],
  ])('[3] 예산이 %s이면 예산 묶음 하나의 글자는 「%s」이다', (_label, text, budget) => {
    const conditions = { ...EMPTY_CONDITIONS, ...budget }

    expect(toConditionBadgeGroups(conditions)).toEqual([
      { kind: 'budget', title: '예산', values: [text] },
    ])
  })

  it.each([
    ['저장한 적 없는 응답 모양', EMPTY_CONDITIONS],
    ['null', null],
  ])('[4] 조건이 %s이면 빈 목록이다', (_label, conditions) => {
    expect(toConditionBadgeGroups(conditions)).toEqual([])
  })
})
