import process from 'node:process'
import { afterAll, beforeAll, describe, expect, it } from 'vitest'
import { formatAmount, formatPrice, formatWon } from '../moneyText.js'

// FR-BID-01.7 금액 글자 (docs/tdd/FR-BID-01/FR-BID-01.7.md 케이스 1~7)
describe('formatPrice (고르기 + 이름)', () => {
  it.each([
    [120_000_000, null, '추정가격 1억 2,000만원'],
    [null, 50_000_000, '배정예산 5,000만원'],
  ])('[1] 추정가격 %s, 배정예산 %s이면 「%s」이다', (estimatedPrice, budgetAmount, expected) => {
    expect(formatPrice(estimatedPrice, budgetAmount)).toBe(expected)
  })

  it('[2] 추정가격이 1원이면 없는 것으로 보고 「배정예산 3,000만원」이다', () => {
    expect(formatPrice(1, 30_000_000)).toBe('배정예산 3,000만원')
  })

  it.each([
    [0, 1],
    [null, null],
  ])('[3] 추정가격 %s, 배정예산 %s이면 「금액 미공개」이다', (estimatedPrice, budgetAmount) => {
    expect(formatPrice(estimatedPrice, budgetAmount)).toBe('금액 미공개')
  })
})

describe('formatWon (모양)', () => {
  it.each([
    [123_456_789, '1억 2,345만원'],
    [99_999_999, '9,999만원'],
  ])('[4] %s는 「%s」이다', (amount, expected) => {
    expect(formatWon(amount)).toBe(expected)
  })

  it('[5] 100,009,999는 「1억원」이다 (「1억 0만원」이 아님)', () => {
    expect(formatWon(100_009_999)).toBe('1억원')
  })

  it.each([
    [10_000, '1만원'],
    [9_999, '9,999원'],
  ])('[6] %s는 「%s」이다', (amount, expected) => {
    expect(formatWon(amount)).toBe(expected)
  })

  it('[7] 1,200,000,000,000은 「12,000억원」이다 (억 위 단위 없음)', () => {
    expect(formatWon(1_200_000_000_000)).toBe('12,000억원')
  })
})

// FR-BID-03.6 상세 금액 칸 (docs/tdd/FR-BID-03/FR-BID-03.6.md 케이스 6~8). 실행 환경 시간대와 무관해야 한다.
describe.each(['UTC', 'Asia/Seoul'])('실행 환경 시간대 %s', (tz) => {
  const originalTz = process.env.TZ

  beforeAll(() => {
    process.env.TZ = tz
  })

  afterAll(() => {
    if (originalTz === undefined) {
      delete process.env.TZ
    } else {
      process.env.TZ = originalTz
    }
  })

  describe('formatAmount', () => {
    it.each([
      [120_000_000, '1억 2,000만원'],
      [1_401_818_182, '14억 181만원'],
      [1_553_562_760, '15억 5,356만원'],
    ])('[6] %s은 「%s」이다', (amount, expected) => {
      expect(formatAmount(amount)).toBe(expected)
    })

    it('[7] 2는 「2원」이다', () => {
      expect(formatAmount(2)).toBe('2원')
    })

    it.each([[null], [0], [1]])('[7] %s는 「미공개」이다', (amount) => {
      expect(formatAmount(amount)).toBe('미공개')
    })

    it.each([
      ['문자열 숫자', '120000000'],
      ['NaN', Number.NaN],
      ['음수', -5],
    ])('[8] %s는 「미공개」이다', (_label, amount) => {
      expect(formatAmount(amount)).toBe('미공개')
    })
  })
})
