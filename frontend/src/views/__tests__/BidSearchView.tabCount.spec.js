import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { h } from 'vue'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { searchBids } from '@/api/bids'
import { getCategories } from '@/api/categories'
import { getPreSpecs } from '@/api/preSpecs'
import SearchFilterPanel from '@/components/SearchFilterPanel.vue'
import SearchResultBar from '@/components/SearchResultBar.vue'
import SearchTopBar from '@/components/SearchTopBar.vue'
import { loginAs } from '@/components/watch/__tests__/watchTestHelpers'
import { SECTION_COLLECTED_KEY } from '@/utils/sectionShell'
import BidSearchView from '@/views/BidSearchView.vue'

// FR-BID-02.39 다른 탭 건수 「입찰 공고 n」「사전규격 n」. 지금 탭 건수(02.37)는 BidSearchView.preSpecTab.spec.js가 본다.
// 목록 요청(size=8)은 응답하지 않고, 건수 요청(size=1)만 모아 응답 순서를 테스트가 정한다.
vi.mock('@/api/bids')
vi.mock('@/api/categories')
vi.mock('@/api/preSpecs')

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

const countBody = (totalCount) => ({
  items: [],
  page: 1,
  size: 1,
  totalCount,
  collectedAt: '2026-12-04T09:00:00+09:00',
})

let bidCounts // searchBids 건수 요청 (size=1)의 deferred
let preSpecCounts // getPreSpecs 건수 요청 (size=1)의 deferred
let router
let wrapper

const countParams = (mocked) =>
  mocked.mock.calls.map(([params]) => params).filter((params) => params.size === 1)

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
  wrapper = mount(
    { render: () => h(RouterView) },
    {
      global: {
        plugins: [router],
        provide: { [SECTION_COLLECTED_KEY]: () => {} },
      },
    },
  )
  await flushPromises()
}

async function go(path) {
  await router.push(path)
  await settle()
}

const tabs = () => wrapper.findAll('[role="tab"]')
const tabTexts = () => tabs().map((t) => t.text())
async function clickTab(name) {
  await tabs()
    .find((t) => t.text().startsWith(name))
    .trigger('click')
  await settle()
}
async function raise(Component, event, ...args) {
  wrapper.findComponent(Component).vm.$emit(event, ...args)
  await settle()
}
async function answer(list, index, totalCount) {
  list[index].resolve(countBody(totalCount))
  await flushPromises()
}

beforeEach(() => {
  bidCounts = []
  preSpecCounts = []
  vi.mocked(getCategories).mockReset()
  vi.mocked(getCategories).mockImplementation(() => new Promise(() => {}))
  vi.mocked(searchBids).mockReset()
  vi.mocked(searchBids).mockImplementation((params) => {
    if (params.size !== 1) return new Promise(() => {})
    const pending = deferred()
    bidCounts.push(pending)
    return pending.promise
  })
  vi.mocked(getPreSpecs).mockReset()
  vi.mocked(getPreSpecs).mockImplementation((params) => {
    if (params.size !== 1) return new Promise(() => {})
    const pending = deferred()
    preSpecCounts.push(pending)
    return pending.promise
  })
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('FR-BID-02.39 다른 탭 건수', () => {
  it('입찰 공고 탭이면 사전규격 건수를 공통 조건 + page=1·size=1로 한 번 부르고, 사전규격으로 가면 입찰 공고 건수를 분류 없이 부른다', async () => {
    await mountAt('/bids?category=SW&keyword=서버')
    expect(countParams(getPreSpecs)).toStrictEqual([{ keyword: '서버', page: 1, size: 1 }])
    expect(countParams(searchBids)).toStrictEqual([])

    await clickTab('사전규격')
    expect(countParams(searchBids)).toStrictEqual([{ keyword: '서버', page: 1, size: 1 }])
  })

  it('sort·negotiation·agencyCode가 주소에 있어도 건수 요청에는 공통 조건만 담는다', async () => {
    await mountAt('/bids?sort=closeAt&keyword=서버&negotiation=true&agencyCode=X&minPrice=1000')
    expect(countParams(getPreSpecs)).toStrictEqual([
      { keyword: '서버', minPrice: 1000, page: 1, size: 1 },
    ])
  })

  it('받은 다른 탭 건수를 탭 글자에 쉼표와 함께 붙인다', async () => {
    await mountAt('/bids')
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격'])
    await answer(preSpecCounts, 0, 1284)
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격1,284'])
    expect(tabs()[1].find('span.bid-search__count').text()).toBe('1,284')
  })

  it('정렬·쪽을 바꾸거나 분류만 바꾸거나 로그인 상태가 바뀌어도 건수를 다시 부르지 않고 건수를 남긴다', async () => {
    await mountAt('/bids?category=SW&keyword=서버')
    await answer(preSpecCounts, 0, 7)

    await raise(SearchResultBar, 'update:sort', 'closeAt')
    await go('/bids?category=SW&keyword=서버&sort=closeAt&page=2')
    await raise(SearchFilterPanel, 'apply', { category: 'HW' })
    expect(router.currentRoute.value.query.category).toBe('HW')
    loginAs()
    await flushPromises()

    expect(getPreSpecs.mock.calls.filter(([p]) => p.size === 1)).toHaveLength(1)
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격7'])
  })

  it('검색어나 수요기관을 바꾸면 새로 부르고, 응답 전에는 앞 건수를 두었다가 새 값으로 바꾼다', async () => {
    await mountAt('/bids?keyword=서버')
    await answer(preSpecCounts, 0, 7)
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격7'])

    await raise(SearchTopBar, 'update:keyword', '장비')
    expect(countParams(getPreSpecs)).toHaveLength(2)
    expect(countParams(getPreSpecs)[1]).toStrictEqual({ keyword: '장비', page: 1, size: 1 })
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격7'])
    await answer(preSpecCounts, 1, 3)
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격3'])

    await raise(SearchFilterPanel, 'apply', { agency: '조달청' })
    expect(countParams(getPreSpecs)).toHaveLength(3)
    expect(countParams(getPreSpecs)[2]).toStrictEqual({
      keyword: '장비',
      agency: '조달청',
      page: 1,
      size: 1,
    })
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격3'])
  })

  it('응답 전과 실패(reject)이면 이름만 보인다', async () => {
    await mountAt('/bids')
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격'])
    preSpecCounts[0].reject(new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }))
    await flushPromises()
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격'])
  })

  it('검색어를 두 번 연달아 바꾸면 첫 건수 응답이 늦게 와도 반영하지 않는다', async () => {
    await mountAt('/bids?keyword=서버')
    await raise(SearchTopBar, 'update:keyword', '장비')
    await raise(SearchTopBar, 'update:keyword', '차량')
    expect(preSpecCounts).toHaveLength(3)

    await answer(preSpecCounts, 2, 5)
    await answer(preSpecCounts, 0, 99)
    await answer(preSpecCounts, 1, 88)
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격5'])
  })

  it('탭을 바꾼 뒤에는 이전 탭 기준 건수 응답이 와도 반영하지 않는다', async () => {
    await mountAt('/bids')
    await clickTab('사전규격')
    expect(bidCounts).toHaveLength(1)

    await answer(preSpecCounts, 0, 99) // 입찰 공고 탭일 때 부른 사전규격 건수 (이제 지금 탭)
    expect(tabTexts()).toEqual(['입찰 공고', '사전규격'])

    await answer(bidCounts, 0, 12)
    expect(tabTexts()).toEqual(['입찰 공고12', '사전규격'])
  })
})

// FR-BID-01.68 1~3 (지은 댓글 91) · FR-BID-01.74: 탭 · 정렬 · 쪽 · 검색어 · 필터를 바꿔도 알고 있던 숫자를 두고, 실패하면 비운다.
// 이 묶음은 목록 요청(size=8)의 응답 순서도 테스트가 정한다.
describe('FR-BID-01.68 탭 숫자 유지', () => {
  let bidLists
  let preSpecLists

  const collect = (lists, counts) => (params) => {
    const pending = deferred()
    ;(params.size === 1 ? counts : lists).push(pending)
    return pending.promise
  }

  beforeEach(() => {
    bidLists = []
    preSpecLists = []
    vi.mocked(searchBids).mockImplementation(collect(bidLists, bidCounts))
    vi.mocked(getPreSpecs).mockImplementation(collect(preSpecLists, preSpecCounts))
  })

  // 「입찰 공고 100」(목록) · 「사전규격 7」(건수)을 받은 상태로 연다
  async function openWithCounts(path = '/bids') {
    await mountAt(path)
    await answer(bidLists, 0, 100)
    await answer(preSpecCounts, 0, 7)
    expect(tabTexts()).toEqual(['입찰 공고100', '사전규격7'])
  }

  it('탭을 옮긴 직후에는 두 숫자를 그대로 두고, 새 숫자가 오면 바꾼다', async () => {
    await openWithCounts()

    await clickTab('사전규격')
    expect(tabTexts()).toEqual(['입찰 공고100', '사전규격7'])
    await answer(preSpecLists, 0, 9)
    await answer(bidCounts, 0, 101)
    expect(tabTexts()).toEqual(['입찰 공고101', '사전규격9'])

    // 전에 본 목록의 낡은 건수(100)로 되돌아가지 않는다
    await clickTab('입찰 공고')
    expect(tabTexts()).toEqual(['입찰 공고101', '사전규격9'])
    await answer(bidLists, 1, 102)
    await answer(preSpecCounts, 1, 10)
    expect(tabTexts()).toEqual(['입찰 공고102', '사전규격10'])
  })

  it('정렬 · 쪽을 바꾼 직후에도 두 숫자를 비우지 않는다', async () => {
    await openWithCounts()

    await raise(SearchResultBar, 'update:sort', 'closeAt')
    expect(tabTexts()).toEqual(['입찰 공고100', '사전규격7'])
    await go('/bids?sort=closeAt&page=2')
    expect(tabTexts()).toEqual(['입찰 공고100', '사전규격7'])
    await answer(bidLists, 2, 103)
    expect(tabTexts()).toEqual(['입찰 공고103', '사전규격7'])
  })

  it('검색어나 분류를 바꿔도, 뒤로 가기로 분류가 되살아나도 응답 전에는 두 숫자를 둔다', async () => {
    await openWithCounts()

    await raise(SearchFilterPanel, 'apply', { category: 'HW' })
    expect(tabTexts()).toEqual(['입찰 공고100', '사전규격7'])
    await answer(bidLists, 1, 40)
    expect(tabTexts()).toEqual(['입찰 공고40', '사전규격7'])

    // 탭을 누르면 분류가 빠진 건수로 바뀌고, 뒤로 가기로 분류가 되살아나면 목록이 올 때까지 그 숫자를 둔다
    await clickTab('사전규격')
    expect(tabTexts()).toEqual(['입찰 공고40', '사전규격7'])
    await answer(bidCounts, 0, 500)
    expect(tabTexts()).toEqual(['입찰 공고500', '사전규격7'])
    router.back()
    await vi.waitFor(() => expect(router.currentRoute.value.query.category).toBe('HW'))
    await settle()
    expect(tabTexts()).toEqual(['입찰 공고500', '사전규격7'])

    await raise(SearchTopBar, 'update:keyword', '장비')
    expect(tabTexts()).toEqual(['입찰 공고500', '사전규격7'])
  })

  it('검색어를 바꾸면 응답 전에는 두 숫자를 두고, 온 순서대로 그 탭만 새 값으로 바꾼다', async () => {
    await openWithCounts()

    await raise(SearchTopBar, 'update:keyword', '장비')
    expect(tabTexts()).toEqual(['입찰 공고100', '사전규격7'])
    await answer(preSpecCounts, 1, 3)
    expect(tabTexts()).toEqual(['입찰 공고100', '사전규격3'])
    await answer(bidLists, 1, 40)
    expect(tabTexts()).toEqual(['입찰 공고40', '사전규격3'])
  })

  it.each([
    ['지금 탭', () => bidLists[1], ['입찰 공고', '사전규격7']],
    ['다른 탭', () => preSpecCounts[1], ['입찰 공고100', '사전규격']],
  ])('검색 뒤 %s 요청이 실패하면 그 탭만 이름만 보인다', async (_, request, expected) => {
    await openWithCounts()
    await raise(SearchTopBar, 'update:keyword', '장비')

    request().reject(new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }))
    await flushPromises()
    expect(tabTexts()).toEqual(expected)
  })

  it.each([
    ['지금 탭', () => preSpecLists[0], ['입찰 공고100', '사전규격']],
    ['다른 탭', () => bidCounts[0], ['입찰 공고', '사전규격7']],
  ])('탭을 옮긴 뒤 %s 요청이 실패하면 그 탭만 이름만 보인다', async (_, request, expected) => {
    await openWithCounts()
    await clickTab('사전규격')

    request().reject(new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }))
    await flushPromises()
    expect(tabTexts()).toEqual(expected)
  })
})
