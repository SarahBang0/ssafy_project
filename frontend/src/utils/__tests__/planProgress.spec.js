import { describe, expect, it } from 'vitest'
import * as planProgress from '../planProgress.js'
import { checklistText, progressRatio, progressText } from '../planProgress.js'

// FR-PLAN-02.7 진행률·표시 글자 (docs/tdd/FR-PLAN-02/FR-PLAN-02.7.md 케이스 1~8)
describe('checklistText (체크리스트 글자)', () => {
  it('[1] 4개 중 2개 끝나면 「체크리스트 2/4」이다', () => {
    expect(checklistText(2, 4)).toBe('체크리스트 2/4')
  })

  it.each([
    [0, 0],
    [3, 0],
  ])('[2] 완료 %s, 전체 %s이면 「체크리스트 없음」이다', (done, total) => {
    expect(checklistText(done, total)).toBe('체크리스트 없음')
  })

  it.each([
    [4, 4, '체크리스트 4/4'],
    [0, 4, '체크리스트 0/4'],
  ])('[3] 완료 %s, 전체 %s이면 「%s」이다', (done, total, expected) => {
    expect(checklistText(done, total)).toBe(expected)
  })

  it('[4] 1/3이면 「체크리스트 1/3」이다', () => {
    expect(checklistText(1, 3)).toBe('체크리스트 1/3')
  })

  it('[5] 완료가 전체보다 큰 (5, 4)이면 전체에 맞춰 「체크리스트 4/4」이다', () => {
    expect(checklistText(5, 4)).toBe('체크리스트 4/4')
  })

  it.each([-1, 2.5, null, undefined, '2', NaN])(
    '[6] 완료가 %o이면 0으로 보고 「체크리스트 0/4」이다',
    (done) => {
      expect(checklistText(done, 4)).toBe('체크리스트 0/4')
    },
  )

  it.each([-4, 2.5, null, undefined, '4', Infinity])(
    '[7] 전체가 %o이면 없는 것으로 보고 「체크리스트 없음」이다',
    (total) => {
      expect(checklistText(2, total)).toBe('체크리스트 없음')
    },
  )
})

describe('progressText (진행률 글자)', () => {
  it('[1] 4개 중 2개 끝나면 「진행률 2/4」이다', () => {
    expect(progressText(2, 4)).toBe('진행률 2/4')
  })

  it.each([
    [0, 0],
    [3, 0],
  ])('[2] 완료 %s, 전체 %s이면 「진행률 없음」이다', (done, total) => {
    expect(progressText(done, total)).toBe('진행률 없음')
  })

  it.each([
    [4, 4, '진행률 4/4'],
    [0, 4, '진행률 0/4'],
  ])('[3] 완료 %s, 전체 %s이면 「%s」이다', (done, total, expected) => {
    expect(progressText(done, total)).toBe(expected)
  })

  it('[4] 1/3이면 「진행률 1/3」이다', () => {
    expect(progressText(1, 3)).toBe('진행률 1/3')
  })

  it('[5] 완료가 전체보다 큰 (5, 4)이면 전체에 맞춰 「진행률 4/4」이다', () => {
    expect(progressText(5, 4)).toBe('진행률 4/4')
  })

  it.each([-1, 2.5, null, undefined, '2', NaN])(
    '[6] 완료가 %o이면 0으로 보고 「진행률 0/4」이다',
    (done) => {
      expect(progressText(done, 4)).toBe('진행률 0/4')
    },
  )

  it.each([-4, 2.5, null, undefined, '4', Infinity])(
    '[7] 전체가 %o이면 없는 것으로 보고 「진행률 없음」이다',
    (total) => {
      expect(progressText(2, total)).toBe('진행률 없음')
    },
  )
})

describe('progressRatio (진행 비율)', () => {
  it('[1] 4개 중 2개 끝나면 0.5이다', () => {
    expect(progressRatio(2, 4)).toBe(0.5)
  })

  it.each([
    [0, 0],
    [3, 0],
  ])('[2] 완료 %s, 전체 %s이면 null이다', (done, total) => {
    expect(progressRatio(done, total)).toBeNull()
  })

  it.each([
    [4, 4, 1],
    [0, 4, 0],
  ])('[3] 완료 %s, 전체 %s이면 %s이다', (done, total, expected) => {
    expect(progressRatio(done, total)).toBe(expected)
  })

  it('[4] 1/3이면 반올림하지 않고 1 / 3 그대로이다', () => {
    expect(progressRatio(1, 3)).toBe(1 / 3)
  })

  it('[5] 완료가 전체보다 큰 (5, 4)이면 1이다', () => {
    expect(progressRatio(5, 4)).toBe(1)
  })

  it.each([-1, 2.5, null, undefined, '2', NaN])('[6] 완료가 %o이면 0으로 보고 0이다', (done) => {
    expect(progressRatio(done, 4)).toBe(0)
  })

  it.each([-4, 2.5, null, undefined, '4', Infinity])('[7] 전체가 %o이면 null이다', (total) => {
    expect(progressRatio(2, total)).toBeNull()
  })
})

describe('모듈이 내보내는 것', () => {
  it('[8] checklistText·progressText·progressRatio 3개만 내보낸다 (D-day 함수 없음)', () => {
    expect(Object.keys(planProgress).sort()).toEqual(
      ['checklistText', 'progressRatio', 'progressText'].sort(),
    )
  })
})
