import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { h } from 'vue'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { searchBids } from '@/api/bids'
import { getCategories } from '@/api/categories'
import { getPreSpecs } from '@/api/preSpecs'
import ListPagination from '@/components/ListPagination.vue'
import SearchFilterPanel from '@/components/SearchFilterPanel.vue'
import SearchResultBar from '@/components/SearchResultBar.vue'
import SearchTopBar from '@/components/SearchTopBar.vue'
import { loginAs } from '@/components/watch/__tests__/watchTestHelpers'
import { SECTION_COLLECTED_KEY } from '@/utils/sectionShell'
import BidSearchView from '@/views/BidSearchView.vue'

// FR-BID-02.37 「입찰 공고 / 사전규격」 탭 + 사전규격 목록. 기존 BidSearchView 테스트는 그대로 두고 탭 부분만 본다.
// api/bids · categories · preSpecs는 목이다. 호출마다 테스트가 쥔 deferred를 돌려주고 응답 순서는 테스트가 정한다.
vi.mock('@/api/bids')
vi.mock('@/api/categories')
vi.mock('@/api/preSpecs')

const BID_COLLECTED_AT = '2026-12-03T10:00:00+09:00'
const PRE_SPEC_COLLECTED_AT = '2026-12-04T09:00:00+09:00'
const FULL_QUERY =
  'keyword=서버&agency=조달청&minPrice=1000&maxPrice=5000&closeFrom=2026-12-01&closeTo=2026-12-31&includeClosed=true&sort=price&category=SW&negotiation=true&agencyCode=X&page=3'
const COMMON_QUERY =
  'keyword=서버&agency=조달청&minPrice=1000&maxPrice=5000&closeFrom=2026-12-01&closeTo=2026-12-31&includeClosed=true&sort=price'

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

function bid(n) {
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
  }
}

// 07 「사전규격 검색」 한 줄 (8키)
function preSpec(n, overrides = {}) {
  return {
    preSpecNo: `R26BD${String(n).padStart(8, '0')}`,
    title: `테스트 사전규격 ${n}`,
    demandAgencyName: '조달청',
    budgetAmount: 300000000,
    opinionCloseAt: '2026-12-08T18:00:00+09:00',
    registeredAt: '2026-12-01T09:00:00+09:00',
    attachmentUrl: null,
    watched: false,
    ...overrides,
  }
}

const bidBody = (overrides = {}) => ({
  items: [bid(1), bid(2)],
  page: 1,
  size: 8,
  totalCount: 2,
  collectedAt: BID_COLLECTED_AT,
  ...overrides,
})
const preSpecBody = (overrides = {}) => ({
  items: [preSpec(1), preSpec(2)],
  page: 1,
  size: 8,
  totalCount: 2,
  collectedAt: PRE_SPEC_COLLECTED_AT,
  ...overrides,
})

let bidRequests
let preSpecRequests
let reportedCollectedAt
let router
let wrapper

const url = () => decodeURIComponent(router.currentRoute.value.fullPath)
const preSpecParams = () => vi.mocked(getPreSpecs).mock.calls.map(([params]) => params)
// FR-BID-02.39: 목록 요청(size=8)만 센다. 건수 요청(size=1)은 02.39 테스트에서 본다.
const listCalls = (mocked) => mocked.mock.calls.filter(([params]) => params.size !== 1)

// 시작했지만 아직 끝나지 않은 라우터 이동 수. 이동은 몇 틱 뒤에야 끝나므로 이게 0이 될 때까지 기다린다.
let pendingNavigations = 0
async function settle() {
  await flushPromises()
  await vi.waitFor(() => expect(pendingNavigations).toBe(0))
  await flushPromises()
}

async function mountAt(path) {
  wrapper?.unmount()
  const blank = { render: () => null }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: blank },
      { path: '/bids', name: 'bids', component: BidSearchView },
      { path: '/bids/:bidNo', component: blank },
      { path: '/pre-specs/:preSpecNo', component: blank },
    ],
  })
  pendingNavigations = 0
  router.beforeEach(() => {
    pendingNavigations += 1
  })
  router.afterEach(() => {
    pendingNavigations -= 1
  })
  await router.push(path)
  await router.isReady()
  preSpecRequests = []
  wrapper = mount(
    { render: () => h(RouterView) },
    {
      global: {
        plugins: [router],
        provide: { [SECTION_COLLECTED_KEY]: (value) => reportedCollectedAt.push(value) },
      },
    },
  )
  await flushPromises()
}

async function answerBid(index, response = bidBody()) {
  bidRequests[index].resolve(response)
  await flushPromises()
}
async function answerPreSpec(index, response = preSpecBody()) {
  preSpecRequests[index].resolve(response)
  await flushPromises()
}

const tabs = () => wrapper.findAll('[role="tab"]')
// 탭 글자는 「이름」 또는 지금 탭의 「이름1,284」 (건수 span 포함)
const tabText = (t) => t.text().replace(/[\d,]+$/, '')
const tabByName = (name) => tabs().find((t) => tabText(t) === name)
const selectedTab = () => tabText(tabs().filter((t) => t.attributes('aria-selected') === 'true')[0])
const tabTexts = () => tabs().map((t) => t.text())
async function clickTab(name) {
  await tabByName(name).trigger('click')
  await settle()
}
async function raise(Component, event, ...args) {
  wrapper.findComponent(Component).vm.$emit(event, ...args)
  await settle()
}
const buttonByText = (text) => wrapper.findAll('button').find((b) => b.text() === text)

beforeEach(() => {
  bidRequests = []
  preSpecRequests = []
  reportedCollectedAt = []
  vi.mocked(getCategories).mockReset()
  vi.mocked(getCategories).mockImplementation(() => new Promise(() => {}))
  vi.mocked(searchBids).mockReset()
  // FR-BID-02.39: 다른 탭 건수 요청(size=1)은 이 파일에서 응답하지 않는다
  vi.mocked(searchBids).mockImplementation((params) => {
    if (params.size === 1) return new Promise(() => {})
    const pending = deferred()
    bidRequests.push(pending)
    return pending.promise
  })
  vi.mocked(getPreSpecs).mockReset()
  vi.mocked(getPreSpecs).mockImplementation((params) => {
    if (params.size === 1) return new Promise(() => {})
    const pending = deferred()
    preSpecRequests.push(pending)
    return pending.promise
  })
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('FR-BID-02.37 탭 판정 · 이동 (체크리스트 1~4)', () => {
  it('tab이 없거나 foo·PRESPEC·빈 값이면 「입찰 공고」가 선택되고 사전규격을 부르지 않으며 주소를 고치지 않는다', async () => {
    const seen = []
    for (const query of ['', '?tab=foo', '?tab=PRESPEC', '?tab=']) {
      await mountAt(`/bids${query}`)
      seen.push([query, selectedTab(), url()])
    }
    expect(seen).toEqual(
      ['', '?tab=foo', '?tab=PRESPEC', '?tab='].map((q) => [q, '입찰 공고', `/bids${q}`]),
    )
    expect(listCalls(getPreSpecs)).toHaveLength(0)
  })

  it('?tab=prespec이면 「사전규격」이 선택된다. 탭을 누르면 push하고 지금 탭을 다시 누르면 push하지 않는다', async () => {
    await mountAt('/bids?tab=prespec')
    expect(selectedTab()).toBe('사전규격')
    const push = vi.spyOn(router, 'push')

    await clickTab('사전규격')
    expect(push).not.toHaveBeenCalled()

    await clickTab('입찰 공고')
    expect(push).toHaveBeenCalledTimes(1)
    expect(url()).toBe('/bids')
    expect(selectedTab()).toBe('입찰 공고')
  })

  it('탭을 바꾸면 공통 조건만 남기고 분류·협상·기관 코드·쪽을 지운다. 되돌아오면 tab 키만 없다', async () => {
    await mountAt(`/bids?${FULL_QUERY}`)
    await clickTab('사전규격')
    expect(url()).toBe(`/bids?tab=prespec&${COMMON_QUERY}`)

    await clickTab('입찰 공고')
    expect(url()).toBe(`/bids?${COMMON_QUERY}`)
    expect(router.currentRoute.value.query).not.toHaveProperty('tab')
  })
})

describe('FR-BID-02.37 사전규격 탭에서 주소를 바꾸는 경로 (체크리스트 5)', () => {
  it('정렬·쪽·검색어·패널 적용·결과의 필터 초기화 모두 tab=prespec을 남기고 분류·협상·기관 코드를 지운다', async () => {
    await mountAt('/bids?tab=prespec')
    await raise(SearchResultBar, 'update:sort', 'closeAt')
    expect(url()).toBe('/bids?tab=prespec&sort=closeAt')

    await answerPreSpec(preSpecRequests.length - 1, preSpecBody({ totalCount: 40 }))
    await raise(ListPagination, 'update:page', 2)
    expect(url()).toBe('/bids?tab=prespec&sort=closeAt&page=2')

    await raise(SearchFilterPanel, 'apply', { agency: '조달청', category: 'SW', negotiation: true })
    expect(url()).toBe('/bids?tab=prespec&agency=조달청&sort=closeAt')

    await mountAt('/bids?tab=prespec&category=SW')
    await raise(SearchTopBar, 'update:keyword', '서버')
    expect(url()).toBe('/bids?tab=prespec&keyword=서버')
  })
})

describe('FR-BID-02.37 요청 · 이전 탭 응답 · 기준 시각 (체크리스트 6~8, 11)', () => {
  it('getPreSpecs를 공통 조건 + page + size=8로 한 번만 부르고 분류 건수·공고 검색은 부르지 않는다. 로그인 상태가 바뀌면 이 목록만 다시 받는다', async () => {
    await mountAt(`/bids?tab=prespec&${FULL_QUERY.replace('&page=3', '')}`)
    expect(preSpecParams()).toEqual([
      {
        keyword: '서버',
        agency: '조달청',
        minPrice: 1000,
        maxPrice: 5000,
        closeFrom: '2026-12-01',
        closeTo: '2026-12-31',
        includeClosed: true,
        sort: 'price',
        page: 1,
        size: 8,
      },
    ])
    expect(getCategories).not.toHaveBeenCalled()
    expect(listCalls(searchBids)).toHaveLength(0)

    loginAs()
    await flushPromises()
    expect(getPreSpecs).toHaveBeenCalledTimes(2)
    expect(listCalls(searchBids)).toHaveLength(0)
  })

  it('입찰 공고 응답 전에 사전규격 탭으로 가면 늦은 공고 응답·기준 시각은 나오지 않고 응답 전에는 로딩이다. 반대 방향도 같다', async () => {
    await mountAt('/bids')
    await clickTab('사전규격')
    expect(wrapper.text()).toContain('사전규격을 불러오는 중입니다')
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격']) // 응답 전에는 이름만

    await answerBid(0)
    expect(wrapper.text()).not.toContain('테스트 공고 1')
    expect(wrapper.text()).toContain('사전규격을 불러오는 중입니다')
    expect(reportedCollectedAt).toEqual([])

    expect(tabTexts()).toEqual(['입찰 공고', '사전규격']) // 늦은 공고 응답의 건수는 안 붙는다

    await answerPreSpec(0, preSpecBody({ totalCount: 1284 }))
    expect(wrapper.text()).toContain('테스트 사전규격 1')
    expect(reportedCollectedAt).toEqual([PRE_SPEC_COLLECTED_AT])
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격1,284']) // 지금 탭에만 건수

    await clickTab('입찰 공고')
    expect(wrapper.text()).not.toContain('테스트 사전규격 1')
    expect(wrapper.text()).toContain('공고를 불러오는 중입니다')
    expect(reportedCollectedAt).toEqual([PRE_SPEC_COLLECTED_AT])
    // FR-BID-01.68(지은 댓글 91): 탭을 옮겨도 알고 있던 숫자는 남는다
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격1,284'])
    await answerBid(bidRequests.length - 1)
    expect(wrapper.text()).toContain('테스트 공고 1')
    expect(tabTexts()).toEqual(['입찰 공고2', '사전규격1,284'])
    expect(reportedCollectedAt).toEqual([PRE_SPEC_COLLECTED_AT, BID_COLLECTED_AT])
  })
})

describe('FR-BID-02.37 목록 · 상태 (체크리스트 9~10)', () => {
  it('한 줄은 PreSpecRow이고 링크는 /pre-specs/{번호}, 「n개 일치」는 없고 하트는 watched만 보인다. 탭 줄에 탭과 정렬이 함께 있고 「검색 결과 n건」은 없다. 쪽 줄도 없다', async () => {
    await mountAt('/bids?tab=prespec')
    await answerPreSpec(
      0,
      preSpecBody({ items: [preSpec(1, { watched: true }), preSpec(2)], totalCount: 2 }),
    )

    const links = wrapper.findAll('a[href^="/pre-specs/"]')
    expect(links.map((a) => a.attributes('href'))).toEqual([
      '/pre-specs/R26BD00000001',
      '/pre-specs/R26BD00000002',
    ])
    expect(wrapper.text()).not.toContain('개 일치')
    expect(wrapper.findAll('[aria-label="찜 해제"]')).toHaveLength(1)
    expect(wrapper.findAll('[aria-label="찜하기"]')).toHaveLength(1)
    expect(wrapper.text()).not.toMatch(/검색 결과 [\d,]+건/)
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격2'])
    const tabbar = wrapper.find('.bid-search__tabbar')
    expect(tabbar.find('.v-tabs').exists()).toBe(true)
    expect(tabbar.findComponent(SearchResultBar).exists()).toBe(true)
    expect(wrapper.find('.list-pagination').exists()).toBe(false) // 총 쪽수 1 이하
  })

  it('빈 목록·쪽 초과·오류와 「다시 시도」·「필터 초기화」 문구와 동작이 사전규격용이다', async () => {
    await mountAt('/bids?tab=prespec&category=SW')
    await answerPreSpec(0, preSpecBody({ items: [], totalCount: 0 }))
    expect(wrapper.text()).toContain('조건에 맞는 사전규격이 없습니다')
    expect(buttonByText('필터 초기화')).toBeUndefined() // 분류는 필터 있음 판정에서 뺀다

    await mountAt('/bids?tab=prespec&agency=조달청&page=9')
    await answerPreSpec(0, preSpecBody({ items: [], page: 9, totalCount: 20 }))
    expect(wrapper.text()).toContain('이 쪽에는 사전규격이 없습니다')
    expect(wrapper.find('.list-pagination').exists()).toBe(false)

    await mountAt('/bids?tab=prespec&agency=조달청')
    preSpecRequests[0].reject(new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }))
    await flushPromises()
    expect(wrapper.text()).toContain('사전규격을 불러오지 못했습니다')
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격']) // 오류이면 이름만
    await buttonByText('다시 시도').trigger('click')
    await flushPromises()
    expect(preSpecRequests).toHaveLength(2)
    await answerPreSpec(1, preSpecBody({ items: [], totalCount: 0 }))
    await buttonByText('필터 초기화').trigger('click')
    await settle()
    expect(url()).toBe('/bids?tab=prespec')
  })
})
