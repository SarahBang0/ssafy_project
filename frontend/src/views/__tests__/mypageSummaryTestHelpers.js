import { flushPromises, mount } from '@vue/test-utils'
import { vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getBoard } from '@/api/plans'
import { getConditions } from '@/api/companies'
import { getWatches } from '@/api/watches'
import MyPageSummaryView from '@/views/MyPageSummaryView.vue'

// FR-MYPAGE-01.2 입찰 관리 요약 화면 테스트가 같이 쓰는 도우미 (spec 파일이 아니라 모으지 않는다).
// 쓰는 spec 파일은 '@/api/plans'·'@/api/companies'·'@/api/watches'를 vi.mock으로 막아 둔다 (getBoard·getConditions·getWatches).

export const NOW = new Date('2026-12-03T10:00:00+09:00')
export const COLLECTED_AT = '2026-12-03T10:00:00+09:00'

// 테스트 시각을 2026-12-03 10:00 KST로 고정한다 (Date만. 타이머는 그대로라 promise·flush에 영향 없다)
export function freezeNow() {
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(NOW)
}

// resolve/reject를 밖에서 부르는 Promise
export function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  promise.catch(() => {})
  return { promise, resolve, reject }
}

// 07 PlanCard (필요한 키만). 개수·거르기 검사라 stage만 의미 있다.
export function planCard(n, stage, overrides = {}) {
  return { watchId: n, stage, ...overrides }
}

export const boardBody = (items = [], collectedAt = COLLECTED_AT) => ({ items, collectedAt })

// 07 WatchItem (공고 찜). 제목 「찜한 공고 n」으로 카드를 구분한다.
export function watchItem(n, overrides = {}) {
  const closeAt = '2026-12-05T17:00:00+09:00'
  return {
    watchId: n,
    targetType: 'BID',
    bid: {
      bidNoticeNo: `R26BK${String(n).padStart(8, '0')}`,
      bidNoticeOrd: '000',
      title: `찜한 공고 ${n}`,
      demandAgencyName: '○○광역시 ○○구',
      estimatedPrice: 120000000,
      budgetAmount: null,
      closeAt,
      noticeKind: '등록공고',
      isNegotiation: false,
      watched: true,
    },
    preSpec: null,
    memo: null,
    stage: 'NOTICE',
    gaveUpAt: null,
    closeAt,
    closed: false,
    canceled: false,
    ...overrides,
  }
}

export function watchesBody(items = [], collectedAt = COLLECTED_AT) {
  return { items, page: 1, size: 20, totalCount: items.length, collectedAt }
}

// 조건 GET 6키
export function conditionsBody(overrides = {}) {
  return {
    includeKeywords: [],
    excludeKeywords: [],
    budgetMin: null,
    budgetMax: null,
    categories: [],
    negotiationOnly: false,
    ...overrides,
  }
}

// 세 요청을 기본 성공으로 맞춘다. overrides는 { board, watches, conditions }: 값이면 resolve, Promise면 그대로 돌려준다.
export function mockSummaryApis({ board, watches, conditions } = {}) {
  const asResult = (value) => (value instanceof Promise ? value : Promise.resolve(value))
  vi.mocked(getBoard).mockReset()
  vi.mocked(getWatches).mockReset()
  vi.mocked(getConditions).mockReset()
  vi.mocked(getBoard).mockImplementation(() => asResult(board ?? boardBody()))
  vi.mocked(getWatches).mockImplementation(() => asResult(watches ?? watchesBody()))
  vi.mocked(getConditions).mockImplementation(() => asResult(conditions ?? conditionsBody()))
}

export async function mountSummary() {
  const blank = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: blank },
      { path: '/plans', component: blank },
      { path: '/me/watches', component: blank },
      { path: '/company/conditions', component: blank },
      { path: '/bids/:bidNo', component: blank },
    ],
  })
  router.push('/')
  await router.isReady()
  const wrapper = mount(MyPageSummaryView, { global: { plugins: [router] } })
  await flushPromises()
  return wrapper
}

// 구역 찾기 (data-testid: summary-plan · summary-watches · summary-conditions)
export const section = (wrapper, name) => wrapper.find(`[data-testid="summary-${name}"]`)

export const statusTexts = (wrapper) => wrapper.findAll('[role="status"]').map((e) => e.text())
