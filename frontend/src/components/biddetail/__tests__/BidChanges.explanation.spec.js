import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import http from '@/api/http'
import BidChanges from '@/components/biddetail/BidChanges.vue'
import UiSectionHead from '@/components/ui/UiSectionHead.vue'

// FR-AI-06.6 변경 내역 차수마다 「AI 해설」 한 칸 (docs/requirements/AI.md 06.6 1~6번)
// steps[].explanation은 서버 FR-AI-06.5(#1185) 응답 모양(AI-06 정한 것 5)이다. 12/10 로컬 서버 응답과 같은 것을 확인했다.
vi.mock('@/api/http', () => ({ default: { get: vi.fn() } }))

const get = vi.mocked(http.get)
const MADE_AT = '2026-12-04T09:00:00+09:00'

let wrapper
async function mountChanges(steps) {
  get.mockResolvedValue({ bidNoticeNo: 'R1', steps, collectedAt: '2026-12-04T09:00:00+09:00' })
  wrapper = mount(BidChanges, { props: { bidNo: 'R1' } })
  await flushPromises()
}

const step = (ord, changes, explanation) => {
  const base = { bidNoticeOrd: ord, changedAt: `2026-12-0${Number(ord)}T10:00:00+09:00`, changes }
  return explanation === undefined ? base : { ...base, explanation }
}
const closeChange = {
  type: 'CLOSE_AT',
  oldValue: '2026-12-03T18:00:00+09:00',
  newValue: '2026-12-05T18:00:00+09:00',
}
const fileChange = { type: 'ATTACHMENT_ADDED', oldValue: null, newValue: '과업지시서(2차).hwp' }

const notes = () => wrapper.findAll('[data-testid="bid-change-note"]')
// 줄 순서: 바뀐 값 줄은 「C:라벨」, 해설 칸은 「N:글」
const order = () =>
  wrapper
    .findAll('.ui-list > li')
    .map((li) =>
      li.attributes('data-testid') === 'bid-change-note'
        ? `N:${li.find('.bid-changes__note-text').text()}`
        : `C:${li.find('strong').text()}`,
    )

describe('FR-AI-06.6 변경 내역 AI 해설', () => {
  beforeEach(() => get.mockReset())
  afterEach(() => wrapper?.unmount())

  it('[1] 차수마다 그 차수 바뀐 값 줄 바로 아래에 칩 · 글 · 만든 시각이 있다', async () => {
    await mountChanges([
      step('001', [fileChange], { text: '과업지시서가 새로 붙었습니다.', madeAt: MADE_AT }),
      step('002', [closeChange, { type: 'TITLE', oldValue: '가', newValue: '나' }], {
        text: '마감이 2일 늦어졌습니다.',
        madeAt: MADE_AT,
      }),
    ])

    expect(order()).toEqual([
      'C:입찰 마감',
      'C:공고명',
      'N:마감이 2일 늦어졌습니다.',
      // FR-BID-03.20: 첨부 변경은 「첨부 변경」 한 줄로 묶였다 (줄 이름 기대값만 바꿈)
      'C:첨부 변경',
      'N:과업지시서가 새로 붙었습니다.',
    ])
    const first = notes()[0]
    // 칩은 「AI 해설」이고, 읽기 프로그램에는 어느 차수 해설인지 함께 읽힌다
    expect(first.find('.bid-changes__note-chip').text()).toBe('AI 해설 차수 002')
    expect(first.find('.bid-changes__note-chip .d-sr-only').text()).toBe('차수 002')
    const time = first.get('time')
    expect(time.text()).toBe('12월 4일 09:00 기준')
    expect(time.attributes('datetime')).toBe(MADE_AT)
  })

  it('[2] 글은 글자로만 넣는다 (태그를 그리지 않는다)', async () => {
    await mountChanges([
      step('002', [closeChange], {
        text: '<b>굵게</b> <img src=x onerror=alert(1)>',
        madeAt: MADE_AT,
      }),
    ])
    const text = notes()[0].get('.bid-changes__note-text')
    expect(text.text()).toBe('<b>굵게</b> <img src=x onerror=alert(1)>')
    expect(text.find('b').exists()).toBe(false)
    expect(text.find('img').exists()).toBe(false)
  })

  it.each([
    ['null', null],
    ['키 없음', undefined],
    ['글자가 아님', 'AI 해설'],
    ['text 없음', { madeAt: MADE_AT }],
    ['text가 수', { text: 3, madeAt: MADE_AT }],
    ['text가 공백뿐', { text: '  \n ', madeAt: MADE_AT }],
  ])('[3] explanation이 %s이면 칸이 없고 바뀐 값 줄은 그대로', async (_, explanation) => {
    await mountChanges([step('002', [closeChange], explanation)])
    expect(notes()).toHaveLength(0)
    expect(order()).toEqual(['C:입찰 마감'])
  })

  it.each([
    ['null', null],
    ['날짜가 아님', '어제'],
  ])('[4] madeAt이 %s이면 시각만 빼고 칸은 보인다', async (_, madeAt) => {
    await mountChanges([step('002', [closeChange], { text: ' 마감이 늦어졌습니다. ', madeAt })])
    expect(notes()).toHaveLength(1)
    expect(notes()[0].get('.bid-changes__note-text').text()).toBe('마감이 늦어졌습니다.')
    expect(notes()[0].find('time').exists()).toBe(false)
  })

  it('[5] 비교 항목이 그대로인 차수는 해설이 와도 그리지 않는다', async () => {
    await mountChanges([step('002', [], { text: '바뀐 것이 없습니다.', madeAt: MADE_AT })])
    expect(notes()).toHaveLength(0)
    expect(wrapper.text()).toContain('비교한 항목은 그대로입니다')
  })

  it('[6] 머리 건수는 바뀐 값 줄 수다 (해설 칸은 세지 않는다)', async () => {
    await mountChanges([
      step('001', [fileChange], { text: '가.', madeAt: MADE_AT }),
      step('002', [closeChange], { text: '나.', madeAt: MADE_AT }),
    ])
    expect(notes()).toHaveLength(2)
    expect(wrapper.findComponent(UiSectionHead).props('count')).toBe(2)
  })
})
