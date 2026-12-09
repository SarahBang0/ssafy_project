// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-USER-03.15(12/08): 회사 프로필 · 맞춤 조건 입력 화면 문구를 하십시오체로 바꿔(「~어요」→「~습니다」) 기대 글자만 고쳤다.
import { describe, expect, it } from 'vitest'

import {
  budgetHint,
  hasLeftover,
  judgeKeyword,
  normalizeKeyword,
  readBudget,
} from '../conditionForm.js'

// FR-USER-04.7 키워드·예산 검사 (docs/tdd/FR-USER-04/FR-USER-04.7.md 케이스 1~10)
// 보이지 않는 글자는 이스케이프로 쓴다: U+3000 전각 공백, 탭(\t), U+00A0 NBSP

const MSG = {
  includeLong: '관심 키워드는 한 개에 50자까지 넣을 수 있습니다',
  excludeLong: '제외 키워드는 한 개에 50자까지 넣을 수 있습니다',
  duplicate: '이미 넣은 키워드입니다',
  overlap: '같은 키워드를 관심과 제외에 둘 다 넣을 수 없습니다',
  includeFull: '관심 키워드는 20개까지 넣을 수 있습니다',
  excludeFull: '제외 키워드는 20개까지 넣을 수 있습니다',
  digitsOnly: '숫자만 입력해 주십시오',
  range: '최소 금액이 최대 금액보다 큽니다',
}

const chips = (count) => Array.from({ length: count }, (_, i) => `키워드${i + 1}`)

describe('normalizeKeyword (FR-USER-04.7)', () => {
  it.each([
    ['앞 U+3000과 뒤 탭은 지워져 「클라우드」', '\u3000클라우드\t', '클라우드'],
    ['안쪽 U+3000 두 개는 일반 공백 한 칸이 되어 「AI 보안」', 'AI\u3000\u3000보안', 'AI 보안'],
    ['안쪽 NBSP(U+00A0)는 글자라 그대로', 'AI\u00A0보안', 'AI\u00A0보안'],
    ['안쪽 탭 하나도 일반 공백 한 칸이 되어 「AI 보안」', 'AI\t보안', 'AI 보안'],
  ])('[1] 정리: %s', (_label, input, expected) => {
    expect(normalizeKeyword(input)).toBe(expected)
  })

  it.each([
    ['\u000B', 'U+000B'],
    ['\u001C', 'U+001C'],
    ['\u001F', 'U+001F'],
    [' ', 'U+0020'],
    ['\u2028', 'U+2028'],
    ['\u3000', 'U+3000'],
  ])('[2] 앞뒤의 %j(%s)는 서버 공백이라 지워져 「AI」가 된다', (c) => {
    expect(normalizeKeyword(c + 'AI' + c)).toBe('AI')
  })

  it.each([
    ['\u0085', 'U+0085'],
    ['\u00A0', 'U+00A0 NBSP'],
    ['\u2007', 'U+2007'],
    ['\u202F', 'U+202F'],
    ['\uFEFF', 'U+FEFF'],
  ])('[2] 앞뒤의 %j(%s)는 글자라 지워지지 않고 입력 그대로다', (c) => {
    expect(normalizeKeyword(c + 'AI' + c)).toBe(c + 'AI' + c)
  })
})

describe('judgeKeyword (FR-USER-04.7)', () => {
  it.each([
    [
      '앞뒤 공백이 있는 「 클라우드 」는 정리해 더하기',
      ' 클라우드 ',
      { action: 'add', value: '클라우드' },
    ],
    ['빈 글자는 무시', '', { action: 'ignore' }],
    ['공백뿐인 글자(U+3000·스페이스·탭)는 무시', '\u3000 \t', { action: 'ignore' }],
  ])('[3] 관심에 넣기: %s', (_label, text, expected) => {
    expect(judgeKeyword(text, ['AI'], ['보안'], 'include')).toStrictEqual(expected)
  })

  it.each([
    [
      '51자(관심)는 관심 50자 문구로 거절',
      '가'.repeat(51),
      'include',
      { action: 'reject', message: MSG.includeLong },
    ],
    [
      '51자(제외)는 제외 50자 문구로 거절',
      '가'.repeat(51),
      'exclude',
      { action: 'reject', message: MSG.excludeLong },
    ],
    ['50자(관심)는 더하기', '가'.repeat(50), 'include', { action: 'add', value: '가'.repeat(50) }],
    [
      '앞뒤 공백을 빼면 50자(관심)는 정리해 더하기',
      ' ' + '가'.repeat(50) + ' ',
      'include',
      { action: 'add', value: '가'.repeat(50) },
    ],
    [
      '이모지 50개(length 100, 관심)는 코드포인트 50자라 더하기',
      '\u{1F600}'.repeat(50),
      'include',
      { action: 'add', value: '\u{1F600}'.repeat(50) },
    ],
  ])('[4] 칩이 없을 때 %s', (_label, text, kind, expected) => {
    expect(judgeKeyword(text, [], [], kind)).toStrictEqual(expected)
  })

  it.each([
    ['대소문자만 다른 ai', 'ai', ['AI'], 'include'],
    ['대소문자만 다른 LEGACY(제외)', 'LEGACY', ['Legacy'], 'exclude'],
    [
      '공백 모양과 대소문자가 다른 「 ai\u3000\u3000보안」',
      ' ai\u3000\u3000보안',
      ['AI 보안'],
      'include',
    ],
  ])(
    '[5] 같은 칸에 있는 값과 %s이면 「이미 넣은 키워드입니다」로 거절한다',
    (_label, text, same, kind) => {
      expect(judgeKeyword(text, same, [], kind)).toStrictEqual({
        action: 'reject',
        message: MSG.duplicate,
      })
    },
  )

  it.each([
    ['제외에 「보안 」을 넣는데 관심에 「보안」이 있다', '보안 ', [], ['보안'], 'exclude'],
    ['관심에 「legacy」를 넣는데 제외에 「Legacy」가 있다', 'legacy', [], ['Legacy'], 'include'],
  ])(
    '[6] %s: 「같은 키워드를 관심과 제외에 둘 다 넣을 수 없습니다」로 거절한다',
    (_label, text, same, other, kind) => {
      expect(judgeKeyword(text, same, other, kind)).toStrictEqual({
        action: 'reject',
        message: MSG.overlap,
      })
    },
  )

  it.each([
    [
      '관심 20개에 새 키워드는 관심 20개 문구로 거절',
      chips(20),
      [],
      'include',
      '새키워드',
      { action: 'reject', message: MSG.includeFull },
    ],
    [
      '제외 20개에 새 키워드는 제외 20개 문구로 거절',
      chips(20),
      [],
      'exclude',
      '새키워드',
      { action: 'reject', message: MSG.excludeFull },
    ],
    [
      '관심 19개에 새 키워드는 더하기',
      chips(19),
      [],
      'include',
      '새키워드',
      { action: 'add', value: '새키워드' },
    ],
    [
      '관심 20개(「AI」 포함)에 「ai」는 중복 문구가 먼저',
      [...chips(19), 'AI'],
      [],
      'include',
      'ai',
      { action: 'reject', message: MSG.duplicate },
    ],
    [
      '관심 20개에 다른 칸에 있는 「보안」은 겹침 문구가 먼저',
      chips(20),
      ['보안'],
      'include',
      '보안',
      { action: 'reject', message: MSG.overlap },
    ],
    ['관심 20개에 공백뿐인 글자는 무시', chips(20), [], 'include', '\u3000 ', { action: 'ignore' }],
  ])('[7] %s', (_label, same, other, kind, text, expected) => {
    expect(judgeKeyword(text, same, other, kind)).toStrictEqual(expected)
  })
})

describe('hasLeftover (FR-USER-04.7)', () => {
  it.each([
    ['빈 글자는 남은 글자 없음', '', false],
    ['공백뿐인 글자(U+3000·스페이스·탭)는 남은 글자 없음', '\u3000 \t', false],
    ['앞뒤 공백이 있는 「 AI 」는 남은 글자 있음', ' AI ', true],
    ['NBSP(U+00A0) 한 글자는 글자라 남은 글자 있음', '\u00A0', true],
  ])('[8] %s', (_label, text, expected) => {
    expect(hasLeftover(text)).toBe(expected)
  })
})

describe('readBudget (FR-USER-04.7)', () => {
  it.each([
    ['둘 다 빈 글자', '', ''],
    ['둘 다 공백뿐인 글자', '  ', '\u3000'],
  ])('[9] 최소/최대가 %s이면 값 없음·오류 없음이다', (_label, min, max) => {
    expect(readBudget(min, max)).toStrictEqual({ budgetMin: null, budgetMax: null, errors: {} })
  })

  it.each([
    ['쉼표가 있는 「1,000,000」', '1,000,000', '', 1000000, null],
    ['앞에 0이 붙은 「007」', '007', '', 7, null],
    ['둘 다 「0」', '0', '0', 0, 0],
    ['안전한 최대 정수 9007199254740991', '9007199254740991', '', 9007199254740991, null],
    ['최소만 있고 최대 빈 글자', '1000', '', 1000, null],
    ['최소 빈 글자, 최대 999', '', '999', null, 999],
    ['최소와 최대가 같은 1000', '1000', '1000', 1000, 1000],
  ])('[9] 최소/최대가 %s이면 숫자로 읽고 오류가 없다', (_label, min, max, budgetMin, budgetMax) => {
    expect(readBudget(min, max)).toStrictEqual({ budgetMin, budgetMax, errors: {} })
  })

  it.each([['-1'], ['1.5'], ['abc'], ['9007199254740992']])(
    '[9] 최소 %j는 최소 칸 오류 「숫자만 입력해 주십시오」이고 값은 null이다',
    (min) => {
      expect(readBudget(min, '')).toStrictEqual({
        budgetMin: null,
        budgetMax: null,
        errors: { budgetMin: MSG.digitsOnly },
      })
    },
  )

  it('[9] 최대 「abc」는 최대 칸 오류 「숫자만 입력해 주십시오」다', () => {
    expect(readBudget('', 'abc')).toStrictEqual({
      budgetMin: null,
      budgetMax: null,
      errors: { budgetMax: MSG.digitsOnly },
    })
  })

  it('[9] 최소 1000 > 최대 999이면 범위 오류 「최소 금액이 최대 금액보다 큽니다」다', () => {
    expect(readBudget('1000', '999')).toStrictEqual({
      budgetMin: 1000,
      budgetMax: 999,
      errors: { range: MSG.range },
    })
  })

  it('[9] 최소 1000, 최대 「1.5」이면 최대 칸 오류만 있고 범위 오류는 없다', () => {
    expect(readBudget('1000', '1.5')).toStrictEqual({
      budgetMin: 1000,
      budgetMax: null,
      errors: { budgetMax: MSG.digitsOnly },
    })
  })
})

describe('budgetHint (FR-USER-04.7)', () => {
  it.each([
    ['50000000', '5,000만원'],
    ['500000000', '5억원'],
    ['1234567890', '12억 3,456만원'],
    ['12345678', '1,234만원'],
    ['9999', '9,999원'],
    ['1,000,000', '100만원'],
    ['0', '0원'],
  ])('[10] %j는 읽기 도움 「%s」이다', (text, expected) => {
    expect(budgetHint(text)).toBe(expected)
  })

  it.each([[''], ['abc'], ['-1']])('[10] %j는 읽을 수 없어 빈 글자다', (text) => {
    expect(budgetHint(text)).toBe('')
  })
})
