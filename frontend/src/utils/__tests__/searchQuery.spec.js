import { describe, expect, it } from 'vitest'
import { parseSearchQuery, toSearchParams, toSearchQuery } from '../searchQuery.js'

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

// FR-BID-02.9 검색 조건 → 주소 쿼리·요청 파라미터 (docs/tdd/FR-BID-02/FR-BID-02.9.md 케이스 1~10)
// 결과는 toStrictEqual로 없는 키까지 비교하고, 키 순서는 Object.keys로 따로 비교한다.
const QUERY_KEY_ORDER = [
  'keyword',
  'agency',
  'minPrice',
  'maxPrice',
  'closeFrom',
  'closeTo',
  'category',
  'negotiation',
  'includeClosed',
  'sort',
  'page',
]

describe('toSearchQuery·toSearchParams (FR-BID-02.9)', () => {
  const example1 = {
    keyword: '시스템 구축',
    minPrice: 1000000,
    negotiation: true,
    sort: 'price',
    page: 2,
  }
  const example2 = { closeFrom: '2026-12-03', closeTo: '2026-12-03', includeClosed: true, page: 3 }

  it('[1] 기준 예 1의 주소 쿼리는 값이 모두 글자다', () => {
    expect(toSearchQuery(example1)).toStrictEqual({
      keyword: '시스템 구축',
      minPrice: '1000000',
      negotiation: 'true',
      sort: 'price',
      page: '2',
    })
  })

  it('[1] 기준 예 1의 요청 파라미터는 값이 원래 타입이다', () => {
    expect(toSearchParams(example1)).toStrictEqual({
      keyword: '시스템 구축',
      minPrice: 1000000,
      negotiation: true,
      sort: 'price',
      page: 2,
    })
  })

  it('[2] 기준 예 2의 주소 쿼리는 날짜·켜짐·쪽이 글자다', () => {
    expect(toSearchQuery(example2)).toStrictEqual({
      closeFrom: '2026-12-03',
      closeTo: '2026-12-03',
      includeClosed: 'true',
      page: '3',
    })
  })

  it('[2] 기준 예 2의 요청 파라미터에는 sort latest가 늘 담긴다', () => {
    expect(toSearchParams(example2)).toStrictEqual({
      closeFrom: '2026-12-03',
      closeTo: '2026-12-03',
      includeClosed: true,
      sort: 'latest',
      page: 3,
    })
  })

  describe.each([
    ['빈 조건', {}],
    ['02.8 기본 출력', { page: 1, sort: 'latest', negotiation: false, includeClosed: false }],
  ])('[3] %s', (_label, condition) => {
    it('주소 쿼리는 빈 객체다', () => {
      expect(toSearchQuery(condition)).toStrictEqual({})
    })

    it('요청 파라미터는 sort latest와 page 1만 담는다', () => {
      expect(toSearchParams(condition)).toStrictEqual({ sort: 'latest', page: 1 })
    })
  })

  describe('[4] 값 없음 (빈 글자·false·undefined·null)', () => {
    const empty = {
      keyword: '',
      agency: '',
      category: '',
      negotiation: false,
      includeClosed: false,
      minPrice: undefined,
      maxPrice: null,
    }

    it('주소 쿼리에 그 키가 모두 없다', () => {
      expect(toSearchQuery(empty)).toStrictEqual({})
    })

    it('요청 파라미터에는 sort와 page만 있다', () => {
      expect(toSearchParams(empty)).toStrictEqual({ sort: 'latest', page: 1 })
    })
  })

  describe.each([
    ['closeAt', { sort: 'closeAt' }, { sort: 'closeAt', page: 1 }],
    ['price', { sort: 'price' }, { sort: 'price', page: 1 }],
    ['latest', {}, { sort: 'latest', page: 1 }],
  ])('[5] sort %s', (sort, query, params) => {
    it('주소 쿼리는 latest만 뺀다', () => {
      expect(toSearchQuery({ sort })).toStrictEqual(query)
    })

    it('요청 파라미터에는 sort가 그대로 담긴다', () => {
      expect(toSearchParams({ sort })).toStrictEqual(params)
    })
  })

  describe.each([
    ['page 1', { page: 1 }, {}, { sort: 'latest', page: 1 }],
    ['page 2', { page: 2 }, { page: '2' }, { sort: 'latest', page: 2 }],
    ['page 없음', {}, {}, { sort: 'latest', page: 1 }],
  ])('[6] %s', (_label, condition, query, params) => {
    it('주소 쿼리는 page 1과 없음을 생략한다', () => {
      expect(toSearchQuery(condition)).toStrictEqual(query)
    })

    it('요청 파라미터에는 page가 늘 담긴다 (없으면 1)', () => {
      expect(toSearchParams(condition)).toStrictEqual(params)
    })
  })

  describe('[7] 예산 0은 값이다', () => {
    const condition = { minPrice: 0, maxPrice: 0 }

    it('주소 쿼리에 글자 0으로 남는다', () => {
      expect(toSearchQuery(condition)).toStrictEqual({ minPrice: '0', maxPrice: '0' })
    })

    it('요청 파라미터에 숫자 0으로 남는다', () => {
      expect(toSearchParams(condition)).toStrictEqual({
        minPrice: 0,
        maxPrice: 0,
        sort: 'latest',
        page: 1,
      })
    })
  })

  describe('[8] 11칸을 거꾸로 넣어도 07 쿼리 순서로 나온다', () => {
    const reversed = {
      page: 4,
      sort: 'closeAt',
      includeClosed: true,
      negotiation: true,
      category: '정보통신',
      closeTo: '2026-12-31',
      closeFrom: '2026-12-01',
      maxPrice: 5000,
      minPrice: 1000,
      agency: '조달청',
      keyword: '시스템',
    }

    it('주소 쿼리의 키 순서가 07 순서 11개다', () => {
      expect(Object.keys(toSearchQuery(reversed))).toEqual(QUERY_KEY_ORDER)
    })

    it('주소 쿼리의 값은 모두 글자다', () => {
      expect(toSearchQuery(reversed)).toStrictEqual({
        keyword: '시스템',
        agency: '조달청',
        minPrice: '1000',
        maxPrice: '5000',
        closeFrom: '2026-12-01',
        closeTo: '2026-12-31',
        category: '정보통신',
        negotiation: 'true',
        includeClosed: 'true',
        sort: 'closeAt',
        page: '4',
      })
    })

    it('요청 파라미터의 키 순서가 07 순서 11개다', () => {
      expect(Object.keys(toSearchParams(reversed))).toEqual(QUERY_KEY_ORDER)
    })

    it('요청 파라미터의 값은 원래 타입이다', () => {
      expect(toSearchParams(reversed)).toStrictEqual({
        keyword: '시스템',
        agency: '조달청',
        minPrice: 1000,
        maxPrice: 5000,
        closeFrom: '2026-12-01',
        closeTo: '2026-12-31',
        category: '정보통신',
        negotiation: true,
        includeClosed: true,
        sort: 'closeAt',
        page: 4,
      })
    })
  })

  describe('[9] 모르는 키(size, foo)는 쓰지 않는다', () => {
    const condition = { size: 50, foo: 'x', page: 2 }

    it('주소 쿼리에는 page만 남는다', () => {
      expect(toSearchQuery(condition)).toStrictEqual({ page: '2' })
    })

    it('요청 파라미터에는 sort와 page만 남는다', () => {
      expect(toSearchParams(condition)).toStrictEqual({ sort: 'latest', page: 2 })
    })
  })

  it.each([
    [
      '일부 칸',
      { page: 2, sort: 'closeAt', negotiation: false, includeClosed: false, category: '정보통신' },
    ],
    [
      '11칸 모두',
      {
        page: 4,
        sort: 'closeAt',
        negotiation: true,
        includeClosed: true,
        keyword: '시스템',
        agency: '조달청',
        minPrice: 1000,
        maxPrice: 5000,
        closeFrom: '2026-12-01',
        closeTo: '2026-12-31',
        category: '정보통신',
      },
    ],
    ['기본', { page: 1, sort: 'latest', negotiation: false, includeClosed: false }],
  ])('[10] 왕복: %s 조건은 주소 쿼리를 거쳐 02.8로 읽어도 같다', (_label, condition) => {
    expect(parseSearchQuery(toSearchQuery(condition))).toStrictEqual(condition)
  })
})

// BUG-1395: 수요기관 코드 agencyCode. 02.8이 글자로 읽고(빈 값은 없음), 02.9가 agency 바로 뒤 순서로 담는다.
describe('agencyCode (BUG-1395)', () => {
  it('[BUG-1395] 주소의 agencyCode를 글자로 읽는다', () => {
    expect(parseSearchQuery({ agency: '충청남도 예산군', agencyCode: '4610000' })).toStrictEqual(
      expected({ agency: '충청남도 예산군', agencyCode: '4610000' }),
    )
  })

  it.each([[''], ['  ']])('[BUG-1395] agencyCode %j는 없음이다', (input) => {
    expect(parseSearchQuery({ agencyCode: input })).not.toHaveProperty('agencyCode')
  })

  it('[BUG-1395] 주소 쿼리에서 agencyCode는 agency 바로 뒤에 온다', () => {
    const condition = { page: 1, sort: 'latest', negotiation: false, includeClosed: true }
    const query = toSearchQuery({
      ...condition,
      minPrice: 1000,
      agencyCode: '4610000',
      agency: '충청남도 예산군',
      keyword: '청소',
    })

    expect(Object.keys(query)).toStrictEqual([
      'keyword',
      'agency',
      'agencyCode',
      'minPrice',
      'includeClosed',
    ])
    expect(query.agencyCode).toBe('4610000')
  })

  it('[BUG-1395] 요청 파라미터에서 agencyCode는 agency 바로 뒤에 온다', () => {
    const params = toSearchParams({
      minPrice: 1000,
      agencyCode: '4610000',
      agency: '충청남도 예산군',
      keyword: '청소',
    })

    expect(Object.keys(params)).toStrictEqual([
      'keyword',
      'agency',
      'agencyCode',
      'minPrice',
      'sort',
      'page',
    ])
    expect(params.agencyCode).toBe('4610000')
  })

  it('[BUG-1395] agencyCode 값이 없으면 주소 쿼리 · 요청 파라미터에 키가 없다', () => {
    const condition = { agency: '충청남도 예산군', agencyCode: '' }

    expect(toSearchQuery(condition)).not.toHaveProperty('agencyCode')
    expect(toSearchParams(condition)).not.toHaveProperty('agencyCode')
  })
})
