import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getRecommendedBids } from '@/api/recommended'
import { watchBid } from '@/api/watches'
import HomeMatched from '@/components/home/HomeMatched.vue'
import matchedSource from '@/components/home/HomeMatched.vue?raw'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/watches', () => ({
  watchBid: vi.fn(),
  unwatchBid: vi.fn(),
  watchPreSpec: vi.fn(),
  unwatchPreSpec: vi.fn(),
}))

vi.mock('@/api/recommended', () => ({ getRecommendedBids: vi.fn() }))

// FR-BID-01.18 로그인 메인 2구역 「우리 회사 맞춤 공고」 (디자이너 검수 2차, 시안 377:10884).
// 응답은 07 맞춤 목록(BidSummary + score) · 보드(PlanCard) · 홈(today.totalCount) 모양.
// FR-BID-01.37 L6로 바뀐 것: 줄이 맞춤 목록과 같은 BidRow가 되어 「n개 일치」의 n은 score가 아니라 맞은 조건 칩 개수
//   (matchedKeywords + matchedCategory, FR-MATCH-02.5)다. 그래서 줄 데이터에 07 맞춤 목록의 matchedKeywords · matchedCategory를 넣고
//   (score 2 = 키워드 1 + 분류 1), 「점수 0」 줄은 맞은 조건이 없는 줄로 바꿨다. 금액은 BidRow가 이름(추정가격)과 금액을 나눠 그려 금액만 본다.

const NOW = new Date('2026-12-08T10:00:00+09:00')
const bid = (n, over = {}) => ({
  bidNoticeNo: `R26BK0000000${n}`,
  title: `맞춤 공고 ${n}`,
  estimatedPrice: 120000000,
  budgetAmount: null,
  closeAt: '2026-12-11T18:00:00+09:00',
  score: 2,
  matchedKeywords: ['클라우드'],
  matchedCategory: '소프트웨어개발',
  ...over,
})

let wrapper
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

function mountMatched(props) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:pathMatch(.*)*', component: { template: '<div />' } }],
  })
  wrapper = mount(HomeMatched, {
    props: { status: 'ready', now: NOW, ...props },
    attachTo: document.body,
    global: { plugins: [router] },
  })
  return wrapper
}

describe('HomeMatched (FR-BID-01.18)', () => {
  // FR-BID-01.19 (예진 지시 12/09, 시안 377:10797): 줄 수 기준이 5 → 4로 바뀌어 기대값을 고침. 5건이 와도 4줄만 보이는지를 그대로 확인한다
  // FR-BID-01.64 바뀜 2(요구사항 변경): 맞춤 줄의 「n개 일치」를 빼고 맞은 조건은 기관 이름 옆 「#키워드」 글자라 기대를 고쳤다
  it('상위 4건만 줄로 보이고, 줄마다 「#맞은 조건」 · D-day · 제목 링크 · 금액이고 「n개 일치」는 없다', () => {
    const w = mountMatched({ items: [1, 2, 3, 4, 5, 6].map((n) => bid(n)), totalCount: 6 })

    const rows = w.findAll('.home-matched__row')
    expect(rows).toHaveLength(4)
    expect(rows.map((row) => row.find('a').attributes('href'))).toEqual(
      [1, 2, 3, 4].map((n) => `/bids/R26BK0000000${n}`),
    )
    expect(rows[0].text()).not.toContain('개 일치')
    expect(rows[0].find('.bid-row__meta .matched-chips--plain').exists()).toBe(true)
    expect(rows[0].text()).toContain('D-3')
    expect(rows[0].find('a').attributes('href')).toBe('/bids/R26BK00000001')
    expect(rows[0].text()).toContain('추정가격')
    expect(rows[0].text()).toContain('1억 2,000만원')
    expect(w.find('h2').text()).toBe('우리 회사 맞춤 공고')
    expect(w.find('a[href="/company/conditions"]').text()).toBe('맞춤 조건 바꾸기 →')
  })

  it('점수가 0이면 「n개 일치」 글자가 없다 (100점 환산 없음)', () => {
    const w = mountMatched({
      items: [bid(1, { score: 0, matchedKeywords: [], matchedCategory: null })],
    })

    expect(w.find('.home-matched__row').text()).not.toContain('일치')
  })

  // FR-BID-01.41 3 (요구사항 변경): 숫자 4칸 상자는 탭 3칸이 되어 「오늘 새 공고」 칸이 없다. 값은 찜 목록 totalCount(watchTotal)로 받는다
  // FR-BID-01.51 1: 셋째 탭 이름이 「찜 진행 중」 → 「찜한 공고」로 바뀌어 기대값을 고침
  it('탭 3칸이 「우리 회사 맞춤 · 이번 주 마감 · 찜한 공고」 순서로 이름 · 수를 보이고 「오늘 새 공고」는 없다', () => {
    const w = mountMatched({
      items: [bid(1)],
      totalCount: 23,
      closingThisWeekCount: 4,
      watchTotal: 1234,
      watchStatus: 'ready',
    })

    expect(w.find('[role="tablist"]').classes()).toContain('home-matched__tabs')
    expect(w.findAll('[role="tab"]').map((t) => t.text())).toEqual([
      '우리 회사 맞춤23건',
      '이번 주 마감4건',
      '찜한 공고1,234건',
    ])
    expect(w.text()).not.toContain('오늘 새 공고')
    expect(w.findAll('[role="tab"]').map((t) => t.attributes('aria-selected'))).toEqual([
      'true',
      'false',
      'false',
    ])
    expect(w.find('[role="tabpanel"]').exists()).toBe(true)
    expect(w.find('.home-matched__tab--on').attributes('data-testid')).toBe('home-tab-matched')
  })

  it('수를 모르면 숫자 자리는 「—」이고 0은 「0건」이다', () => {
    let w = mountMatched({ items: [bid(1)], totalCount: 0, closingThisWeekCount: 0 })
    expect(w.findAll('[role="tab"]').map((t) => t.text())).toEqual([
      '우리 회사 맞춤0건',
      '이번 주 마감0건',
      '찜한 공고—',
    ])
    wrapper.unmount()

    w = mountMatched({ items: [] })
    expect(w.findAll('[role="tab"]').every((t) => t.text().includes('—'))).toBe(true)
  })

  it('회사명이 있으면 「FOR 회사명」, 없으면 그 줄이 없다', () => {
    let w = mountMatched({ items: [], companyName: '(주)한빛소프트' })
    expect(w.find('.home-matched__eyebrow').text()).toBe('FOR (주)한빛소프트')
    wrapper.unmount()

    w = mountMatched({ items: [] })
    expect(w.find('.home-matched__eyebrow').exists()).toBe(false)
  })

  it('불러오는 중 · 실패 · 0건은 각각 안내 한 줄이고 줄 목록이 없다', () => {
    let w = mountMatched({ status: 'loading' })
    expect(w.text()).toContain('맞춤 공고를 불러오는 중입니다')
    wrapper.unmount()

    w = mountMatched({ status: 'error' })
    expect(w.text()).toContain('맞춤 공고를 불러오지 못했습니다')
    expect(w.find('a[href="/recommended"]').exists()).toBe(true)
    wrapper.unmount()

    w = mountMatched({ items: [] })
    expect(w.text()).toContain('아직 맞춤 공고가 없습니다')
    expect(w.find('.home-matched__list').exists()).toBe(false)
  })
})

// FR-BID-01.24 2구역 요약의 「이번 주 마감」 (맞춤 응답 closingThisWeekCount, FR-BID-01.23). FR-BID-01.41부터 탭 칸이다
describe('HomeMatched 이번 주 마감 (FR-BID-01.24)', () => {
  // FR-BID-01.37 L6: 줄이 맞춤 목록과 같은 BidRow라 하트도 같은 찜 동작이다
  it('줄의 하트를 누르면 그 공고를 찜하고, 실패하면 하트 옆에 「찜하지 못했습니다」다', async () => {
    useAuthStore().setLogin({ accessToken: 'access-token', member: { id: 1, name: '홍길동' } })
    watchBid.mockResolvedValueOnce(null).mockRejectedValueOnce(new Error('x'))
    const w = mountMatched({ items: [bid(1, { watched: false }), bid(2, { watched: false })] })
    const rows = w.findAll('.home-matched__row')

    await rows[0].find('button[aria-label="찜하기"]').trigger('click')
    await flushPromises()
    expect(watchBid).toHaveBeenCalledWith('R26BK00000001')
    expect(rows[0].find('button[aria-label="찜 해제"]').exists()).toBe(true)

    await rows[1].find('button[aria-label="찜하기"]').trigger('click')
    await flushPromises()
    expect(rows[1].find('[data-testid="watch-message"]').text()).toBe('찜하지 못했습니다')
  })
})

// FR-BID-01.41 3(L3): 탭 3칸. 고른 칸에 따라 아래 목록이 바뀐다 (자동 전환 없음)
describe('HomeMatched 탭 (FR-BID-01.41)', () => {
  const watchBidOf = (n, over = {}) =>
    bid(n, { matchedKeywords: [], matchedCategory: null, ...over })
  const titles = (w) => w.findAll('.home-matched__row h3').map((h) => h.text())
  const tab = (w, key) => w.find(`[data-testid="home-tab-${key}"]`)

  beforeEach(() => {
    vi.mocked(getRecommendedBids).mockReset()
  })

  it('←→로 칸 사이 초점이 옮겨 가고(끝에서 처음으로), Enter · 누르기로 고르면 목록이 바뀐다. 처음은 맞춤이고 자동 전환은 없다', async () => {
    vi.mocked(getRecommendedBids).mockResolvedValue({ items: [] })
    const w = mountMatched({
      items: [bid(1)],
      watchStatus: 'ready',
      watchItems: [watchBidOf(9, { title: '찜한 공고 9' })],
      watchTotal: 1,
    })

    expect(titles(w)).toEqual(['맞춤 공고 1'])
    expect(tab(w, 'matched').attributes('tabindex')).toBe('0')
    expect(tab(w, 'watching').attributes('tabindex')).toBe('-1')

    await tab(w, 'matched').trigger('keydown', { key: 'ArrowLeft' })
    expect(document.activeElement).toBe(tab(w, 'watching').element)
    await tab(w, 'watching').trigger('keydown', { key: 'ArrowRight' })
    expect(document.activeElement).toBe(tab(w, 'matched').element)
    await tab(w, 'matched').trigger('keydown', { key: 'ArrowRight' })
    expect(document.activeElement).toBe(tab(w, 'closing-week').element)
    // 초점만 옮겨 갔을 뿐 고른 칸은 그대로
    expect(titles(w)).toEqual(['맞춤 공고 1'])

    await tab(w, 'watching').trigger('click')
    expect(tab(w, 'watching').attributes('aria-selected')).toBe('true')
    expect(titles(w)).toEqual(['찜한 공고 9'])
    // 찜 진행 중 줄은 하트가 켜진 채다
    expect(w.find('.home-matched__row button[aria-label="찜 해제"]').exists()).toBe(true)
  })

  // 서버가 마감순 4건을 주므로 이번 주(KST 일요일 23:59:59)가 지났거나 이미 마감한 것은 화면에서 거른다
  it('이번 주 마감은 그 칸을 처음 고를 때 한 번만 불러 이번 주(일요일 23:59:59까지) 마감 · 마감 전인 것만 보인다', async () => {
    // NOW = 2026-12-08(화) 10:00 KST → 이번 주 끝 12-13(일) 23:59:59
    vi.mocked(getRecommendedBids).mockResolvedValue({
      items: [
        bid(1, { title: '지난 공고', closeAt: '2026-12-08T09:59:00+09:00' }),
        bid(2, { title: '일요일 끝', closeAt: '2026-12-13T23:59:59+09:00' }),
        bid(3, { title: '다음 주 월요일', closeAt: '2026-12-14T00:00:00+09:00' }),
        bid(4, { title: '마감일 없음', closeAt: null }),
      ],
    })
    const w = mountMatched({ items: [bid(1)], closingThisWeekCount: 1 })
    expect(getRecommendedBids).not.toHaveBeenCalled()

    await tab(w, 'closing-week').trigger('click')
    await flushPromises()
    await tab(w, 'matched').trigger('click')
    await tab(w, 'closing-week').trigger('click')
    await flushPromises()

    expect(getRecommendedBids).toHaveBeenCalledTimes(1)
    expect(getRecommendedBids).toHaveBeenCalledWith({ sort: 'closeAt', page: 1, size: 4 })
    expect(titles(w)).toEqual(['일요일 끝'])
  })

  it('칸마다 불러오는 중 · 빈 목록 · 실패 문구가 있다', async () => {
    let resolve
    vi.mocked(getRecommendedBids).mockReturnValueOnce(new Promise((r) => (resolve = r)))
    const w = mountMatched({ items: [bid(1)], watchStatus: 'error' })

    await tab(w, 'closing-week').trigger('click')
    expect(w.find('[role="tabpanel"]').text()).toContain('이번 주 마감 공고를 불러오는 중입니다')
    resolve({ items: [] })
    await flushPromises()
    expect(w.find('[role="tabpanel"]').text()).toContain('이번 주에 마감하는 맞춤 공고가 없습니다')

    await tab(w, 'watching').trigger('click')
    expect(w.find('[role="tabpanel"]').text()).toContain('찜한 공고를 불러오지 못했습니다')
    await w.setProps({ watchStatus: 'ready', watchItems: [], watchTotal: 0 })
    expect(w.find('[role="tabpanel"]').text()).toContain('진행 중인 찜한 공고가 없습니다')

    wrapper.unmount()

    vi.mocked(getRecommendedBids).mockRejectedValueOnce(new Error('x'))
    const failed = mountMatched({ items: [bid(1)] })
    await tab(failed, 'closing-week').trigger('click')
    await flushPromises()
    expect(failed.find('[role="tabpanel"]').text()).toBe('이번 주 마감 공고를 불러오지 못했습니다.')
  })
})

// FR-BID-01.51 (5차 검수 S5): 셋째 탭 「찜한 공고」 · 고른 칸 표시가 미끄러지고 목록이 짧게 페이드된다
describe('HomeMatched 탭 바꿈 움직임 (FR-BID-01.51)', () => {
  const tab = (w, key) => w.find(`[data-testid="home-tab-${key}"]`)
  const indicator = (w) => w.find('[data-testid="home-tab-indicator"]')
  const reducedRule = () =>
    matchedSource.match(/@media \(prefers-reduced-motion: reduce\)\s*\{[\s\S]*?\n\}/)?.[0] ?? ''

  beforeEach(() => {
    vi.mocked(getRecommendedBids).mockReset()
    vi.mocked(getRecommendedBids).mockResolvedValue({ items: [] })
  })

  it('[1] 셋째 탭 이름은 「찜한 공고」이고 「찜 진행 중」은 어디에도 없다', () => {
    const w = mountMatched({ items: [bid(1)], watchTotal: 3 })

    expect(tab(w, 'watching').text()).toBe('찜한 공고3건')
    expect(w.text()).not.toContain('찜 진행 중')
  })

  it('[2] 고른 칸 표시는 탭 줄 안에 하나만 있고 화면 낭독기에는 숨겨져 있다', () => {
    const w = mountMatched({ items: [bid(1)] })

    expect(w.findAll('[data-testid="home-tab-indicator"]')).toHaveLength(1)
    expect(indicator(w).attributes('aria-hidden')).toBe('true')
    expect(w.find('[role="tablist"]').element.contains(indicator(w).element)).toBe(true)
    // 표시는 탭 줄의 자식이라 탭 칸 3개 · 탭 역할 수는 그대로
    expect(w.findAll('[role="tab"]')).toHaveLength(3)
  })

  it('[3] 표시의 폭은 탭 한 칸(1/3)이고 위치는 고른 탭 번호 × 칸 폭을 따라간다', async () => {
    const w = mountMatched({ items: [bid(1)] })

    expect(parseFloat(indicator(w).element.style.width)).toBeCloseTo(100 / 3, 1)
    expect(indicator(w).element.style.transform).toBe('translateX(0%)')

    await tab(w, 'closing-week').trigger('click')
    expect(indicator(w).element.style.transform).toBe('translateX(100%)')

    await tab(w, 'watching').trigger('click')
    expect(indicator(w).element.style.transform).toBe('translateX(200%)')

    await tab(w, 'matched').trigger('click')
    expect(indicator(w).element.style.transform).toBe('translateX(0%)')
  })

  it('[4] 키보드로 초점만 옮길 때는 표시가 그대로이고, Enter로 고르면 따라간다', async () => {
    const w = mountMatched({ items: [bid(1)] })

    await tab(w, 'matched').trigger('keydown', { key: 'ArrowRight' })
    expect(indicator(w).element.style.transform).toBe('translateX(0%)')
    await tab(w, 'closing-week').trigger('click')
    expect(indicator(w).element.style.transform).toBe('translateX(100%)')
  })

  it('[5] 표시는 약 0.25초 미끄러지고, 탭마다 바탕 · 아래선은 그리지 않는다', () => {
    expect(matchedSource).toMatch(/\.home-matched__indicator\s*\{[^}]*transition:[^;}]*0\.25s/)
    expect(matchedSource).not.toMatch(/\.home-matched__tab--on::after/)
    expect(matchedSource).not.toMatch(/\.home-matched__tab--on[^{]*\{[^}]*linear-gradient/)
  })

  it('[6] 목록은 바뀔 때 약 0.2초 페이드되고 패널의 role · id · aria는 그대로다', async () => {
    expect(matchedSource).toMatch(/<Transition[^>]*mode="out-in"/)
    expect(matchedSource).toMatch(/home-matched-fade-(enter|leave)-active\s*\{[^}]*0\.2s/)

    const w = mountMatched({ items: [bid(1)], watchStatus: 'ready' })
    const panel = () => w.find('[role="tabpanel"]')
    expect(panel().attributes('id')).toBe('home-matched-panel')
    expect(panel().attributes('aria-labelledby')).toBe('home-matched-tab-matched')
    await tab(w, 'watching').trigger('click')
    expect(panel().attributes('id')).toBe('home-matched-panel')
    expect(panel().attributes('aria-labelledby')).toBe('home-matched-tab-watching')
    expect(tab(w, 'watching').attributes('aria-controls')).toBe('home-matched-panel')
  })

  it('[7] 동작 줄이기면 표시 이동 · 목록 페이드의 transition · animation이 없다', () => {
    const reduced = reducedRule()
    expect(reduced).not.toBe('')
    expect(reduced).toContain('.home-matched__indicator')
    expect(reduced).toContain('.home-matched-fade-enter-active')
    expect(reduced).toMatch(/transition:\s*none/)
  })
})
