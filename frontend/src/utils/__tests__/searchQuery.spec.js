import { describe, expect, it } from 'vitest'
import { parseSearchQuery } from '../searchQuery.js'

// FR-BID-02.8 주소 쿼리 → 검색 조건 (docs/tdd/FR-BID-02/FR-BID-02.8.md 케이스 1~10)
// 결과는 toStrictEqual로 전체 객체를 비교한다. 값이 없는 칸은 키 자체가 없어야 한다.
const BASE = { page: 1, sort: 'latest', negotiation: false, includeClosed: false }
const expected = (fields = {}) => ({ ...BASE, ...fields })

const PRICE_KEYS = ['minPrice', 'maxPrice']
const DATE_KEYS = ['closeFrom', 'closeTo']
const TOGGLE_KEYS = ['negotiation', 'includeClosed']
const TEXT_KEYS = ['keyword', 'agency', 'category']

describe('parseSearchQuery (FR-BID-02.8)', () => {
  it.each([
    ['빈 쿼리', {}],
    ['모르는 키(size, foo)', { size: '50', foo: 'x' }],
  ])('[1] %s이면 기본 조건만 돌려준다', (_label, query) => {
    expect(parseSearchQuery(query)).toStrictEqual(expected())
  })

  it.each([
    ['  시스템 구축  ', '시스템 구축'],
    ['　가나　', '가나'],
  ])('[2] 검색어 %j는 앞뒤 공백을 지워 %j가 된다', (input, keyword) => {
    expect(parseSearchQuery({ keyword: input })).toStrictEqual(expected({ keyword }))
  })

  it.each([['   '], [''], [null]])('[2] 검색어 %j는 없음이다', (input) => {
    expect(parseSearchQuery({ keyword: input })).toStrictEqual(expected())
  })

  it('[3] keyword가 여러 번이면 첫 값만 쓴다', () => {
    expect(parseSearchQuery({ keyword: ['가', '나'] })).toStrictEqual(expected({ keyword: '가' }))
  })

  it('[3] page가 여러 번이면 첫 값만 쓴다', () => {
    expect(parseSearchQuery({ page: ['2', '3'] })).toStrictEqual(expected({ page: 2 }))
  })

  it('[3] 배열 첫 값이 null이면 다음 값을 보지 않고 없음이다', () => {
    expect(parseSearchQuery({ keyword: [null, '가'] })).toStrictEqual(expected())
  })

  it.each([
    ['3', 3],
    ['007', 7],
    ['2147483647', 2147483647],
  ])('[4] page %j는 %i이다', (input, page) => {
    expect(parseSearchQuery({ page: input })).toStrictEqual(expected({ page }))
  })

  it.each([['0'], ['-1'], ['abc'], ['1.5'], [''], [' 3 '], ['+3'], ['2147483648'], [null]])(
    '[4] page %j는 1로 보정한다',
    (input) => {
      expect(parseSearchQuery({ page: input })).toStrictEqual(expected({ page: 1 }))
    },
  )

  it.each([['closeAt'], ['price'], ['latest']])('[5] sort %j는 그대로 쓴다', (sort) => {
    expect(parseSearchQuery({ sort })).toStrictEqual(expected({ sort }))
  })

  it.each([['foo'], [''], ['CLOSEAT'], [null]])('[5] sort %j는 latest가 된다', (input) => {
    expect(parseSearchQuery({ sort: input })).toStrictEqual(expected({ sort: 'latest' }))
  })

  describe.each(PRICE_KEYS)('[6] 예산 칸 %s', (key) => {
    it.each([
      ['1,000', 1000],
      [' 5 000 ', 5000],
      ['0', 0],
      ['9007199254740991', 9007199254740991],
    ])('%j는 %i이다', (input, value) => {
      expect(parseSearchQuery({ [key]: input })).toStrictEqual(expected({ [key]: value }))
    })

    it.each([['abc'], ['-1'], ['1.5'], [''], ['１０００'], ['9007199254740992']])(
      '%j는 없음이다',
      (input) => {
        expect(parseSearchQuery({ [key]: input })).toStrictEqual(expected())
      },
    )
  })

  it('[7] 최소가 최대보다 크면 둘 다 없음이다', () => {
    expect(parseSearchQuery({ minPrice: '5000', maxPrice: '1000' })).toStrictEqual(expected())
  })

  it('[7] 최소와 최대가 같으면 둘 다 있다', () => {
    expect(parseSearchQuery({ minPrice: '1000', maxPrice: '1000' })).toStrictEqual(
      expected({ minPrice: 1000, maxPrice: 1000 }),
    )
  })

  it('[7] 최대가 형식이 틀리면 최소만 있다', () => {
    expect(parseSearchQuery({ minPrice: '1000', maxPrice: 'abc' })).toStrictEqual(
      expected({ minPrice: 1000 }),
    )
  })

  describe.each(DATE_KEYS)('[8] 마감일 칸 %s', (key) => {
    it.each([['2026-12-03'], ['2024-02-29']])('%j는 그대로 쓴다', (input) => {
      expect(parseSearchQuery({ [key]: input })).toStrictEqual(expected({ [key]: input }))
    })

    it.each([
      ['2026/12/03'],
      ['20261203'],
      ['2026-02-30'],
      ['2025-02-29'],
      ['2026-12-3'],
      [' 2026-12-03'],
    ])('%j는 없음이다', (input) => {
      expect(parseSearchQuery({ [key]: input })).toStrictEqual(expected())
    })
  })

  it('[8] 시작일이 종료일보다 늦으면 둘 다 없음이다', () => {
    expect(parseSearchQuery({ closeFrom: '2026-12-10', closeTo: '2026-12-03' })).toStrictEqual(
      expected(),
    )
  })

  it('[8] 시작일과 종료일이 같으면 둘 다 있다', () => {
    expect(parseSearchQuery({ closeFrom: '2026-12-03', closeTo: '2026-12-03' })).toStrictEqual(
      expected({ closeFrom: '2026-12-03', closeTo: '2026-12-03' }),
    )
  })

  it('[8] 시작일 형식이 틀리면 종료일만 있다', () => {
    expect(parseSearchQuery({ closeFrom: '2026/12/03', closeTo: '2026-12-03' })).toStrictEqual(
      expected({ closeTo: '2026-12-03' }),
    )
  })

  describe.each(TOGGLE_KEYS)('[9] 켜기 칸 %s', (key) => {
    it("'true'는 true이다", () => {
      expect(parseSearchQuery({ [key]: 'true' })).toStrictEqual(expected({ [key]: true }))
    })

    it.each([['false'], ['1'], [''], ['TRUE'], [null]])('%j는 false이다', (input) => {
      expect(parseSearchQuery({ [key]: input })).toStrictEqual(expected({ [key]: false }))
    })
  })

  describe.each(TEXT_KEYS)('[10] 글자 칸 %s (100자 경계)', (key) => {
    it('앞뒤 공백 + 100자는 공백을 지운 100자이다', () => {
      const value = '가'.repeat(100)
      expect(parseSearchQuery({ [key]: `  ${value}  ` })).toStrictEqual(expected({ [key]: value }))
    })

    it('101자는 없음이다', () => {
      expect(parseSearchQuery({ [key]: '가'.repeat(101) })).toStrictEqual(expected())
    })

    it('이모지 50개(UTF-16 100)는 그대로 쓴다', () => {
      const value = '😀'.repeat(50)
      expect(parseSearchQuery({ [key]: value })).toStrictEqual(expected({ [key]: value }))
    })

    it('이모지 51개(UTF-16 102)는 없음이다', () => {
      expect(parseSearchQuery({ [key]: '😀'.repeat(51) })).toStrictEqual(expected())
    })
  })

  it("[10] agency '  조달청  '은 '조달청'이 된다", () => {
    expect(parseSearchQuery({ agency: '  조달청  ' })).toStrictEqual(expected({ agency: '조달청' }))
  })

  it("[10] category ' 정보통신 '은 '정보통신'이 된다", () => {
    expect(parseSearchQuery({ category: ' 정보통신 ' })).toStrictEqual(
      expected({ category: '정보통신' }),
    )
  })

  it('[10] category 빈 문자열은 없음이다', () => {
    expect(parseSearchQuery({ category: '' })).toStrictEqual(expected())
  })
})
