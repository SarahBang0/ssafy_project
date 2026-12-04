import { describe, expect, it } from 'vitest'

import { splitContentLinks } from '@/utils/postContent'

// FR-BOARD-01.8 본문 조각 나누기 (체크리스트 3~7)
const text = (value) => ({ type: 'text', value })
const link = (value) => ({ type: 'link', value })

describe('FR-BOARD-01.8 splitContentLinks', () => {
  it('[3] http://·https://는 대소문자를 가리지 않고 링크이며 글자·쿼리·해시는 원문 그대로다', () => {
    expect(splitContentLinks('HTTPS://A.com/x?q=1#h')).toEqual([link('HTTPS://A.com/x?q=1#h')])
    expect(splitContentLinks('보기: http://a.com')).toEqual([text('보기: '), link('http://a.com')])
  })

  it('[4] javascript:·ftp:·www.·httpx://는 링크가 아니라 글자 하나다', () => {
    const content = 'javascript:alert(1) ftp://a.com www.a.com httpx://a.com'
    expect(splitContentLinks(content)).toEqual([text(content)])
  })

  it('[5] 끝의 . , ; : ! ?와 짝 없는 )는 반복해서 링크 밖으로 뺀다 (「(주소)」「주소).」)', () => {
    expect(splitContentLinks('(https://a.com)')).toEqual([
      text('('),
      link('https://a.com'),
      text(')'),
    ])
    expect(splitContentLinks('https://a.com).')).toEqual([link('https://a.com'), text(').')])
    expect(splitContentLinks('https://a.com?!;:,')).toEqual([link('https://a.com'), text('?!;:,')])
  })

  it('[5] 따옴표·꺾쇠·대괄호로 감싼 주소는 닫는 글자가 링크 밖이다', () => {
    for (const [open, close] of [
      ['"', '"'],
      ["'", "'"],
      ['<', '>'],
      ['[', ']'],
    ]) {
      expect(splitContentLinks(`${open}https://a.com${close}.`)).toEqual([
        text(open),
        link('https://a.com'),
        text(`${close}.`),
      ])
    }
  })

  it('[5] 주소 안에 짝 (가 있는 )는 링크 안에 남는다', () => {
    const wiki = 'https://en.wikipedia.org/wiki/Foo_(bar)'
    expect(splitContentLinks(wiki)).toEqual([link(wiki)])
    expect(splitContentLinks(`${wiki}.`)).toEqual([link(wiki), text('.')])
  })

  it('[6] 한 줄에 주소가 둘이면 링크 둘이고 앞뒤 글자는 그냥 글자다', () => {
    expect(splitContentLinks('가 http://a.com 와 https://b.com/x 나\r\n끝')).toEqual([
      text('가 '),
      link('http://a.com'),
      text(' 와 '),
      link('https://b.com/x'),
      text(' 나\r\n끝'),
    ])
  })

  it('[3][5] 주소는 한글 앞에서 끝나고, 영문·숫자가 바로 앞에 붙었거나 ://만 있으면 링크가 아니다', () => {
    expect(splitContentLinks('https://g2b.go.kr에서 보세요')).toEqual([
      link('https://g2b.go.kr'),
      text('에서 보세요'),
    ])
    expect(splitContentLinks('한글https://a.com')).toEqual([text('한글'), link('https://a.com')])
    for (const content of [
      'abchttps://a.com',
      '9http://a.com',
      'https://',
      'https://.',
      'http://)',
    ]) {
      expect(splitContentLinks(content)).toEqual([text(content)])
    }
  })

  it('[7] null·undefined·빈 문자열이면 오류 없이 빈 배열이고, 조각을 이으면 원문과 같다', () => {
    expect(splitContentLinks(null)).toEqual([])
    expect(splitContentLinks(undefined)).toEqual([])
    expect(splitContentLinks('')).toEqual([])
    const content = '  앞 https://a.com).\r\n\n둘째   https://b.com/가 끝 http://  '
    expect(
      splitContentLinks(content)
        .map((part) => part.value)
        .join(''),
    ).toBe(content)
  })
})
