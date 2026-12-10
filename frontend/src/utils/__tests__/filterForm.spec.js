import { describe, expect, it } from 'vitest'

import { readFilterForm } from '../filterForm.js'

// FR-BID-02.12 필터 패널 칸 검증 (체크리스트 5~9)
// FR-BID-02.22(12/08): 고친 화면의 문구를 하십시오체로 바꿔 [7]·[8] 기대 문구만 고쳤다 (「커요」→「큽니다」, 「늦어요」→「늦습니다」)
const EMPTY = { agency: '', minPrice: '', maxPrice: '', closeFrom: '', closeTo: '', category: '' }
const read = (fields = {}) => readFilterForm({ ...EMPTY, ...fields })

// FR-BID-02.24: 예산 형식 오류 문구가 하십시오체 「숫자만 입력하십시오」로 바뀌어 기대 글자만 고침 (검증 동작은 그대로).
describe('readFilterForm (FR-BID-02.12)', () => {
  it('[1] 모든 칸이 비면 값 없음·오류 없음·적용 가능이다 (키 자체가 없다)', () => {
    expect(read()).toStrictEqual({ values: {}, errors: {}, canApply: true })
  })

  it('[1] 값이 있는 칸만 읽는다: 수요기관은 앞뒤 공백을 지우고, 마감일·분류는 그대로다', () => {
    const result = read({
      agency: '  조달청 ',
      minPrice: '1000',
      maxPrice: '5000',
      closeFrom: '2026-12-03',
      closeTo: '2026-12-10',
      category: '정보통신',
    })

    expect(result.values).toStrictEqual({
      agency: '조달청',
      minPrice: 1000,
      maxPrice: 5000,
      closeFrom: '2026-12-03',
      closeTo: '2026-12-10',
      category: '정보통신',
    })
    expect(result.canApply).toBe(true)
  })

  it('[1] 수요기관이 공백뿐이면 없음이다. 분류가 null이어도 없음이다', () => {
    const result = readFilterForm({ ...EMPTY, agency: '   ', category: null })

    expect(result.values).toStrictEqual({})
  })

  it.each([
    ['1,000', 1000],
    [' 5 000 ', 5000],
    ['0', 0],
  ])('[5] 예산 %j는 %j로 읽는다', (input, price) => {
    const result = read({ minPrice: input })

    expect(result.values).toStrictEqual({ minPrice: price })
    expect(result.errors).toStrictEqual({})
  })

  it.each([[''], ['   '], ['\t']])('[5] 예산 %j를 비우면 값 없음이고 오류도 없다', (input) => {
    const result = read({ minPrice: input, maxPrice: input })

    expect(result.values).toStrictEqual({})
    expect(result.errors).toStrictEqual({})
    expect(result.canApply).toBe(true)
  })

  it.each([['abc'], ['-1'], ['1.5'], ['1원']])(
    '[6] 최소 예산 %j는 최소 칸 오류 「숫자만 입력하십시오」다 (최대 칸은 오류 없음)',
    (input) => {
      const result = read({ minPrice: input })

      expect(result.errors).toStrictEqual({ minPrice: '숫자만 입력하십시오' })
      expect(result.values).toStrictEqual({})
      expect(result.canApply).toBe(false)
    },
  )

  it.each([['abc'], ['-1'], ['1.5']])(
    '[6] 최대 예산 %j는 최대 칸 오류 「숫자만 입력하십시오」다 (최소 칸은 오류 없음)',
    (input) => {
      const result = read({ maxPrice: input })

      expect(result.errors).toStrictEqual({ maxPrice: '숫자만 입력하십시오' })
      expect(result.canApply).toBe(false)
    },
  )

  it('[6] 안전한 정수를 넘는 예산은 읽지 못해 형식 오류다', () => {
    expect(read({ maxPrice: '9007199254740993' }).errors).toStrictEqual({
      maxPrice: '숫자만 입력하십시오',
    })
  })

  it('[7] 최소 5000 > 최대 1000이면 예산 쌍 오류 「최소 금액이 최대 금액보다 큽니다」다', () => {
    const result = read({ minPrice: '5000', maxPrice: '1000' })

    expect(result.errors).toStrictEqual({ price: '최소 금액이 최대 금액보다 큽니다' })
    expect(result.canApply).toBe(false)
  })

  it.each([
    ['같은 값', '1000', '1000'],
    ['최소만', '1000', ''],
    ['최대만', '', '1000'],
    ['쉼표가 달라도 같은 값', '1,000', '1000'],
  ])('[7] 예산 %s이면 쌍 오류가 없다', (_label, min, max) => {
    expect(read({ minPrice: min, maxPrice: max }).errors).toStrictEqual({})
  })

  it('[7] 한쪽이 읽지 못하면 쌍 오류 없이 그 칸 오류만 있다', () => {
    expect(read({ minPrice: 'abc', maxPrice: '1000' }).errors).toStrictEqual({
      minPrice: '숫자만 입력하십시오',
    })
  })

  it('[8] 시작 2026-12-10 > 끝 2026-12-03이면 마감일 쌍 오류 「시작일이 종료일보다 늦습니다」다', () => {
    const result = read({ closeFrom: '2026-12-10', closeTo: '2026-12-03' })

    expect(result.errors).toStrictEqual({ closeDate: '시작일이 종료일보다 늦습니다' })
    expect(result.canApply).toBe(false)
  })

  it.each([
    ['같은 날', '2026-12-03', '2026-12-03'],
    ['시작이 빠름', '2026-12-03', '2026-12-10'],
    ['시작만', '2026-12-03', ''],
    ['끝만', '', '2026-12-03'],
  ])('[8] 마감일 %s이면 오류가 없다', (_label, from, to) => {
    expect(read({ closeFrom: from, closeTo: to }).errors).toStrictEqual({})
  })

  it('[9] 오류가 하나라도 있으면 canApply false, 모두 고치면 true다', () => {
    const wrong = {
      minPrice: 'abc',
      maxPrice: '1000',
      closeFrom: '2026-12-10',
      closeTo: '2026-12-03',
    }

    expect(read(wrong).canApply).toBe(false)
    expect(read({ ...wrong, minPrice: '500' }).canApply).toBe(false)
    expect(read({ ...wrong, minPrice: '500', closeFrom: '2026-12-01' }).canApply).toBe(true)
  })
})
