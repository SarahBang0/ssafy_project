import { describe, expect, it } from 'vitest'

import {
  CHECKLIST_PICK_MAX,
  PICK_LIMIT_MESSAGE,
  pickResultLines,
  toChecklistTitle,
} from '@/utils/checklistPick'

// FR-PLAN-06.4 담기 글자 (PLAN.md FR-PLAN-06 정한 것 7 · 9번, 지시 6 추가 ①)
describe('toChecklistTitle', () => {
  it('앞뒤 공백을 지운다', () => {
    expect(toChecklistTitle('  사업자등록증 사본 \n')).toBe('사업자등록증 사본')
  })

  it('100자까지는 그대로, 101자부터 99자 + 「…」(코드포인트로 센다)', () => {
    const hundred = '가'.repeat(100)
    expect(toChecklistTitle(hundred)).toBe(hundred)
    const long = '나'.repeat(101)
    expect(toChecklistTitle(long)).toBe(`${'나'.repeat(99)}…`)
    expect(Array.from(toChecklistTitle(long))).toHaveLength(100)
    const emoji = '😀'.repeat(101)
    expect(Array.from(toChecklistTitle(emoji))).toHaveLength(100)
  })

  // FR-BID-03.25 3번: 서버 String.strip()(Java Character.isWhitespace)과 같게 지운다
  it('앞뒤 공백은 서버와 같게: 전각 공백 · 제어 구분자는 지우고 줄 바꿈 없는 공백 · BOM은 남긴다', () => {
    expect(toChecklistTitle('　서류 확인 ')).toBe('서류 확인')
    expect(toChecklistTitle('\u001f서류 확인 ')).toBe('서류 확인')
    expect(toChecklistTitle(' 서류 확인 ')).toBe(' 서류 확인 ')
    expect(toChecklistTitle('﻿서류 확인')).toBe('﻿서류 확인')
  })

  it('앞뒤 공백을 지운 뒤 길이를 센다', () => {
    expect(toChecklistTitle(` ${'다'.repeat(100)} `)).toBe('다'.repeat(100))
  })
})

describe('pickResultLines', () => {
  it('모두 새로 담으면 「n개를 담았습니다」', () => {
    expect(pickResultLines({ added: 3, skipped: 0 })).toEqual(['3개를 담았습니다'])
  })
  it('이미 있던 것이 있으면 「m개는 이미 있습니다」도', () => {
    expect(pickResultLines({ added: 2, skipped: 1 })).toEqual([
      '2개를 담았습니다',
      '1개는 이미 있습니다',
    ])
  })
  it('모두 이미 있으면 「이미 모두 담겨 있습니다」', () => {
    expect(pickResultLines({ added: 0, skipped: 4 })).toEqual(['이미 모두 담겨 있습니다'])
  })
})

it('최대 개수는 20이고 안내는 하십시오체다', () => {
  expect(CHECKLIST_PICK_MAX).toBe(20)
  expect(PICK_LIMIT_MESSAGE).toBe('한 번에 20개까지 담을 수 있습니다')
})
