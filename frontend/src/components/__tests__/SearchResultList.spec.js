// FR-USER-02.11 (디자인 시안 v2): 빈 · 오류 안내 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import SearchResultList from '@/components/SearchResultList.vue'

// FR-BID-02.14 결과 목록 (체크리스트 1~9, 10번은 사람이 화면으로 확인).
// 하트(찜) 동작은 FR-WATCH-01.7이 SearchResultList.watch.spec.js에서 본다.
// FR-BID-02.22(12/08)에서 고친 것 (구조·문구만): 카드 → 줄(.bid-card → .bid-row), 칩 .v-chip → .ui-chip,
// 「등록공고」 칩이 없어져 [3]의 칩 목록이 빈 배열, 빈·쪽 초과·로딩 문구는 하십시오체. 개수·순서·이벤트 기대값은 그대로다.

const NOW = new Date('2026-12-03T10:00:00+09:00')
const ERROR_TEXT = '공고를 불러오지 못했습니다'
const RETRY_TEXT = '다시 시도'
const EMPTY_TEXT = '조건에 맞는 공고가 없습니다'
const PAST_END_TEXT = '이 쪽에는 공고가 없습니다'
const RESET_TEXT = '필터 초기화'
const FIRST_PAGE_TEXT = '첫 쪽으로'

// 07 BidSummary 모양. 공고명으로 BidCard가 그린 카드를 센다.
function bid(n, overrides = {}) {
  return {
    bidNoticeNo: `R26BK${String(n).padStart(8, '0')}`,
    bidNoticeOrd: '000',
    title: `테스트 공고 ${n}`,
    demandAgencyName: '○○광역시 ○○구',
    estimatedPrice: 120000000,
    budgetAmount: null,
    closeAt: '2026-12-04T10:00:00+09:00',
    noticeKind: '등록공고',
    isNegotiation: false,
    watched: false,
    ...overrides,
  }
}

let router
let wrapper

beforeEach(async () => {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids/:bidNo', component: { template: '<div />' } },
    ],
  })
  router.push('/')
  await router.isReady()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.restoreAllMocks()
})

function mountList(props) {
  wrapper = mount(SearchResultList, {
    props: { items: null, totalCount: null, status: 'ready', now: NOW, ...props },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  return wrapper
}

const titles = (w) => w.findAll('h3').map((h) => h.text())
// 목록이 올린 이벤트 이름. 눌림(click)은 DOM 이벤트가 뿌리에서 잡힌 것이라 뺀다.
const emittedNames = (w) => Object.keys(w.emitted()).filter((name) => name !== 'click')
const buttonByText = (w, text) => w.findAll('button').find((b) => b.text() === text)

describe('SearchResultList', () => {
  it('[1] ready + items 2개 → 카드 2개, 받은 순서 그대로 (공고명·번호 순서)', () => {
    const w = mountList({ items: [bid(7), bid(3)], totalCount: 2 })

    expect(titles(w)).toEqual(['테스트 공고 7', '테스트 공고 3'])
    const hrefs = w.findAll('h3 a').map((a) => a.attributes('href'))
    expect(hrefs).toEqual(['/bids/R26BK00000007', '/bids/R26BK00000003'])
    expect(w.find('.bid-card-skeleton').exists()).toBe(false)
  })

  it('[2] 마감 지난 카드: now 12/03 10:00, closeAt 12/03 09:59 → 「마감」 배지, 흐리게 하는 클래스·opacity 없음', () => {
    const w = mountList({
      items: [bid(1, { closeAt: '2026-12-03T09:59:00+09:00' })],
      totalCount: 1,
    })

    const chips = w.findAll('.ui-chip').map((chip) => chip.text())
    expect(chips).toContain('마감')
    const card = w.find('.bid-row')
    expect(card.classes().join(' ')).not.toMatch(/opacity|disabled|dim|faded/)
    expect(card.attributes('style') ?? '').not.toContain('opacity')
    expect(card.element.closest('[style*="opacity"]')).toBeNull()
  })

  it('[3] closeAt null → D-day 배지 없음, 「마감일 미정」', () => {
    const w = mountList({ items: [bid(1, { closeAt: null })], totalCount: 1 })

    const chips = w.findAll('.ui-chip').map((chip) => chip.text())
    expect(chips).toEqual([])
    expect(chips.some((c) => /^D-|^마감$/.test(c))).toBe(false)
    expect(w.text()).toContain('마감일 미정')
  })

  it('[4] 어느 카드에도 「취소됨」 글자가 없다', () => {
    const w = mountList({
      items: [bid(1), bid(2, { closeAt: null }), bid(3, { closeAt: '2026-12-03T09:59:00+09:00' })],
      totalCount: 3,
    })

    expect(w.findAll('.bid-row')).toHaveLength(3)
    expect(w.text()).not.toContain('취소됨')
  })

  it.each([
    ['status loading', { status: 'loading', items: null }],
    ['ready인데 items null', { status: 'ready', items: null }],
    ['ready인데 items 없음(undefined)', { status: 'ready', items: undefined }],
  ])('[6] 로딩(%s): 스켈레톤 4개, 카드·빈·오류 문구 없음, role="status" 하나', (_name, props) => {
    const w = mountList(props)

    expect(w.findAll('.bid-card-skeleton')).toHaveLength(4)
    expect(w.find('.bid-row').exists()).toBe(false)
    for (const text of [EMPTY_TEXT, PAST_END_TEXT, ERROR_TEXT]) {
      expect(w.text()).not.toContain(text)
    }
    expect(w.findAll('button')).toHaveLength(0)

    const statuses = w.findAll('[role="status"]')
    expect(statuses).toHaveLength(1)
    expect(statuses[0].text()).toBe('공고를 불러오는 중입니다')
    expect(statuses[0].element.closest('[aria-hidden="true"]')).toBeNull()
    expect(w.findAll('[role="alert"]')).toHaveLength(0)
    expect(w.findAll('[aria-live]')).toHaveLength(0)
    for (const skeleton of w.findAll('.bid-card-skeleton')) {
      expect(skeleton.element.closest('[aria-hidden="true"]')).not.toBeNull()
    }
  })

  it('[7] 0건 + hasFilter: 문구와 「필터 초기화」, 누르면 reset-filter 한 번 (마운트만으로는 없음)', async () => {
    const w = mountList({ items: [], totalCount: 0, hasFilter: true })

    expect(w.text()).toContain(EMPTY_TEXT)
    expect(emittedNames(w)).toEqual([])

    await buttonByText(w, RESET_TEXT).trigger('click')

    expect(w.emitted('reset-filter')).toHaveLength(1)
    expect(emittedNames(w)).toEqual(['reset-filter'])
  })

  it.each([
    ['hasFilter false', { hasFilter: false }],
    ['hasFilter 기본값', {}],
  ])('[7] 0건 + %s: 문구만 보이고 버튼이 없다', (_name, extra) => {
    const w = mountList({ items: [], totalCount: 0, ...extra })

    expect(w.text()).toContain(EMPTY_TEXT)
    expect(w.text()).not.toContain(RESET_TEXT)
    expect(w.findAll('button')).toHaveLength(0)
  })

  it('[7] items 빈 배열 + totalCount 없음(null)도 0건으로 본다', () => {
    const w = mountList({ items: [], totalCount: null, hasFilter: true })

    expect(w.text()).toContain(EMPTY_TEXT)
    expect(w.text()).not.toContain(PAST_END_TEXT)
    expect(buttonByText(w, RESET_TEXT)).toBeDefined()
  })

  it('[8] 쪽 초과(빈 배열 + 41): 문구와 「첫 쪽으로」, 마운트만으로는 이벤트 0, 누르면 first-page 한 번', async () => {
    const w = mountList({ items: [], totalCount: 41, hasFilter: true })

    expect(w.text()).toContain(PAST_END_TEXT)
    expect(w.text()).not.toContain(EMPTY_TEXT)
    expect(w.text()).not.toContain(RESET_TEXT)
    expect(emittedNames(w)).toEqual([])

    await buttonByText(w, FIRST_PAGE_TEXT).trigger('click')

    expect(w.emitted('first-page')).toHaveLength(1)
    expect(emittedNames(w)).toEqual(['first-page'])
  })

  it('[9] 오류: 문구와 「다시 시도」, 누르면 retry 한 번, 카드·스켈레톤·빈 문구 없음', async () => {
    const w = mountList({ status: 'error', items: null })

    expect(w.text()).toContain(ERROR_TEXT)
    expect(w.findAll('[role="alert"]')).toHaveLength(1)
    expect(w.find('.bid-row').exists()).toBe(false)
    expect(w.find('.bid-card-skeleton').exists()).toBe(false)
    expect(w.text()).not.toContain(EMPTY_TEXT)
    expect(emittedNames(w)).toEqual([])

    await buttonByText(w, RETRY_TEXT).trigger('click')

    expect(w.emitted('retry')).toHaveLength(1)
  })

  it('[9] retrying이면 「다시 시도」가 막히고 눌러도 retry가 없다', async () => {
    const w = mountList({ status: 'error', items: null, retrying: true })

    const button = buttonByText(w, RETRY_TEXT)
    expect(button.attributes('disabled')).toBeDefined()
    await button.trigger('click')

    expect(w.emitted('retry')).toBeUndefined()
  })

  it('[9] 오류는 이전에 받은 items가 있어도 카드를 지우고 오류만 보인다', () => {
    const w = mountList({ status: 'error', items: [bid(1)], totalCount: 1 })

    expect(w.text()).toContain(ERROR_TEXT)
    expect(w.find('.bid-row').exists()).toBe(false)
  })
})
