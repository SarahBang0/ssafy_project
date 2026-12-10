import { describe, expect, it } from 'vitest'

import { parseChatMarkdown, parseInline } from '@/utils/chatMarkdown'

// FR-AI-01.15 챗봇 답 마크다운 일부 읽기 (순수 함수)
const text = (t, bold = false) => ({ type: 'text', text: t, bold })
const cite = (n, bold = false) => ({ type: 'cite', n, bold })

describe('parseInline (FR-AI-01.15)', () => {
  it('[1] **굵게**는 bold 조각이다', () => {
    expect(parseInline('제출 서류는 **사업자등록증**입니다')).toStrictEqual([
      text('제출 서류는 '),
      text('사업자등록증', true),
      text('입니다'),
    ])
  })

  it('[1] 닫히지 않은 **는 글자 그대로다 (앞의 짝은 굵게)', () => {
    expect(parseInline('**가** 그리고 **나')).toStrictEqual([
      text('가', true),
      text(' 그리고 **나'),
    ])
    expect(parseInline('별 두 개 ** 하나')).toStrictEqual([text('별 두 개 ** 하나')])
  })

  it('[1] <script> 같은 태그는 글자 조각일 뿐이다', () => {
    expect(parseInline('<script>alert(1)</script>')).toStrictEqual([
      text('<script>alert(1)</script>'),
    ])
  })

  it('[3] [근거 n]은 앞 글자에 붙은 번호 조각, [근거 1, 3]은 둘로 나뉜다', () => {
    expect(parseInline('서류가 필요합니다 [근거 1][근거 2]')).toStrictEqual([
      text('서류가 필요합니다'),
      cite(1),
      cite(2),
    ])
    expect(parseInline('실적 [근거 1, 3] 필요')).toStrictEqual([
      text('실적'),
      cite(1),
      cite(3),
      text(' 필요'),
    ])
  })

  it('[3] 근거 목록에 없는 번호는 숨긴다', () => {
    expect(parseInline('서류 [근거 1] 인력 [근거 7]', new Set([1]))).toStrictEqual([
      text('서류'),
      cite(1),
      text(' 인력'),
    ])
  })

  it('[3] 굵게 안의 근거 번호도 읽는다', () => {
    expect(parseInline('**사업자등록증 [근거 1]**')).toStrictEqual([
      text('사업자등록증', true),
      cite(1, true),
    ])
  })
})

describe('parseChatMarkdown (FR-AI-01.15)', () => {
  it('[1] 빈 줄로 문단을 나누고, 한 문단 안 줄은 줄마다 둔다', () => {
    expect(parseChatMarkdown('첫 줄\n둘째 줄\n\n새 문단')).toStrictEqual([
      { type: 'paragraph', lines: [[text('첫 줄')], [text('둘째 줄')]] },
      { type: 'paragraph', lines: [[text('새 문단')]] },
    ])
  })

  it('[1] # 제목은 단계와 함께 읽는다', () => {
    expect(parseChatMarkdown('## 제출 서류\n본문')).toStrictEqual([
      { type: 'heading', level: 2, pieces: [text('제출 서류')] },
      { type: 'paragraph', lines: [[text('본문')]] },
    ])
  })

  it('[1] - · * · • 목록과 1. · 1) 번호 목록을 읽는다', () => {
    expect(parseChatMarkdown('- 가\n* 나\n• 다\n\n1. 하나\n2) 둘')).toStrictEqual([
      { type: 'list', ordered: false, items: [[text('가')], [text('나')], [text('다')]] },
      { type: 'list', ordered: true, items: [[text('하나')], [text('둘')]] },
    ])
  })

  it('[1] 목록 바로 뒤 일반 줄은 새 문단이다', () => {
    expect(parseChatMarkdown('- 가\n설명')).toStrictEqual([
      { type: 'list', ordered: false, items: [[text('가')]] },
      { type: 'paragraph', lines: [[text('설명')]] },
    ])
  })

  it('[1] 표 · 링크 · 코드 · 인용은 글자 그대로 문단이다', () => {
    const blocks = parseChatMarkdown('| a | b |\n[링크](http://x)\n`code`\n> 인용')
    expect(blocks).toStrictEqual([
      {
        type: 'paragraph',
        lines: [
          [text('| a | b |')],
          [text('[링크](http://x)')],
          [text('`code`')],
          [text('> 인용')],
        ],
      },
    ])
  })

  it('[2] 목록의 모든 줄이 「이름: 값」이면 두 칸 묶음이고, 값이 40자를 넘으면 위아래로 둔다', () => {
    const long = '가'.repeat(41)
    expect(
      parseChatMarkdown(
        `- **제출 서류**: 사업자등록증 [근거 1]\n- 마감: 12월 9일\n- 비고: ${long}`,
        [1],
      ),
    ).toStrictEqual([
      {
        type: 'pairs',
        items: [
          { name: '제출 서류', value: [text('사업자등록증'), cite(1)], stacked: false },
          { name: '마감', value: [text('12월 9일')], stacked: false },
          { name: '비고', value: [text(long)], stacked: true },
        ],
      },
    ])
  })

  it('[2] 한 줄이라도 「이름: 값」이 아니면 보통 목록이다 (시각 10:00은 이름: 값이 아니다)', () => {
    const blocks = parseChatMarkdown('- 마감: 12월 9일\n- 10:00 개찰')
    expect(blocks[0].type).toBe('list')
    expect(blocks[0].items[1]).toStrictEqual([text('10:00 개찰')])
  })

  it('빈 답 · null은 블록이 없다', () => {
    expect(parseChatMarkdown('')).toStrictEqual([])
    expect(parseChatMarkdown(null)).toStrictEqual([])
  })
})
