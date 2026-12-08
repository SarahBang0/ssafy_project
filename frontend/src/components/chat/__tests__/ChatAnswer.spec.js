import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import ChatAnswer from '@/components/chat/ChatAnswer.vue'

// FR-AI-01.15 AI 답 그리기: 마크다운 일부 · 근거 번호 · 「이름: 값」 두 칸. v-html 없이 글자로만 넣는다.
const mountAnswer = (text, citations = []) => mount(ChatAnswer, { props: { text, citations } })

describe('ChatAnswer (FR-AI-01.15)', () => {
  it('[1] 굵게는 strong, 제목은 h3, 목록은 ul · ol li다', () => {
    const w = mountAnswer('## 요약\n**사업자등록증**이 필요합니다\n\n- 가\n- 나\n\n1. 하나\n2. 둘')

    expect(w.find('h3').text()).toBe('요약')
    expect(w.find('strong').text()).toBe('사업자등록증')
    expect(w.findAll('ul li').map((li) => li.text())).toStrictEqual(['가', '나'])
    expect(w.findAll('ol.chat-answer__list li').map((li) => li.text())).toStrictEqual([
      '하나',
      '둘',
    ])
  })

  it('[1] <script>는 요소가 아니라 글자로 보인다', () => {
    const w = mountAnswer('<script>alert(1)</script> **<b>굵게</b>**')

    expect(w.find('script').exists()).toBe(false)
    expect(w.find('b').exists()).toBe(false)
    expect(w.text()).toContain('<script>alert(1)</script>')
    expect(w.find('strong').text()).toBe('<b>굵게</b>')
  })

  it('[1] 닫히지 않은 **는 글자 그대로이고 굵게가 없다', () => {
    const w = mountAnswer('**제출 서류 목록')

    expect(w.find('strong').exists()).toBe(false)
    expect(w.text()).toBe('**제출 서류 목록')
  })

  it('[2] 「이름: 값」 목록은 dt · dd 두 칸이다', () => {
    const w = mountAnswer('- 지역: 서울\n- **면허**: 정보통신공사업')

    expect(w.findAll('dt').map((el) => el.text())).toStrictEqual(['지역', '면허'])
    expect(w.findAll('dd').map((el) => el.text())).toStrictEqual(['서울', '정보통신공사업'])
    expect(w.find('ul').exists()).toBe(false)
  })

  it('[3] [근거 n]은 작은 번호 표시이고, 답 아래에 「근거 n 문서 쪽」이 번호대로 있다', () => {
    const w = mountAnswer('서류가 필요합니다 [근거 1] 인력은 [근거 2]', [
      { n: 1, title: '공고문', location: '2쪽' },
      { n: 2, title: '과업지시서.pdf', location: '7쪽' },
    ])

    expect(w.findAll('sup.chat-cite').map((el) => el.text())).toStrictEqual(['1', '2'])
    expect(w.text()).not.toContain('[근거')
    expect(w.findAll('.chat-answer__source').map((el) => el.text())).toStrictEqual([
      '근거 1 공고문 2쪽',
      '근거 2 과업지시서.pdf 7쪽',
    ])
  })

  it('[3] 근거 목록에 없는 번호는 본문에서 숨긴다', () => {
    const w = mountAnswer('서류 [근거 1] 인력 [근거 5]', [
      { n: 1, title: '공고문', location: '2쪽' },
    ])

    expect(w.findAll('sup.chat-cite').map((el) => el.text())).toStrictEqual(['1'])
    expect(w.text()).not.toContain('5')
  })

  it('[3] 근거에 n이 없으면 순서대로 1부터 맞춘다', () => {
    const w = mountAnswer('서류 [근거 2]', [
      { title: '공고 정보', location: '' },
      { title: '공고문', location: '3쪽' },
    ])

    expect(w.findAll('sup.chat-cite').map((el) => el.text())).toStrictEqual(['2'])
    expect(w.findAll('.chat-answer__source').map((el) => el.text())).toStrictEqual([
      '근거 1 공고 정보',
      '근거 2 공고문 3쪽',
    ])
  })

  it('[3] 근거가 없으면 근거 목록도 없고, 본문의 [근거 n]도 숨긴다', () => {
    const w = mountAnswer('제안서입니다 [근거 1]')

    expect(w.find('.chat-answer__sources').exists()).toBe(false)
    expect(w.text()).toBe('제안서입니다')
  })
})
