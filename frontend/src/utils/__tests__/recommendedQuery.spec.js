import { describe, expect, it } from 'vitest'
import {
  isEmptyConditions,
  parseRecommendedPreSpecQuery,
  parseRecommendedQuery,
  toRecommendedQuery,
} from '../recommendedQuery.js'

// FR-MATCH-01.11 맞춤 주소 쿼리 함수 (docs/tdd/FR-MATCH-01/FR-MATCH-01.11.md 케이스 1~10)
// 결과는 toEqual로 전체 객체를 비교한다. 키가 더 있거나 모자라면 실패한다.

// getConditions 응답 6키: 저장한 적 없는 모양
const EMPTY_CONDITIONS = {
  includeKeywords: [],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}

describe('parseRecommendedQuery (FR-MATCH-01.11)', () => {
  it.each([['closeAt'], ['price'], ['score']])('[1] sort %j는 그대로 쓴다', (sort) => {
    expect(parseRecommendedQuery({ sort })).toEqual({ sort, page: 1 })
  })

  it.each([['CLOSEAT'], ['latest'], [''], ['abc']])('[2] sort %j는 score로 보정한다', (sort) => {
    expect(parseRecommendedQuery({ sort })).toEqual({ sort: 'score', page: 1 })
  })

  it('[2] sort가 없으면 score이다', () => {
    expect(parseRecommendedQuery({ page: '2' })).toEqual({ sort: 'score', page: 2 })
  })

  it.each([
    ['3', 3],
    ['2147483647', 2147483647],
    ['007', 7],
  ])('[3] page %j는 %i이다', (input, page) => {
    expect(parseRecommendedQuery({ page: input })).toEqual({ sort: 'score', page })
  })

  it.each([['0'], ['-1'], ['abc'], ['1.5'], ['+2'], [' 2'], ['2147483648'], ['']])(
    '[4] page %j는 1로 보정한다',
    (input) => {
      expect(parseRecommendedQuery({ page: input })).toEqual({ sort: 'score', page: 1 })
    },
  )

  it('[4] page가 없으면 1이다', () => {
    expect(parseRecommendedQuery({ sort: 'price' })).toEqual({ sort: 'price', page: 1 })
  })

  it('[5] 같은 키가 여러 번이면 첫 값만 쓴다', () => {
    expect(parseRecommendedQuery({ sort: ['price', 'closeAt'], page: ['abc', '3'] })).toEqual({
      sort: 'price',
      page: 1,
    })
  })

  it('[5] 값이 null이면 없는 것과 같다 (기본값)', () => {
    expect(parseRecommendedQuery({ sort: null, page: null })).toEqual({ sort: 'score', page: 1 })
  })

  it('[5] size와 모르는 키는 읽지 않아 결과 키가 sort·page 둘뿐이다', () => {
    expect(parseRecommendedQuery({ sort: 'price', size: '50', foo: 'x' })).toEqual({
      sort: 'price',
      page: 1,
    })
  })

  it('[6] 빈 쿼리는 요청 파라미터 모양 { sort: score, page: 1 }이다', () => {
    expect(parseRecommendedQuery({})).toEqual({ sort: 'score', page: 1 })
  })
})

describe('parseRecommendedPreSpecQuery (FR-MATCH-01.11)', () => {
  // FR-BID-01.66 15번(요구사항 변경): 사전규격 탭도 주소의 sort를 읽는다
  it('[7] sort와 page를 돌려준다', () => {
    expect(parseRecommendedPreSpecQuery({ sort: 'price', page: '2' })).toEqual({
      sort: 'price',
      page: 2,
    })
  })

  it('[7] 빈 쿼리는 { sort: score, page: 1 }이다', () => {
    expect(parseRecommendedPreSpecQuery({})).toEqual({ sort: 'score', page: 1 })
  })
})

describe('toRecommendedQuery (FR-MATCH-01.11)', () => {
  it.each([
    ['sort closeAt · page 1', { sort: 'closeAt', page: 1 }, { sort: 'closeAt' }],
    ['sort score · page 2', { sort: 'score', page: 2 }, { page: '2' }],
    ['기본값만', { sort: 'score', page: 1 }, {}],
    ['sort price · page 3', { sort: 'price', page: 3 }, { sort: 'price', page: '3' }],
    ['사전규격 page 2', { page: 2 }, { page: '2' }],
    ['사전규격 page 1', { page: 1 }, {}],
  ])('[8] %s이면 기본값을 빼고 값은 글자로 만든다', (_label, condition, query) => {
    expect(toRecommendedQuery(condition)).toEqual(query)
  })
})

describe('isEmptyConditions (FR-MATCH-01.11)', () => {
  it('[9] 저장한 적 없는 응답 모양이면 참이다', () => {
    expect(isEmptyConditions(EMPTY_CONDITIONS)).toBe(true)
  })

  it.each([
    ['협상만 참', { negotiationOnly: true }],
    ['제외 키워드만 있음', { excludeKeywords: ['유지보수'] }],
    ['분류만 있음', { categories: ['용역'] }],
    ['예산 최소가 0', { budgetMin: 0 }],
    ['예산 최대만 있음', { budgetMax: 100000000 }],
  ])('[10] %s이면 거짓이다', (_label, changed) => {
    expect(isEmptyConditions({ ...EMPTY_CONDITIONS, ...changed })).toBe(false)
  })
})
