import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import HomeTaskCards from '@/components/home/HomeTaskCards.vue'
import taskCardsSource from '@/components/home/HomeTaskCards.vue?raw'

// FR-BID-01.13 로그인 메인 할 일 카드.
// FR-BID-01.18 (디자이너 검수 2차): 카드가 「맞춤 공고 보기 · 입찰 진행 보드 · 커뮤니티 · 우리 회사」 설명 카드에서
// 「마감 임박 · 준비 중 · 체크리스트 · 커뮤니티」 숫자 4칸으로 바뀌었다 (지시로 모양 · 문구가 바뀜).
// 숫자는 HomeMain이 넘기는 보드(07 PlanCard)로 센다. 부르는 중 · 실패(null)면 숫자 대신 화살표인 동작(옛 [5])은 그대로 본다.
// 맞춤 공고 수는 2구역 「우리 회사 맞춤」 칸으로 옮겼다 (HomeMatched.spec).

const NOW = new Date('2026-12-08T10:00:00+09:00')
const card = (over = {}) => ({
  watchId: 1,
  stage: 'NOTICE',
  closeAt: '2026-12-20T17:00:00+09:00',
  closed: false,
  canceled: false,
  checklistDone: 0,
  checklistTotal: 0,
  ...over,
})

let wrapper

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

function mountCards(board, extra = {}) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:pathMatch(.*)*', component: { template: '<div />' } }],
  })
  wrapper = mount(HomeTaskCards, {
    props: { board, now: NOW, ...extra },
    global: { plugins: [router] },
  })
  return wrapper
}

const tile = (w, key) => w.find(`[data-testid="home-task-${key}"]`)
const num = (w, key) => tile(w, key).find('.home-tasks__num')

describe('HomeTaskCards 숫자 4칸 (FR-BID-01.13 · 01.18)', () => {
  it('제목은 읽기 프로그램용 「무엇을 하시겠습니까?」이고, 4칸이 차례로 보드 · 보드 · 보드 · 게시판으로 간다', () => {
    const w = mountCards([])

    expect(w.find('h2').text()).toBe('무엇을 하시겠습니까?')
    const keys = ['closing', 'prep', 'checklist', 'community']
    expect(keys.map((k) => tile(w, k).attributes('href'))).toEqual([
      '/plans',
      '/plans',
      '/plans',
      '/posts',
    ])
    expect(keys.map((k) => tile(w, k).find('.home-tasks__name').text())).toEqual([
      '마감 임박',
      '준비 중',
      '체크리스트',
      '커뮤니티',
    ])
    // 칸마다 오른쪽 위 아이콘(꾸밈) 하나
    for (const k of keys) {
      expect(tile(w, k).findAll('.home-tasks__icon')).toHaveLength(1)
      expect(tile(w, k).find('.home-tasks__icon').attributes('aria-hidden')).toBe('true')
    }
  })

  it('마감 임박은 마감 전 · 취소 아니고 D-3 이내(D-day 포함)만 센다', () => {
    const w = mountCards([
      card({ closeAt: '2026-12-08T17:00:00+09:00' }), // D-day
      card({ closeAt: '2026-12-11T09:00:00+09:00' }), // D-3
      card({ closeAt: '2026-12-12T09:00:00+09:00' }), // D-4 → 아님
      card({ closeAt: '2026-12-09T09:00:00+09:00', canceled: true }), // 취소 → 아님
      card({ closeAt: '2026-12-07T09:00:00+09:00', closed: true }), // 마감 지남 → 아님
      card({ closeAt: null }), // 마감 없음 → 아님
    ])

    expect(num(w, 'closing').text()).toBe('2')
  })

  it('준비 중은 「준비」 칸(PREP) 카드 수, 체크리스트는 완료/전체 합이다', () => {
    const w = mountCards([
      card({ stage: 'PREP', checklistDone: 1, checklistTotal: 3 }),
      card({ stage: 'PREP', checklistDone: 1, checklistTotal: 2 }),
      card({ stage: 'BID' }),
    ])

    expect(num(w, 'prep').text()).toBe('2')
    expect(num(w, 'checklist').text()).toBe('2/5')
  })

  it('보드가 비었으면 0 · 0 · 0/0이다 (정확히 센 값)', () => {
    const w = mountCards([])

    expect(['closing', 'prep', 'checklist'].map((k) => num(w, k).text())).toEqual(['0', '0', '0/0'])
  })

  it('[5] 보드를 부르는 중 · 실패(null)면 세 칸은 숫자 대신 화살표이고, 4칸 링크는 그대로다', () => {
    const w = mountCards(null)

    expect(w.findAll('.home-tasks__num')).toHaveLength(0)
    // FR-BID-01.21 (C1): 커뮤니티는 큰 화살표 대신 큰 말풍선 아이콘이라 큰 화살표는 3개 (지시로 바뀜)
    expect(w.findAll('.home-tasks__go')).toHaveLength(3)
    expect(w.findAll('[data-testid^="home-task-"]')).toHaveLength(4)
  })

  // FR-BID-01.24: 새 댓글 수를 모를 때(받기 전 · 실패 · 칸 없음)의 모양으로 남는다
  it('새 댓글 수를 모르면 커뮤니티는 숫자 없는 바로가기다 (숫자 자리 말풍선 아이콘, 오른쪽 위 화살표)', () => {
    const w = mountCards([card()])

    expect(num(w, 'community').exists()).toBe(false)
    expect(tile(w, 'community').find('.home-tasks__go').exists()).toBe(false)
    expect(tile(w, 'community').find('.home-tasks__chat').classes()).toContain('mdi-chat-outline')
    expect(tile(w, 'community').find('.home-tasks__icon').classes()).toContain(
      'mdi-arrow-top-right',
    )
  })
})

// FR-BID-01.21 (C1): 4칸 기본 모양이 모두 같다
describe('HomeTaskCards 기본 상태 (FR-BID-01.21)', () => {
  it('처음부터 고른 모양인 칸이 없다 (첫 칸만 다르게 하는 규칙이 없고, 4칸 클래스가 같다)', () => {
    const w = mountCards([card()])

    expect(taskCardsSource).not.toMatch(/first-child|nth-child/)
    const classes = ['closing', 'prep', 'checklist', 'community'].map((k) =>
      tile(w, k).classes().join(' '),
    )
    expect(new Set(classes).size).toBe(1)
  })
})

// FR-BID-01.24 로그인 메인 넷째 칸 「새 댓글 n」 (안 읽은 COMMENT_NEW 수, FR-BID-01.22)
describe('HomeTaskCards 새 댓글 수 (FR-BID-01.24)', () => {
  it('수를 받으면 넷째 칸은 「새 댓글」 숫자이고 알림함으로 간다 (커뮤니티 바로가기는 없다)', () => {
    const w = mountCards([card()], { commentCount: 3 })

    expect(tile(w, 'community').exists()).toBe(false)
    expect(num(w, 'comments').text()).toBe('3')
    expect(tile(w, 'comments').find('.home-tasks__name').text()).toBe('새 댓글')
    expect(tile(w, 'comments').attributes('href')).toBe('/me/notifications')
    expect(tile(w, 'comments').find('.home-tasks__chat').exists()).toBe(false)
    expect(tile(w, 'comments').find('.home-tasks__icon').classes()).toContain('mdi-chat-outline')
    expect(w.findAll('[data-testid^="home-task-"]')).toHaveLength(4)
  })

  it('0도 숫자 「0」으로 보인다', () => {
    const w = mountCards([card()], { commentCount: 0 })

    expect(num(w, 'comments').text()).toBe('0')
  })

  it('보드가 실패해도 새 댓글 수는 따로 보인다 (세 칸만 화살표)', () => {
    const w = mountCards(null, { commentCount: 5 })

    expect(w.findAll('.home-tasks__go')).toHaveLength(3)
    expect(num(w, 'comments').text()).toBe('5')
  })

  it('새 댓글 칸도 다른 세 칸과 클래스가 같다', () => {
    const w = mountCards([card()], { commentCount: 2 })

    const classes = ['closing', 'prep', 'checklist', 'comments'].map((k) =>
      tile(w, k).classes().join(' '),
    )
    expect(new Set(classes).size).toBe(1)
  })
})

// BUG-1223: 960~1440px에서 칸 폭이 93~126px로 좁아지면 「6/12」가 오른쪽 위 아이콘과 겹치고
// 「체크리스트」가 두 줄로 끊겼다. jsdom은 배치를 계산하지 못하므로, 좁은 칸 규칙이 있는지를 소스로 본다
// (실제 폭별 측정은 PR 본문의 playwright 결과).
describe('HomeTaskCards 좁은 칸 (BUG-1223)', () => {
  const style = taskCardsSource.slice(taskCardsSource.indexOf('<style'))
  const narrow = () => {
    const m = style.match(/@container\s*\(max-width:\s*([\d.]+)px\)\s*\{([\s\S]*?)\n {2}\}/)
    return m ? { max: Number(m[1]), body: m[2] } : null
  }

  it('칸 목록이 자기 폭을 재는 상자다 (container-type: inline-size)', () => {
    expect(style).toMatch(/\.home-tasks__list\s*\{[^}]*container-type:\s*inline-size/)
  })

  it('목록 폭이 4칸 · 126px 칸(540px)일 때까지 좁은 칸 규칙이 걸리고, 1920 칸(556px)에는 걸리지 않는다', () => {
    const rule = narrow()
    expect(rule).not.toBeNull()
    expect(rule.max).toBeGreaterThanOrEqual(540)
    expect(rule.max).toBeLessThan(556)
  })

  it('좁은 칸에서는 이름 · 숫자 글자와 안쪽 여백을 줄인다', () => {
    const { body } = narrow()
    const px = (sel, prop) => {
      const m = body.match(new RegExp(`\\${sel}\\s*\\{[^}]*${prop}:\\s*([\\d.]+)px`))
      return m ? Number(m[1]) : null
    }
    expect(px('.home-tasks__name', 'font-size')).toBeLessThan(16)
    expect(px('.home-tasks__num', 'font-size')).toBeLessThan(29)
    expect(body).toMatch(/\.home-tasks__card\s*\{[^}]*padding:/)
  })

  it('2열인 360px(600px 미만)에는 좁은 칸 규칙을 걸지 않는다', () => {
    expect(style).toMatch(/@media \(min-width:\s*600px\)\s*\{\s*@container/)
  })
})
