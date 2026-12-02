import { describe, expect, it } from 'vitest'

import { cardMetaLine, stateChips } from '@/utils/planCardText'

// FR-PLAN-02.8 체크리스트 [2]: 대화상자 머리 줄과 상태 칩 글자
const NOW = new Date('2026-12-02T10:00:00+09:00')
const card = {
  stage: 'PREP',
  targetType: 'BID',
  closeAt: '2026-12-03T17:00:00+09:00',
  canceled: false,
  closed: false,
  checklistDone: 2,
  checklistTotal: 4,
}

describe('planCardText', () => {
  it('[2] stateChips: 일반 카드는 비고, 취소됨·마감 지남 순서로 담는다', () => {
    expect(stateChips(card)).toEqual([])
    expect(stateChips({ ...card, canceled: true, closed: true })).toEqual(['취소됨', '마감 지남'])
  })

  it('[2] cardMetaLine: 공고 찜은 「준비 단계 · 마감 … · 진행률 2/4」다', () => {
    expect(cardMetaLine(card, NOW)).toBe('준비 단계 · 마감 12/03 (목) 17:00 · 진행률 2/4')
  })

  it('[2] cardMetaLine: 사전규격 찜은 의견 마감 글자, 항목 0개면 「진행률 없음」이다', () => {
    const preSpec = {
      ...card,
      stage: 'PRE_SPEC',
      targetType: 'PRE_SPEC',
      checklistDone: 0,
      checklistTotal: 0,
    }
    expect(cardMetaLine(preSpec, NOW)).toBe('사전규격 단계 · 의견 마감 12/03 (목) · 진행률 없음')
  })

  it('[2] cardMetaLine: 마감일이 없으면 「마감일 미정」이다', () => {
    expect(cardMetaLine({ ...card, closeAt: null }, NOW)).toBe(
      '준비 단계 · 마감일 미정 · 진행률 2/4',
    )
  })
})
