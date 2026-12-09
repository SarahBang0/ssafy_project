// FR-BOARD-02.7 (디자인 시안 v2): 커뮤니티 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { describe, expect, it } from 'vitest'

import {
  CATEGORY_MESSAGE,
  CONTENT_EMPTY_MESSAGE,
  CONTENT_TOO_LONG_MESSAGE,
  TITLE_LENGTH_MESSAGE,
  TITLE_ONE_LINE_MESSAGE,
  countChars,
  fieldErrorFromServer,
  firstInvalidField,
  validatePost,
} from '../postForm'

// FR-BOARD-01.9 글쓰기 입력 검사 (순수 함수). 서버(BOARD-01.2)와 같은 순서·세기·문구.
const ok = { category: 'FREE', title: '제목', content: '내용' }
const check = (overrides) => validatePost({ ...ok, ...overrides })

describe('FR-BOARD-01.9 postForm', () => {
  it('글자 수는 코드포인트다: 이모지 1자, \\r\\n 2자', () => {
    expect(countChars('가a😀')).toBe(3)
    expect(countChars('a\r\nb')).toBe(4)
    expect(countChars('')).toBe(0)
  })

  it('분류는 네 값(QUESTION·INFO·BID_REVIEW·FREE)만 통과하고 옛 값 BID_TALK은 틀리며, 여러 칸이 틀리면 칸별 오류를 모두 주되 첫 틀린 칸은 분류 → 제목 → 본문 순서다', () => {
    for (const category of ['QUESTION', 'INFO', 'BID_REVIEW', 'FREE']) {
      expect(check({ category })).toEqual({})
    }
    for (const category of [null, '', 'free', '자유', 'FREE ', 'BID_TALK']) {
      expect(check({ category }).category).toBe(CATEGORY_MESSAGE)
    }

    const all = validatePost({ category: null, title: ' ', content: '' })
    expect(all).toEqual({
      category: CATEGORY_MESSAGE,
      title: TITLE_LENGTH_MESSAGE,
      content: CONTENT_EMPTY_MESSAGE,
    })
    expect(firstInvalidField(all)).toBe('category')
    expect(firstInvalidField({ content: 'x', title: 'y' })).toBe('title')
    expect(firstInvalidField({})).toBeNull()
  })

  it('제목: 앞뒤 공백(전각 포함)을 뺀 1~100자(이모지 1자), 뺀 제목 가운데 줄바꿈은 한 줄 문구', () => {
    const ideo = '　 '
    const cases = [
      ['가'.repeat(100), undefined],
      ['😀'.repeat(100), undefined],
      [`${ideo}${'가'.repeat(100)}${ideo}`, undefined], // 뺀 뒤 100자
      ['가'.repeat(101), TITLE_LENGTH_MESSAGE],
      ['😀'.repeat(101), TITLE_LENGTH_MESSAGE],
      [`${ideo}\t`, TITLE_LENGTH_MESSAGE], // 공백뿐
      ['', TITLE_LENGTH_MESSAGE],
      ['\n제목\n', undefined], // 앞뒤 줄바꿈은 서버 strip이 빼므로 한 줄이다
      ['앞\n뒤', TITLE_ONE_LINE_MESSAGE],
      ['앞\r뒤', TITLE_ONE_LINE_MESSAGE],
      [' 제목', undefined], // NBSP는 서버 strip이 빼지 않으므로 글자로 센다
    ]
    expect(cases.map(([title]) => check({ title }).title)).toEqual(
      cases.map(([, expected]) => expected),
    )
  })

  it('본문: 공백·줄바꿈뿐이면 내용 문구, 2,000자·이모지 2,000개는 통과, 2,001자는 초과 문구(\\r\\n은 2자)', () => {
    const cases = [
      ['', CONTENT_EMPTY_MESSAGE],
      [' \n\t\r\n　', CONTENT_EMPTY_MESSAGE],
      ['가'.repeat(2000), undefined],
      ['😀'.repeat(2000), undefined],
      ['가'.repeat(2001), CONTENT_TOO_LONG_MESSAGE],
      ['😀'.repeat(2001), CONTENT_TOO_LONG_MESSAGE],
      [`${'가'.repeat(1999)}\r\n`, CONTENT_TOO_LONG_MESSAGE],
      [`  ${'가'.repeat(1998)}`, undefined], // 앞 공백도 센다 (1,998 + 2 = 2,000)
    ]
    expect(cases.map(([content]) => check({ content }).content)).toEqual(
      cases.map(([, expected]) => expected),
    )
  })

  it('서버 400 문구를 칸에 매칭한다: 「카테고리」는 화면 문구 「분류」로, 맞는 칸이 없거나 400이 아니면 null', () => {
    const bad = (message, extra = {}) => ({
      status: 400,
      code: 'INVALID_INPUT',
      message,
      ...extra,
    })
    // 서버(PostInputValidator) 400 원문 그대로 보낸다. 화면 문구는 하십시오체라 서로 달라도 매칭돼야 한다 (FR-BOARD-02.7 리뷰)
    expect(fieldErrorFromServer(bad('카테고리를 골라 주세요'))).toEqual({
      field: 'category',
      text: CATEGORY_MESSAGE,
    })
    expect(fieldErrorFromServer(bad('제목은 1~100자로 입력해 주세요')).field).toBe('title')
    expect(fieldErrorFromServer(bad('제목은 한 줄로 입력해 주세요')).field).toBe('title')
    expect(fieldErrorFromServer(bad('내용을 입력해 주세요')).field).toBe('content')
    expect(fieldErrorFromServer(bad('내용은 2,000자까지 쓸 수 있어요')).field).toBe('content')
    expect(fieldErrorFromServer(bad('모르는 문구'))).toBeNull()
    expect(fieldErrorFromServer(bad('제목은 1~100자로 입력해 주세요', { status: 500 }))).toBeNull()
    expect(fieldErrorFromServer(null)).toBeNull()
  })
})
