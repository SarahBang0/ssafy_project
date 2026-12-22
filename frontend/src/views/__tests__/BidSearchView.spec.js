// FR-USER-02.11 (디자인 시안 v2): 빈 · 오류 안내 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { h } from 'vue'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { searchBids } from '@/api/bids'
import { getCategories } from '@/api/categories'
import BidRow from '@/components/BidRow.vue'
import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import ListPagination from '@/components/ListPagination.vue'
import SearchFilterPanel from '@/components/SearchFilterPanel.vue'
import SearchResultBar from '@/components/SearchResultBar.vue'
import SearchResultList from '@/components/SearchResultList.vue'
import SearchTopBar from '@/components/SearchTopBar.vue'
import realRouter from '@/router'
import BidSearchView from '@/views/BidSearchView.vue'
import { toCategoryItems } from '@/utils/categoryItems'
import { SECTION_COLLECTED_KEY } from '@/utils/sectionShell'

// FR-BID-02.17 `/bids` 화면 조립: 라우트·주소↔화면·뒤로 가기·패널 맞춤.
// 02.10 searchBids는 목으로 바꾼다. 호출마다 테스트가 쥔 deferred promise를 돌려주고 응답 순서는 테스트가 정한다.
// 자식 이벤트는 findComponent(...).vm.$emit(...)로 올리고, 화면 값(검색창·탭·패널 칸·글자)은 DOM으로 본다.

vi.mock('@/api/bids')
// 02.21: 분류 목록 API도 목으로 바꾼다 (실제 http를 부르지 않게). 기본은 끝나지 않는 Promise라 선택지는 비어 있고,
// 02.21 테스트가 필요할 때 응답을 바꿔 준다. (옛 화면은 응답 객체를 그대로 선택지로 넘기므로 기본을 객체로 두면 기존 테스트가 깨진다.)
vi.mock('@/api/categories')

const COLLECTED_AT = '2026-12-03T10:00:00+09:00'

// resolve/reject를 밖에서 부르는 Promise (응답 순서 제어)
function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

// 07 BidSummary 모양. 공고명으로 BidRow가 그린 줄을 센다.
// FR-BID-02.22(12/08)에서 고친 것 (구조 · 문구만, 부른 값 · 주소 · 이벤트 기대값은 그대로):
// 카드 BidCard → 줄 BidRow, 정렬 탭 → 고르기(선택된 글자 「최신순」), 제목 「공고 검색」 → 「전체 공고」, 빈 · 쪽 초과 문구는 하십시오체.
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

// 07 「공고 검색」 응답
function body(overrides = {}) {
  return {
    items: [bid(1), bid(2)],
    page: 1,
    size: 20,
    totalCount: 2,
    collectedAt: COLLECTED_AT,
    ...overrides,
  }
}

// 02.10 호출마다 하나씩 쌓이는 deferred (호출 순서대로)
let reportedCollectedAt = []
let requests
let router
let wrapper

const calls = () => vi.mocked(searchBids).mock.calls.map(([params]) => params)
// 한글이 퍼센트 인코딩되지 않은 주소 글자
const url = () => decodeURIComponent(router.currentRoute.value.fullPath)

// 시작했지만 아직 끝나지 않은 라우터 이동 수. 이동은 몇 틱 뒤에야 끝나므로 이게 0이 될 때까지 기다린다.
let pendingNavigations = 0

function createTestRouter() {
  const blank = { render: () => null }
  const testRouter = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: blank },
      { path: '/bids', name: 'bids', component: BidSearchView },
      { path: '/bids/:bidNo', component: blank },
    ],
  })
  pendingNavigations = 0
  testRouter.beforeEach(() => {
    pendingNavigations += 1
  })
  testRouter.afterEach(() => {
    pendingNavigations -= 1
  })
  return testRouter
}

// 시작된 라우터 이동이 끝나고 그 뒤 화면 갱신까지 기다린다
async function settle() {
  await flushPromises()
  await vi.waitFor(() => expect(pendingNavigations).toBe(0))
  await flushPromises()
}

async function mountAt(path, usedRouter = createTestRouter()) {
  router = usedRouter
  await router.push(path)
  await router.isReady()
  // 묶음 틀(SectionShell)이 받는 기준 시각 (FR-MYPAGE-01.11: 제목 옆 알약 대신 LNB 상자에 보인다)
  wrapper = mount(
    { render: () => h(RouterView) },
    {
      global: {
        plugins: [router],
        provide: { [SECTION_COLLECTED_KEY]: (value) => reportedCollectedAt.push(value) },
      },
    },
  )
  await settle()
}

beforeEach(() => {
  requests = []
  reportedCollectedAt = []
  vi.mocked(getCategories).mockReset()
  vi.mocked(getCategories).mockImplementation(() => new Promise(() => {}))
  vi.mocked(searchBids).mockReset()
  vi.mocked(searchBids).mockImplementation(() => {
    const pending = deferred()
    requests.push(pending)
    return pending.promise
  })
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

// index번째 호출에 응답한다. 호출이 없으면 (기능 미구현) 여기서 실패한다.
async function answer(index, response = body()) {
  expect(requests.length, `${index + 1}번째 searchBids 호출이 있어야 한다`).toBeGreaterThan(index)
  requests[index].resolve(response)
  await settle()
}

async function fail(index, error) {
  expect(requests.length, `${index + 1}번째 searchBids 호출이 있어야 한다`).toBeGreaterThan(index)
  requests[index].reject(error)
  await settle()
}

// 자식 컴포넌트가 화면에 있어야 한다
function child(Component) {
  const found = wrapper.findComponent(Component)
  expect(found.exists(), `${Component.__name}이(가) 화면에 있어야 한다`).toBe(true)
  return found
}

async function raise(Component, event, ...args) {
  child(Component).vm.$emit(event, ...args)
  await settle()
}

async function navigate(move) {
  const before = router.currentRoute.value.fullPath
  move()
  await vi.waitFor(() => expect(router.currentRoute.value.fullPath).not.toBe(before))
  await settle()
}
const goBack = () => navigate(() => router.back())
const goForward = () => navigate(() => router.forward())

const searchInput = () => wrapper.find('input[aria-label="공고명 검색"]')
const agencyInput = () => wrapper.find('input#filter-agency')
const buttonByText = (text) => wrapper.findAll('button').find((b) => b.text() === text)

async function clickButton(text) {
  const button = buttonByText(text)
  expect(button, `「${text}」 버튼이 있어야 한다`).toBeDefined()
  await button.trigger('click')
  await settle()
}
const hasPagination = () => wrapper.find('.list-pagination').exists()

// 정렬 고르기(UiSelect, FR-BID-01.39)에서 선택된 선택지 글자 (옛 이름은 selectedTabs 그대로 둔다)
function selectedTabs() {
  return [wrapper.find('.ui-select__field').text()]
}

const applyOf = (filter) => ({ negotiation: false, includeClosed: false, ...filter })

// FR-BID-02.25: 목록 한 쪽 8개로 고정해 요청에 size=8이 붙는다 (12/09 예진 지시 13-2)
describe('BidSearchView (FR-BID-02.17)', () => {
  describe('진입·주소 읽기', () => {
    it('[1] /bids?keyword=시스템이면 keyword·sort·page로 한 번 부르고 주소는 그대로다', async () => {
      await mountAt('/bids?keyword=시스템')

      expect(searchBids).toHaveBeenCalledTimes(1)
      expect(searchBids).toHaveBeenCalledWith({
        keyword: '시스템',
        sort: 'latest',
        page: 1,
        size: 8,
      })
      expect(url()).toBe('/bids?keyword=시스템')
    })

    it('[1] /bids?keyword=시스템이면 검색창 칸에 「시스템」이 들어 있다', async () => {
      await mountAt('/bids?keyword=시스템')

      expect(searchInput().exists()).toBe(true)
      expect(searchInput().element.value).toBe('시스템')
    })

    it('[2] /bids?page=0&sort=foo는 page 1·sort latest로 부르고 주소는 고쳐 쓰지 않는다', async () => {
      await mountAt('/bids?page=0&sort=foo')

      expect(searchBids).toHaveBeenCalledTimes(1)
      expect(searchBids).toHaveBeenCalledWith({ sort: 'latest', page: 1, size: 8 })
      expect(url()).toBe('/bids?page=0&sort=foo')
    })

    it('[2] /bids?page=0&sort=foo이면 「최신순」이 선택돼 있다', async () => {
      await mountAt('/bids?page=0&sort=foo')

      expect(selectedTabs()).toEqual(['최신순'])
    })

    it('[3] minPrice가 maxPrice보다 크면 두 값 없이 부르고, 패널 예산 칸은 비고 오류 문구가 없다', async () => {
      await mountAt('/bids?minPrice=5000&maxPrice=1000')

      expect(searchBids).toHaveBeenCalledTimes(1)
      expect(searchBids).toHaveBeenCalledWith({ sort: 'latest', page: 1, size: 8 })
      expect(wrapper.find('input#filter-min-price').element.value).toBe('')
      expect(wrapper.find('input#filter-max-price').element.value).toBe('')
      expect(wrapper.text()).not.toContain('최소 금액이 최대 금액보다 큽니다')
    })

    // FR-BID-02.25: 목록 한 쪽 8개로 고정해 요청에 size=8이 붙는다 (12/09 예진 지시 13-2)
    it('[4] 주소에 size=50이 있어도 호출 size는 8이다', async () => {
      await mountAt('/bids?size=50')

      expect(searchBids).toHaveBeenCalledTimes(1)
      expect(searchBids.mock.calls[0][0].size).toBe(8)
      expect(calls()[0]).toEqual({ sort: 'latest', page: 1, size: 8 })
    })
  })

  describe('조건 바꾸기', () => {
    it('[5] 3쪽에서 「b」를 검색하면 주소가 keyword=b만 남고 한 번 더 부른다', async () => {
      await mountAt('/bids?keyword=a&page=3')

      await raise(SearchTopBar, 'update:keyword', 'b')

      expect(searchBids).toHaveBeenCalledTimes(2)
      expect(calls()[1]).toEqual({ keyword: 'b', sort: 'latest', page: 1, size: 8 })
      expect(url()).toBe('/bids?keyword=b')
    })

    it('[5] 뒤로 가면 주소가 keyword=a&page=3으로 돌아오고 그 조건으로 다시 부른다', async () => {
      await mountAt('/bids?keyword=a&page=3')
      await raise(SearchTopBar, 'update:keyword', 'b')
      expect(searchBids).toHaveBeenCalledTimes(2)

      await goBack()

      expect(url()).toBe('/bids?keyword=a&page=3')
      expect(searchBids).toHaveBeenCalledTimes(3)
      expect(calls()[2]).toEqual({ keyword: 'a', sort: 'latest', page: 3, size: 8 })
      expect(searchInput().element.value).toBe('a')
    })

    it('[6] 3쪽에서 「금액 높은순」을 고르면 주소에 sort=price만 더해지고 page가 없다', async () => {
      await mountAt('/bids?keyword=a&page=3')

      await raise(SearchResultBar, 'update:sort', 'price')

      expect(searchBids).toHaveBeenCalledTimes(2)
      expect(calls()[1]).toEqual({ keyword: 'a', sort: 'price', page: 1, size: 8 })
      expect(url()).toBe('/bids?keyword=a&sort=price')
    })

    it('[7] 1쪽에서 3쪽으로 가면 page=3만 더해지고 검색어·정렬·필터는 그대로다', async () => {
      await mountAt('/bids?keyword=a&agency=x&sort=price')
      await answer(0, body({ totalCount: 100 }))

      await raise(ListPagination, 'update:page', 3)

      expect(searchBids).toHaveBeenCalledTimes(2)
      expect(calls()[1]).toEqual({ keyword: 'a', agency: 'x', sort: 'price', page: 3, size: 8 })
      expect(url()).toBe('/bids?keyword=a&agency=x&sort=price&page=3')
    })

    it('[8] 수요기관 「행정안전부」를 적용하면 검색어·정렬은 두고 agency만 더하며 page가 없다', async () => {
      await mountAt('/bids?keyword=시스템&sort=price&page=2')

      await raise(SearchFilterPanel, 'apply', applyOf({ agency: '행정안전부' }))

      expect(searchBids).toHaveBeenCalledTimes(2)
      expect(calls()[1]).toEqual({
        keyword: '시스템',
        agency: '행정안전부',
        sort: 'price',
        page: 1,
        size: 8,
      })
      expect(url()).toBe('/bids?keyword=시스템&agency=행정안전부&sort=price')
    })

    it('[9] 패널 칸에 값만 넣고 검색어를 바꾸면 주소는 keyword만 바뀌고 agency가 없다', async () => {
      await mountAt('/bids?keyword=a')
      expect(agencyInput().exists()).toBe(true)
      await agencyInput().setValue('행정안전부')

      await raise(SearchTopBar, 'update:keyword', 'b')

      expect(searchBids).toHaveBeenCalledTimes(2)
      expect(calls()[1]).toEqual({ keyword: 'b', sort: 'latest', page: 1, size: 8 })
      expect(url()).toBe('/bids?keyword=b')
    })

    it('[9] 그때 패널 칸에 넣은 값은 칸에 남는다', async () => {
      await mountAt('/bids?keyword=a')
      expect(agencyInput().exists()).toBe(true)
      await agencyInput().setValue('행정안전부')

      await raise(SearchTopBar, 'update:keyword', 'b')

      expect(url()).toBe('/bids?keyword=b')
      expect(agencyInput().element.value).toBe('행정안전부')
    })
  })

  describe('초기화', () => {
    const RESETS = [
      ['패널 「초기화」', () => clickButton('초기화')],
      ['결과 「필터 초기화」(reset-filter)', async () => raise(SearchResultList, 'reset-filter')],
    ]

    it.each(RESETS)('[10] %s를 누르면 패널 키가 빠지고 쪽 1로 한 번 부른다', async (_name, act) => {
      await mountAt('/bids?keyword=a&agency=x&page=2')
      expect(searchBids).toHaveBeenCalledTimes(1)

      await act()

      expect(searchBids).toHaveBeenCalledTimes(2)
      expect(calls()[1]).toEqual({ keyword: 'a', sort: 'latest', page: 1, size: 8 })
      expect(url()).toBe('/bids?keyword=a')
    })
  })

  describe('같은 조건', () => {
    const SAME_CASES = [
      [
        '같은 검색어 다시 검색',
        '/bids?keyword=a',
        () => raise(SearchTopBar, 'update:keyword', 'a'),
      ],
      [
        '선택된 탭 다시 누름',
        '/bids?sort=price',
        () => raise(SearchResultBar, 'update:sort', 'price'),
      ],
      [
        '같은 값 「적용」',
        '/bids?agency=x',
        () => raise(SearchFilterPanel, 'apply', applyOf({ agency: 'x' })),
      ],
      ['빈 채로 「초기화」', '/bids', () => clickButton('초기화')],
      [
        'page=0&sort=foo에서 update:sort latest',
        '/bids?page=0&sort=foo',
        () => raise(SearchResultBar, 'update:sort', 'latest'),
      ],
    ]

    it.each(SAME_CASES)(
      '[11] 같은 조건(%s)이 오면 주소 이동도 호출도 없다',
      async (_name, path, act) => {
        await mountAt(path)
        expect(searchBids).toHaveBeenCalledTimes(1)

        await act()

        expect(searchBids).toHaveBeenCalledTimes(1)
        expect(url()).toBe(decodeURIComponent(path))
      },
    )
  })

  describe('뒤로·앞으로·패널 맞춤', () => {
    it('[12] 필터 A 적용 → B 적용 → 뒤로 가면 패널 칸이 A이고 A 조건으로 부른다', async () => {
      await mountAt('/bids')
      await raise(SearchFilterPanel, 'apply', applyOf({ agency: 'A' }))
      await raise(SearchFilterPanel, 'apply', applyOf({ agency: 'B' }))
      expect(searchBids).toHaveBeenCalledTimes(3)

      await goBack()

      expect(searchBids).toHaveBeenCalledTimes(4)
      expect(calls()[3]).toEqual({ agency: 'A', sort: 'latest', page: 1, size: 8 })
      expect(agencyInput().element.value).toBe('A')
    })

    it('[12] 앞으로 가면 패널 칸이 B이고 B 조건으로 부른다', async () => {
      await mountAt('/bids')
      await raise(SearchFilterPanel, 'apply', applyOf({ agency: 'A' }))
      await raise(SearchFilterPanel, 'apply', applyOf({ agency: 'B' }))
      expect(searchBids).toHaveBeenCalledTimes(3)
      await goBack()

      await goForward()

      expect(searchBids).toHaveBeenCalledTimes(5)
      expect(calls()[4]).toEqual({ agency: 'B', sort: 'latest', page: 1, size: 8 })
      expect(agencyInput().element.value).toBe('B')
    })

    it('[13] 패널 칸에 값만 넣고 정렬을 바꿔도 칸 값은 그대로다', async () => {
      await mountAt('/bids')
      expect(agencyInput().exists()).toBe(true)
      await agencyInput().setValue('입력 중')

      await raise(SearchResultBar, 'update:sort', 'price')

      expect(url()).toBe('/bids?sort=price')
      expect(agencyInput().element.value).toBe('입력 중')
    })

    it('[13] 패널 칸에 값만 넣고 쪽을 바꿔도 칸 값은 그대로다', async () => {
      await mountAt('/bids')
      await answer(0, body({ totalCount: 100 }))
      expect(agencyInput().exists()).toBe(true)
      await agencyInput().setValue('입력 중')

      await raise(ListPagination, 'update:page', 3)

      expect(url()).toBe('/bids?page=3')
      expect(agencyInput().element.value).toBe('입력 중')
    })
  })

  describe('요청 경쟁', () => {
    it('[14] 정렬을 closeAt → price로 빠르게 바꾸면 응답이 price → closeAt 순이어도 price 결과만 보인다', async () => {
      await mountAt('/bids')
      await raise(SearchResultBar, 'update:sort', 'closeAt')
      await raise(SearchResultBar, 'update:sort', 'price')
      expect(searchBids).toHaveBeenCalledTimes(3)
      expect(calls()[2]).toEqual({ sort: 'price', page: 1, size: 8 })

      await answer(2, body({ items: [bid(31, { title: '금액순 응답 공고' })], totalCount: 1 }))
      await answer(1, body({ items: [bid(32, { title: '마감순 응답 공고' })], totalCount: 1 }))

      expect(wrapper.text()).toContain('금액순 응답 공고')
      expect(wrapper.text()).not.toContain('마감순 응답 공고')
    })
  })

  describe('상태 연결', () => {
    it('[15] 부르는 중에는 스켈레톤이 보이고 건수·기준 시각은 없다', async () => {
      await mountAt('/bids')

      expect(wrapper.findAllComponents(BidCardSkeleton).length).toBeGreaterThan(0)
      expect(wrapper.text()).not.toMatch(/검색 결과 [\d,]+건/)
      expect(wrapper.find('.v-chip').exists()).toBe(false)
      expect(wrapper.text()).not.toContain('기준')
    })

    // FR-MYPAGE-01.11: 기준 시각은 제목 옆 알약이 아니라 LNB 상자로 넘긴다 (상자 글자는 SectionShell 테스트)
    // FR-BID-02.37(12/21 예진): 「검색 결과 n건」 줄을 없애고 지금 탭 건수로 옮김
    it('[15] 성공하면 카드와 선택된 탭의 건수 「1,284」가 보이고 응답 기준 시각을 묶음 틀로 넘긴다', async () => {
      await mountAt('/bids')

      await answer(0, body({ totalCount: 1284 }))

      expect(wrapper.findAllComponents(BidRow)).toHaveLength(2)
      expect(wrapper.text()).toContain('테스트 공고 1')
      expect(wrapper.text()).not.toContain('검색 결과 1,284건')
      expect(wrapper.find('.v-tab--selected').text()).toContain('1,284')
      expect(reportedCollectedAt.at(-1)).toBe(COLLECTED_AT)
      expect(wrapper.text()).not.toContain('10:00 기준')
    })

    it('[15] 성공하면 응답의 page·size·totalCount가 페이지 컴포넌트 속성이 된다', async () => {
      await mountAt('/bids')

      await answer(0, body({ page: 1, size: 10, totalCount: 1284 }))

      expect(child(ListPagination).props()).toEqual({ page: 1, size: 10, totalCount: 1284 })
    })

    it('[15] 실패하면 「공고를 불러오지 못했습니다」가 보인다', async () => {
      await mountAt('/bids')

      await fail(0, new ApiError({ code: 'NETWORK_ERROR', message: '네트워크 오류', status: 0 }))

      expect(wrapper.text()).toContain('공고를 불러오지 못했습니다')
      expect(wrapper.findAllComponents(BidRow)).toHaveLength(0)
    })

    it('[16] 실패 뒤 「다시 시도」를 누르면 같은 파라미터로 한 번 더 부르고 주소는 그대로다', async () => {
      await mountAt('/bids?keyword=a&page=2')
      await fail(0, new ApiError({ code: 'NETWORK_ERROR', message: '네트워크 오류', status: 0 }))
      expect(wrapper.text()).toContain('공고를 불러오지 못했습니다')

      await clickButton('다시 시도')

      expect(searchBids).toHaveBeenCalledTimes(2)
      expect(calls()[1]).toEqual(calls()[0])
      expect(url()).toBe('/bids?keyword=a&page=2')
    })
  })

  describe('첫 쪽으로·필터 초기화 버튼', () => {
    const PAST_END = body({ items: [], page: 9, totalCount: 41 })

    it('[17] 쪽 초과 응답(빈 목록·41건)이면 페이지 줄이 없다', async () => {
      await mountAt('/bids?keyword=a&page=9')

      await answer(0, PAST_END)

      expect(wrapper.text()).toContain('이 쪽에는 공고가 없습니다')
      expect(hasPagination()).toBe(false)
    })

    it('[17] 「첫 쪽으로」를 누르면 주소가 keyword=a만 남고 한 번 부른다', async () => {
      await mountAt('/bids?keyword=a&page=9')
      await answer(0, PAST_END)

      await raise(SearchResultList, 'first-page')

      expect(searchBids).toHaveBeenCalledTimes(2)
      expect(calls()[1]).toEqual({ keyword: 'a', sort: 'latest', page: 1, size: 8 })
      expect(url()).toBe('/bids?keyword=a')
    })

    it.each([
      ['패널 조건이 주소에 있으면', true, '/bids?keyword=a&agency=x'],
      ['패널 조건이 주소에 없으면', false, '/bids?keyword=a'],
    ])('[18] 0건 응답이고 %s 결과 목록의 hasFilter는 %s다', async (_name, hasFilter, path) => {
      await mountAt(path)

      await answer(0, body({ items: [], totalCount: 0 }))

      expect(wrapper.text()).toContain('조건에 맞는 공고가 없습니다')
      expect(child(SearchResultList).props('hasFilter')).toBe(hasFilter)
    })
  })

  describe('라우트·제목', () => {
    it('[19] 실제 라우터로 /bids를 열면 이 화면이 열리고 라우트 이름은 bids다', async () => {
      await realRouter.push('/bids?keyword=시스템')
      await realRouter.isReady()
      wrapper = mount({ render: () => h(RouterView) }, { global: { plugins: [realRouter] } })
      await settle()

      expect(searchBids).toHaveBeenCalledTimes(1)
      expect(realRouter.currentRoute.value.name).toBe('bids')
      expect(wrapper.find('h1').text()).toBe('전체 공고')
    })

    it('[19] h1은 「전체 공고」 하나다', async () => {
      await mountAt('/bids')
      await answer(0)

      const headings = wrapper.findAll('h1')

      expect(headings).toHaveLength(1)
      expect(headings[0].text()).toBe('전체 공고')
    })

    it('[19] 결과 칸에는 로딩 중에도 h2 「검색 결과」가 있다', async () => {
      await mountAt('/bids')

      const headings = wrapper.findAll('h2').filter((h) => h.text() === '검색 결과')

      expect(headings).toHaveLength(1)
    })

    it('[19] 응답 totalCount가 size 이하면 페이지 줄이 없다', async () => {
      await mountAt('/bids')

      await answer(0, body({ size: 20, totalCount: 20 }))

      expect(wrapper.findAllComponents(BidRow)).toHaveLength(2)
      expect(hasPagination()).toBe(false)
    })

    // 리뷰 제안으로 더한 회귀 테스트 (승인된 케이스 표 밖): 떠나는 이동에서 빈 조건으로 헛검색하지 않는다.
    // 지금은 Vue가 부모(RouterView)를 먼저 갱신해 이 화면의 감시가 돌지 않아서, 화면의 route.name 가드 없이도 통과한다.
    it('[19] /bids에서 상세(/bids/:bidNo)로 떠날 때 다시 부르지 않는다', async () => {
      await mountAt('/bids?keyword=a')
      await answer(0)

      await navigate(() => router.push('/bids/R26BK00000001'))

      expect(searchBids).toHaveBeenCalledTimes(1)
    })
  })
})

// FR-BID-02.21 분류 선택지 API 연결: 들어올 때 한 번 받아 패널 선택지로 넣는다.
// [10]~[12]는 회귀 보호라 지금 코드로도 통과할 수 있다.
describe('BidSearchView (FR-BID-02.21)', () => {
  // 02.21 [3]의 입력과 그 변환 결과 (변환 함수의 테스트와 같은 값)
  const CATEGORY_RESPONSE = {
    groups: [
      {
        largeName: '용역',
        count: 3,
        categories: [
          { name: 'SW 및 시스템 개발', count: 2 },
          { name: '교육서비스', count: 1 },
        ],
      },
      { largeName: null, count: 0, categories: [{ name: '임대', count: 0 }] },
    ],
    collectedAt: COLLECTED_AT,
  }
  const CATEGORY_ITEMS = [
    { type: 'subheader', title: '용역' },
    { title: 'SW 및 시스템 개발 (2)', value: 'SW 및 시스템 개발' },
    { title: '교육서비스 (1)', value: '교육서비스' },
    { type: 'subheader', title: '기타' },
    { title: '임대 (0)', value: '임대' },
  ]
  const categoryError = () =>
    new ApiError({ code: 'INTERNAL_ERROR', message: '서버 오류가 발생했습니다.', status: 500 })

  it('[9] /bids에 들어오면 분류 API를 한 번 부르고 패널 선택지가 변환 결과다', async () => {
    vi.mocked(getCategories).mockResolvedValue(CATEGORY_RESPONSE)

    await mountAt('/bids')

    expect(getCategories).toHaveBeenCalledTimes(1)
    expect(child(SearchFilterPanel).props('categories')).toStrictEqual(CATEGORY_ITEMS)
  })

  // BUG-1394로 기대값이 바뀜: 분류 건수가 검색 조건을 따르므로 agency 적용으로 한 번 더 불러 2번이다.
  // 쪽 이동 · 뒤로 가기는 같은 조건이라 늘지 않는다 (옛 기대값은 1번).
  it('[10] 필터 적용 → 쪽 이동 → 뒤로 가기를 해도 분류 API는 조건이 바뀐 agency 적용 때 한 번 더 불러 2번이다', async () => {
    vi.mocked(getCategories).mockResolvedValue(CATEGORY_RESPONSE)
    await mountAt('/bids')
    await answer(0, body({ totalCount: 100 }))

    await raise(SearchFilterPanel, 'apply', applyOf({ agency: 'A' }))
    await answer(1, body({ totalCount: 100 }))
    await raise(ListPagination, 'update:page', 2)
    expect(searchBids).toHaveBeenCalledTimes(3)
    await goBack()

    expect(searchBids).toHaveBeenCalledTimes(4)
    expect(getCategories).toHaveBeenCalledTimes(2)
  })

  it('[11] 분류 API가 실패(500)하면 패널 선택지는 빈 배열이고 검색 결과는 나온다', async () => {
    vi.mocked(getCategories).mockRejectedValue(categoryError())

    await mountAt('/bids')
    await answer(0)

    expect(child(SearchFilterPanel).props('categories')).toStrictEqual([])
    expect(wrapper.findAllComponents(BidRow)).toHaveLength(2)
  })

  it('[12] 분류 API가 실패해도 /bids?category=교육서비스는 그 분류로 검색하고 패널 칸에 「교육서비스」가 보인다', async () => {
    vi.mocked(getCategories).mockRejectedValue(categoryError())

    await mountAt('/bids?category=교육서비스')

    expect(searchBids).toHaveBeenCalledTimes(1)
    expect(searchBids).toHaveBeenCalledWith({
      category: '교육서비스',
      sort: 'latest',
      page: 1,
      size: 8,
    })
    expect(wrapper.find('.v-autocomplete__selection').text()).toBe('교육서비스')
  })
})

// BUG-1394: 분류 칸 중분류 건수가 검색 조건을 따른다. 주소 조건(02.9 toSearchParams)에서 category · page · size · sort를 뺀 값으로
// 분류 API를 부르고, 그 조건이 바뀔 때만 다시 부른다. 마지막 요청의 응답만 반영하고, 다시 부르기 실패는 이전 선택지를 둔다.
describe('BidSearchView 분류 건수 다시 부르기 (BUG-1394)', () => {
  const FIRST_RESPONSE = {
    groups: [{ largeName: '용역', count: 3, categories: [{ name: '교육서비스', count: 3 }] }],
    collectedAt: COLLECTED_AT,
  }
  const SECOND_RESPONSE = {
    groups: [{ largeName: '용역', count: 1, categories: [{ name: '교육서비스', count: 1 }] }],
    collectedAt: COLLECTED_AT,
  }
  const FIRST_ITEMS = toCategoryItems(FIRST_RESPONSE.groups)
  const SECOND_ITEMS = toCategoryItems(SECOND_RESPONSE.groups)
  const panelCategories = () => child(SearchFilterPanel).props('categories')

  it('[B1] 모든 조건이 든 주소로 들어오면 category · page · size · sort 없는 조건으로 한 번 부른다', async () => {
    vi.mocked(getCategories).mockResolvedValue(FIRST_RESPONSE)

    await mountAt(
      '/bids?keyword=청소&agency=서울시&minPrice=1000&maxPrice=5000000&closeFrom=2026-12-01&closeTo=2026-12-31&category=교육서비스&negotiation=true&includeClosed=true&sort=price&page=3',
    )

    expect(getCategories).toHaveBeenCalledTimes(1)
    expect(getCategories).toHaveBeenCalledWith({
      keyword: '청소',
      agency: '서울시',
      minPrice: 1000,
      maxPrice: 5000000,
      closeFrom: '2026-12-01',
      closeTo: '2026-12-31',
      negotiation: true,
      includeClosed: true,
    })
  })

  it('[B2] 조건 없는 /bids는 인자 없이 부른다', async () => {
    vi.mocked(getCategories).mockResolvedValue(FIRST_RESPONSE)

    await mountAt('/bids')

    expect(getCategories).toHaveBeenCalledTimes(1)
    expect(getCategories).toHaveBeenCalledWith()
  })

  it('[B3] 검색어를 바꾸면 새 keyword로 다시 부르고 그 응답이 패널 선택지에 반영된다', async () => {
    vi.mocked(getCategories)
      .mockResolvedValueOnce(FIRST_RESPONSE)
      .mockResolvedValueOnce(SECOND_RESPONSE)
    await mountAt('/bids')
    await answer(0)
    expect(panelCategories()).toStrictEqual(FIRST_ITEMS)

    await raise(SearchTopBar, 'update:keyword', '도로')

    expect(getCategories).toHaveBeenCalledTimes(2)
    expect(getCategories).toHaveBeenNthCalledWith(2, { keyword: '도로' })
    expect(panelCategories()).toStrictEqual(SECOND_ITEMS)
  })

  it('[B4] 분류만 적용하거나 쪽 · 정렬만 바꾸면 다시 부르지 않는다', async () => {
    vi.mocked(getCategories).mockResolvedValue(FIRST_RESPONSE)
    await mountAt('/bids?keyword=청소')
    await answer(0, body({ totalCount: 100 }))
    expect(getCategories).toHaveBeenCalledTimes(1)

    await raise(SearchFilterPanel, 'apply', applyOf({ category: '교육서비스' }))
    await answer(1, body({ totalCount: 100 }))
    await raise(SearchResultBar, 'update:sort', 'price')
    await answer(2, body({ totalCount: 100 }))
    await raise(ListPagination, 'update:page', 2)

    expect(searchBids).toHaveBeenCalledTimes(4)
    expect(getCategories).toHaveBeenCalledTimes(1)
  })

  it('[B5] 첫 응답이 두 번째 응답보다 늦게 와도 두 번째 응답이 남는다', async () => {
    const first = deferred()
    const second = deferred()
    vi.mocked(getCategories)
      .mockImplementationOnce(() => first.promise)
      .mockImplementationOnce(() => second.promise)
    await mountAt('/bids')
    await raise(SearchTopBar, 'update:keyword', '도로')
    expect(getCategories).toHaveBeenCalledTimes(2)

    second.resolve(SECOND_RESPONSE)
    await settle()
    first.resolve(FIRST_RESPONSE)
    await settle()

    expect(panelCategories()).toStrictEqual(SECOND_ITEMS)
  })

  it('[B6] 다시 부르기가 실패하면 패널 선택지는 이전 값 그대로다', async () => {
    vi.mocked(getCategories)
      .mockResolvedValueOnce(FIRST_RESPONSE)
      .mockRejectedValueOnce(
        new ApiError({ code: 'INTERNAL_ERROR', message: '서버 오류가 발생했습니다.', status: 500 }),
      )
    await mountAt('/bids')
    await answer(0)
    expect(panelCategories()).toStrictEqual(FIRST_ITEMS)

    await raise(SearchTopBar, 'update:keyword', '도로')

    expect(getCategories).toHaveBeenCalledTimes(2)
    expect(panelCategories()).toStrictEqual(FIRST_ITEMS)
  })
})

// BUG-1395: 기관 상세 「전체 공고에서 보기」가 넘기는 수요기관 코드 agencyCode. 주소 · 검색 · 분류 건수 요청에 담고, 패널에는 넘기지 않는다.
// 패널에서 올라온 agency가 지금 주소의 agency와 같을 때만 코드를 두고, 다르면(고침 · 지움 · 초기화) 주소에서도 뺀다.
describe('BidSearchView 수요기관 코드 (BUG-1395)', () => {
  const ENTRY = '/bids?agency=충청남도 예산군&agencyCode=4610000&includeClosed=true'
  const query = () => router.currentRoute.value.query
  const lastCategoriesArgs = () => vi.mocked(getCategories).mock.calls.at(-1)

  // 들어올 때 요청에 코드가 실렸는지 먼저 확인한다 (기능 전에도 지워지는 경우를 잡아 낸다)
  async function enter() {
    await mountAt(ENTRY)
    expect(calls()[0].agencyCode, '들어올 때 검색 요청에 agencyCode가 있어야 한다').toBe('4610000')
  }

  it('[C1] 주소로 들어오면 검색과 분류 건수 요청에 agencyCode를 담는다', async () => {
    await mountAt(ENTRY)

    expect(searchBids).toHaveBeenCalledTimes(1)
    expect(calls()[0]).toStrictEqual({
      agency: '충청남도 예산군',
      agencyCode: '4610000',
      includeClosed: true,
      sort: 'latest',
      page: 1,
      size: 8,
    })
    expect(getCategories).toHaveBeenCalledTimes(1)
    expect(getCategories).toHaveBeenCalledWith({
      agency: '충청남도 예산군',
      agencyCode: '4610000',
      includeClosed: true,
    })
  })

  it('[C2] 패널 filter에는 agency만 있고 agencyCode 키는 없다', async () => {
    await mountAt(ENTRY)

    const filter = child(SearchFilterPanel).props('filter')
    expect(filter.agency).toBe('충청남도 예산군')
    expect(filter).not.toHaveProperty('agencyCode')
  })

  it('[C3] 패널이 수요기관 이름을 바꿔 적용하면 agencyCode가 주소 · 검색 · 분류 건수에서 빠진다', async () => {
    await enter()

    await raise(
      SearchFilterPanel,
      'apply',
      applyOf({ agency: '충청남도', includeClosed: true, negotiation: false }),
    )

    expect(query()).toStrictEqual({ agency: '충청남도', includeClosed: 'true' })
    expect(calls().at(-1)).toStrictEqual({
      agency: '충청남도',
      includeClosed: true,
      sort: 'latest',
      page: 1,
      size: 8,
    })
    expect(lastCategoriesArgs()).toStrictEqual([{ agency: '충청남도', includeClosed: true }])
  })

  it('[C4] 패널이 수요기관 없이 적용하면(지움 · 초기화) agencyCode가 빠진다', async () => {
    await enter()

    await raise(SearchFilterPanel, 'apply', applyOf({ negotiation: false, includeClosed: false }))

    expect(query()).toStrictEqual({})
    expect(calls().at(-1)).toStrictEqual({ sort: 'latest', page: 1, size: 8 })
    expect(lastCategoriesArgs()).toStrictEqual([])
  })

  it('[C4] 주소에 agencyCode만 있고 agency가 없어도 패널 초기화로 agencyCode가 빠진다', async () => {
    await mountAt('/bids?agencyCode=4610000')
    expect(calls()[0].agencyCode).toBe('4610000')

    await raise(SearchFilterPanel, 'apply', applyOf({ negotiation: false, includeClosed: false }))

    expect(query()).toStrictEqual({})
    expect(calls().at(-1)).toStrictEqual({ sort: 'latest', page: 1, size: 8 })
  })

  it('[C4] 결과 「필터 초기화」를 누르면 agencyCode가 빠진다', async () => {
    await enter()

    await raise(SearchResultList, 'reset-filter')

    expect(query()).toStrictEqual({})
    expect(calls().at(-1)).toStrictEqual({ sort: 'latest', page: 1, size: 8 })
    expect(lastCategoriesArgs()).toStrictEqual([])
  })

  it('[C5] 패널이 같은 수요기관 이름으로 다른 칸만 바꿔 적용하면 agencyCode가 남는다', async () => {
    await enter()

    await raise(
      SearchFilterPanel,
      'apply',
      applyOf({ agency: '충청남도 예산군', negotiation: true, includeClosed: true }),
    )

    expect(query().agencyCode).toBe('4610000')
    expect(calls().at(-1)).toStrictEqual({
      agency: '충청남도 예산군',
      agencyCode: '4610000',
      negotiation: true,
      includeClosed: true,
      sort: 'latest',
      page: 1,
      size: 8,
    })
  })

  it.each([
    ['검색어 변경', () => raise(SearchTopBar, 'update:keyword', '도로')],
    ['정렬 변경', () => raise(SearchResultBar, 'update:sort', 'price')],
    ['쪽 이동', () => raise(ListPagination, 'update:page', 3)],
  ])('[C6] %s은 agencyCode를 남긴다', async (_label, change) => {
    await enter()
    await answer(0, body({ totalCount: 100 }))

    await change()

    expect(query().agencyCode).toBe('4610000')
    expect(calls().at(-1).agencyCode).toBe('4610000')
  })
})

// FR-BID-02.24: 체크 칸 바로 적용 · 적용해도 펼친 채. 주소 · 뒤로 가기 · 칩 · 첫 쪽 동작은 그대로인지 화면 전체로 본다.
describe('BidSearchView 체크 칸 바로 적용 (FR-BID-02.24)', () => {
  const checkbox = (id) => wrapper.find(`input#${id}`)
  const expandToggle = () =>
    wrapper.findAll('button[aria-controls]').find((b) => ['접기', '펼치기'].includes(b.text()))
  const chipsText = () => wrapper.find('[data-testid="filter-chips"]').text()
  const START = '/bids?keyword=시스템&agency=조달청&sort=price&page=3'

  async function checkNegotiationWithDraft() {
    await mountAt(START)
    await answer(0, body({ totalCount: 100, page: 3 }))
    await expandToggle().trigger('click')
    await agencyInput().setValue('행정안전부')
    await checkbox('filter-negotiation').setValue(true)
    await settle()
  }

  it('[1][3] 협상을 누르면 바로 검색하고 첫 쪽으로 간다. 적용 안 한 수요기관 글자는 보내지 않고 칸에 남는다', async () => {
    await checkNegotiationWithDraft()

    expect(searchBids).toHaveBeenCalledTimes(2)
    expect(calls()[1]).toEqual({
      keyword: '시스템',
      agency: '조달청',
      negotiation: true,
      sort: 'price',
      page: 1,
      size: 8,
    })
    expect(url()).toBe('/bids?keyword=시스템&agency=조달청&negotiation=true&sort=price')
    expect(agencyInput().element.value).toBe('행정안전부')
    expect(checkbox('filter-negotiation').element.checked).toBe(true)
  })

  it('[1] 마감 지난 공고 포함을 누르면 includeClosed만 더해 바로 검색한다', async () => {
    await mountAt('/bids?keyword=a')

    await checkbox('filter-include-closed').setValue(true)
    await settle()

    expect(calls()[1]).toEqual({
      keyword: 'a',
      includeClosed: true,
      sort: 'latest',
      page: 1,
      size: 8,
    })
    expect(url()).toBe('/bids?keyword=a&includeClosed=true')
  })

  it('[2] 체크 칸 · 「적용」을 눌러도 조건 칸은 펼친 채다', async () => {
    await checkNegotiationWithDraft()
    expect(expandToggle().attributes('aria-expanded')).toBe('true')

    await clickButton('적용')

    expect(url()).toBe('/bids?keyword=시스템&agency=행정안전부&negotiation=true&sort=price')
    expect(expandToggle().attributes('aria-expanded')).toBe('true')
    expect(agencyInput().isVisible()).toBe(true)
  })

  it('[3] 뒤로 가면 앞 주소 · 쪽으로 돌아가 다시 부르고 체크 칸이 꺼진다', async () => {
    await checkNegotiationWithDraft()

    await goBack()

    expect(url()).toBe(START)
    expect(calls()[2]).toEqual({
      keyword: '시스템',
      agency: '조달청',
      sort: 'price',
      page: 3,
      size: 8,
    })
    expect(checkbox('filter-negotiation').element.checked).toBe(false)
  })

  it('[3] 「접기」를 누르면 칩에 협상이 보이고, 칩 ×로 빼면 첫 쪽으로 다시 검색한다', async () => {
    await checkNegotiationWithDraft()

    await expandToggle().trigger('click')
    expect(chipsText()).toContain('수요기관: 조달청')
    expect(chipsText()).toContain('제안서로 평가하는 공고만')

    await wrapper.find('button[aria-label="제안서로 평가하는 공고만 조건 빼기"]').trigger('click')
    await settle()

    expect(url()).toBe('/bids?keyword=시스템&agency=조달청&sort=price')
    expect(calls().at(-1)).toEqual({
      keyword: '시스템',
      agency: '조달청',
      sort: 'price',
      page: 1,
      size: 8,
    })
  })
})
