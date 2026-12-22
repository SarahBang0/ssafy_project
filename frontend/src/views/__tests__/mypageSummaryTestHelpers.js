// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getBoard } from '@/api/plans'
import { getConditions } from '@/api/companies'
import { getRecentBids } from '@/api/recentBids'
import { getRecommendedBids, getRecommendedPreSpecs } from '@/api/recommended'
import { getWatches } from '@/api/watches'
import { useAuthStore } from '@/stores/auth'
import MyPageSummaryView from '@/views/MyPageSummaryView.vue'
import { SECTION_COLLECTED_KEY } from '@/utils/sectionShell'

// FR-MYPAGE-01.2·01.3 입찰 관리 요약 화면 테스트가 같이 쓰는 도우미 (spec 파일이 아니라 모으지 않는다).
// 쓰는 spec 파일은 '@/api/plans'·'@/api/companies'·'@/api/watches'를 vi.mock으로 막아 둔다 (getBoard·getConditions·getWatches).
// '@/api/recommended'(FR-MYPAGE-01.3의 두 박스)는 이 도우미가 vi.mock으로 막는다: 01.2 spec이 따로 막지 않아도 실제 요청이 나가지 않는다.
vi.mock('@/api/recommended', () => ({
  getRecommendedBids: vi.fn(),
  getRecommendedPreSpecs: vi.fn(),
}))

// '@/api/recentBids'(FR-BID-08.4 「최근 본 공고」)도 같은 방식으로 막는다.
vi.mock('@/api/recentBids', () => ({ getRecentBids: vi.fn() }))

export const recentBidsMock = vi.mocked(getRecentBids)

// 두 박스 요청의 mock (spec이 '@/api/recommended'를 직접 import하면 이 도우미의 vi.mock보다 먼저 불려 막히지 않는다. 여기서 받아 쓴다)
export const recommendedMocks = {
  bids: vi.mocked(getRecommendedBids),
  preSpecs: vi.mocked(getRecommendedPreSpecs),
}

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
    fromPreSpec: false,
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

// 07 PreSpecSummary (필요한 키만). 제목 「사전규격 n」으로 줄을 구분한다.
export function preSpecItem(n, overrides = {}) {
  return {
    preSpecNo: `R26BD${String(n).padStart(8, '0')}`,
    title: `사전규격 ${n}`,
    demandAgencyName: '○○부',
    budgetAmount: 1200000000,
    opinionCloseAt: '2026-12-07T18:00:00+09:00',
    registeredAt: '2026-12-01T09:00:00+09:00',
    attachmentUrl: null,
    watched: false,
    ...overrides,
  }
}

export function preSpecsBody(items = [], collectedAt = null) {
  return { items, page: 1, size: 3, totalCount: items.length, collectedAt }
}

// 07 맞춤 공고 항목 (필요한 키만). 기본 마감은 12/04 17:00(D-1)이라 D-3 이내다. 제목 「맞춤 공고 n」.
export function recommendedBidItem(n, overrides = {}) {
  return {
    bidNoticeNo: `R26BK${String(n).padStart(8, '0')}`,
    bidNoticeOrd: '000',
    title: `맞춤 공고 ${n}`,
    demandAgencyName: '○○광역시 ○○구',
    estimatedPrice: 120000000,
    budgetAmount: null,
    closeAt: '2026-12-04T17:00:00+09:00',
    noticeKind: '등록공고',
    isNegotiation: false,
    watched: false,
    score: 2,
    ...overrides,
  }
}

export function recommendedBidsBody(items = [], collectedAt = null) {
  return { items, page: 1, size: 3, totalCount: items.length, collectedAt }
}

// GET /api/members/me/recent-bids 항목. 제목 「최근 본 공고 n」.
export function recentBidItem(n, overrides = {}) {
  const { bid, closed, canceled } = watchItem(n)
  return {
    bid: { ...bid, title: `최근 본 공고 ${n}`, watched: false },
    closed,
    canceled,
    ...overrides,
  }
}

export const recentBidsBody = (items = [], collectedAt = null) => ({ items, collectedAt })

// 여섯 요청을 기본 성공으로 맞춘다. overrides는 { board, watches, conditions, preSpecs, deadlines, recentBids }: 값이면 resolve, Promise면 그대로 돌려준다.
// 최근 본 공고의 기본 응답은 빈 목록이다. 두 박스의 기본 응답은 줄이 하나 있고 collectedAt이 null이다 (01.2 spec의 「○시 기준」·「불러오는 중」 기대에 끼어들지 않는다).
export function mockSummaryApis({
  board,
  watches,
  conditions,
  preSpecs,
  deadlines,
  recentBids,
} = {}) {
  const asResult = (value) => (value instanceof Promise ? value : Promise.resolve(value))
  vi.mocked(getBoard).mockReset()
  vi.mocked(getWatches).mockReset()
  vi.mocked(getConditions).mockReset()
  vi.mocked(getRecommendedPreSpecs).mockReset()
  vi.mocked(getRecommendedBids).mockReset()
  vi.mocked(getRecentBids).mockReset()
  vi.mocked(getBoard).mockImplementation(() => asResult(board ?? boardBody()))
  vi.mocked(getWatches).mockImplementation(() => asResult(watches ?? watchesBody()))
  vi.mocked(getConditions).mockImplementation(() => asResult(conditions ?? conditionsBody()))
  vi.mocked(getRecommendedPreSpecs).mockImplementation(() =>
    asResult(preSpecs ?? preSpecsBody([preSpecItem(1)])),
  )
  vi.mocked(getRecommendedBids).mockImplementation(() =>
    asResult(deadlines ?? recommendedBidsBody([recommendedBidItem(1)])),
  )
  vi.mocked(getRecentBids).mockImplementation(() => asResult(recentBids ?? recentBidsBody()))
}

// 대표(OWNER)로 본 화면: 맞춤 조건 줄의 「조건 바꾸기」·「조건 정하기」 버튼은 대표에게만 있다 (MATCH 정한 것 42번). 로그인 토큰은 두지 않는다.
export function setOwner() {
  useAuthStore().setMember({
    id: 1,
    name: '홍길동',
    email: 'a@b.com',
    role: 'OWNER',
    companyId: 10,
    companyName: '테스트(주)',
  })
}

// 화면이 묶음 틀(SectionShell)로 넘긴 기준 시각들 (FR-MYPAGE-01.11: 제목 옆 알약 대신 LNB 상자). mountSummary마다 비운다.
let reported = []
export const reportedCollectedAt = () => reported

// attach: true면 문서에 붙여 그린다 (박스 폼의 입력·포커스를 쓰는 테스트)
export async function mountSummary({ attach = false } = {}) {
  reported = []
  const blank = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: blank },
      { path: '/plans', component: blank },
      { path: '/me/watches', component: blank },
      { path: '/company/conditions', component: blank },
      { path: '/bids/:bidNo', component: blank },
      { path: '/recommended', component: blank },
      { path: '/recommended/pre-specs', component: blank },
    ],
  })
  router.push('/')
  await router.isReady()
  const wrapper = mount(MyPageSummaryView, {
    attachTo: attach ? document.body : undefined,
    global: {
      plugins: [router],
      provide: { [SECTION_COLLECTED_KEY]: (value) => reported.push(value) },
    },
  })
  await flushPromises()
  return wrapper
}

// 구역 찾기 (data-testid: summary-plan · summary-watches · summary-conditions · summary-pre-specs · summary-deadlines · summary-recent-bids)
export const section = (wrapper, name) => wrapper.find(`[data-testid="summary-${name}"]`)

// 글자가 빈 role=status는 뺀다: 맞춤 조건 줄(ConditionsBar)의 「조건을 저장했습니다」 자리는 읽기 프로그램이 알리려고 늘 비워 둔 채 있다 (FR-MATCH-01.25)
export const statusTexts = (wrapper) =>
  wrapper
    .findAll('[role="status"]')
    .map((e) => e.text())
    .filter((text) => text !== '')
