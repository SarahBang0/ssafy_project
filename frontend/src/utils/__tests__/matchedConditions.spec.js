import { describe, expect, it } from 'vitest'

import { toMatchedConditions } from '@/utils/matchedConditions'

// FR-MATCH-02.5 수용 기준 1번 표
const kw = (text) => ({ text, kind: 'keyword' })
const cat = (text) => ({ text, kind: 'category' })

describe('toMatchedConditions (FR-MATCH-02.5)', () => {
  it.each([
    ['둘 다 없음', undefined, undefined, []],
    ['키워드가 배열이 아님', 'AI', null, []],
    ['글자 아님·공백뿐 항목과 공백뿐 분류는 뺀다', ['AI', 3, null, '  '], ' ', [kw('AI')]],
    ['키워드 다음 분류가 맨 뒤', ['AI'], '소프트웨어개발', [kw('AI'), cat('소프트웨어개발')]],
    ['분류만', [], '소프트웨어개발', [cat('소프트웨어개발')]],
    [
      '같은 글자도 합치지 않는다',
      ['소프트웨어개발'],
      '소프트웨어개발',
      [kw('소프트웨어개발'), cat('소프트웨어개발')],
    ],
  ])('%s', (_name, keywords, category, expected) => {
    expect(toMatchedConditions(keywords, category)).toEqual(expected)
  })
})
