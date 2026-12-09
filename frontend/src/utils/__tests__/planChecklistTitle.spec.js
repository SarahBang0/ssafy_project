// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { describe, expect, it } from 'vitest'

import { countTrimmed, isServerWhitespace } from '@/utils/planChecklistTitle'
import {
  addFailureMessage,
  deleteFailureMessage,
  ITEM_ADD_FAILED,
  ITEM_DELETE_FAILED,
  ITEM_NOT_FOUND,
  CHECKLIST_CARD_NOT_FOUND,
} from '@/utils/planMessage'

// FR-PLAN-02.9 항목 이름 검사 (체크리스트 5번)와 실패 문구 (6·8번).
describe('countTrimmed', () => {
  it.each([
    ['빈 글', '', 0],
    ['보통 공백만', '   ', 0],
    ['전각 공백만', '　　', 0],
    ['앞뒤 공백을 뺀다', '  서류 확인  ', 5],
    ['앞뒤 전각 공백을 뺀다', '　서류　', 2],
    ['안쪽 공백은 센다', 'a b', 3],
    ['이모지는 코드포인트 하나', '😀😀😀', 3],
    ['NBSP는 공백이 아니라 센다', ' a ', 3],
    ['0x2007·0x202F·0xFEFF는 공백이 아니라 센다', '  ﻿a', 4],
    ['0x1C~0x1F는 공백이라 뺀다', '\u001c\u001fa\u001d', 1],
    ['탭·줄바꿈을 뺀다', '\t\na\r\n', 1],
  ])('%s', (_name, text, expected) => {
    expect(countTrimmed(text)).toBe(expected)
  })

  it('이모지 섞인 100 코드포인트는 100이고, 앞뒤 공백 포함 102자여도 뺀 뒤 100이다', () => {
    const body = '가'.repeat(98) + '😀😀'
    expect(countTrimmed(body)).toBe(100)
    expect(countTrimmed(` ${body}　`)).toBe(100)
    expect(countTrimmed(`${body}x`)).toBe(101)
  })
})

describe('isServerWhitespace', () => {
  it.each([
    [0x09, true],
    [0x0d, true],
    [0x1c, true],
    [0x20, true],
    [0x3000, true],
    [0xa0, false],
    [0x2007, false],
    [0x202f, false],
    [0xfeff, false],
    [0x41, false],
  ])('0x%s → %s', (code, expected) => {
    expect(isServerWhitespace(code)).toBe(expected)
  })
})

describe('추가·삭제 실패 문구', () => {
  it.each([
    [404, CHECKLIST_CARD_NOT_FOUND],
    [500, ITEM_ADD_FAILED],
    [400, ITEM_ADD_FAILED],
    [undefined, ITEM_ADD_FAILED],
  ])('추가 실패 status %s', (status, expected) => {
    expect(addFailureMessage({ status })).toBe(expected)
  })

  it('추가 실패가 오류 객체가 아니어도 일반 문구다', () => {
    expect(addFailureMessage(null)).toBe('항목을 추가하지 못했습니다')
  })

  it.each([
    [404, ITEM_NOT_FOUND],
    [500, ITEM_DELETE_FAILED],
    [undefined, ITEM_DELETE_FAILED],
  ])('삭제 실패 status %s', (status, expected) => {
    expect(deleteFailureMessage({ status })).toBe(expected)
  })
})
