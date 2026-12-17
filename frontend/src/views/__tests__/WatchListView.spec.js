// FR-MYPAGE-01.8(12/08): 확정 시안 C2 · C3에 맞춰 문구만 고쳤다 (「입찰 과정 보드」→「입찰 진행 보드」, 「마감 가까운 순 · N건」→「찜한 공고 N건」, 「~어요」→하십시오체). 동작 기대값은 그대로.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { h } from 'vue'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getWatches } from '@/api/watches'
import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import WatchCard from '@/components/watch/WatchCard.vue'
import { formatCollectedAt } from '@/utils/dateText'
import WatchListView from '@/views/WatchListView.vue'
import { SECTION_COLLECTED_KEY } from '@/utils/sectionShell'

// FR-WATCH-03.7 `/watches` 내 찜 화면 (docs/tdd/FR-WATCH-03/FR-WATCH-03.7.md 케이스 1~14, 15는 수동)
// getWatches(FR-WATCH-01.5)는 목이다. 호출마다 테스트가 쥔 deferred promise를 돌려주고 응답 순서는 테스트가 정한다.
// 라우터는 메모리 기록의 실제 vue-router, 카드는 실제 WatchCard다 (메모 API 함수만 목).
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const COLLECTED_AT = '2026-12-03T10:00:00+09:00'
// SearchResultList의 SKELETON_COUNT와 같다 (와이어프레임 02 한 화면 카드 수)
const SKELETON_COUNT = 4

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

// 07 WatchItem (공고 찜). 제목으로 카드를 구분한다.
function watchItem(n, overrides = {}) {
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

// 07 「내 찜 목록」 응답
function body(overrides = {}) {
  return {
    items: [watchItem(1), watchItem(2), watchItem(3)],
    page: 1,
    size: 20,
    totalCount: 3,
    collectedAt: COLLECTED_AT,
    ...overrides,
  }
}

// getWatches 호출마다 하나씩 쌓이는 deferred (호출 순서대로)
let requests
let reportedCollectedAt = []
let router
let wrapper

const calls = () => vi.mocked(getWatches).mock.calls.map(([params]) => params)
const url = () => router.currentRoute.value.fullPath

// 시작했지만 아직 끝나지 않은 라우터 이동 수. 이동은 몇 틱 뒤에야 끝나므로 이게 0이 될 때까지 기다린다.
let pendingNavigations = 0

function createTestRouter() {
  const blank = { render: () => null }
  const testRouter = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: blank },
      { path: '/bids', name: 'bids', component: blank },
      { path: '/watches', name: 'watches', component: WatchListView },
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

// 먼저 /로 간 뒤 path로 가서 「뒤로」가 /로 가게 한다
async function mountAt(path) {
  router = createTestRouter()
  await router.push('/')
  await router.push(path)
  await router.isReady()
  reportedCollectedAt = []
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
  vi.mocked(getWatches).mockReset()
  vi.mocked(getWatches).mockImplementation(() => {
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
  expect(requests.length, `${index + 1}번째 getWatches 호출이 있어야 한다`).toBeGreaterThan(index)
  requests[index].resolve(response)
  await settle()
}

async function fail(index, error) {
  expect(requests.length, `${index + 1}번째 getWatches 호출이 있어야 한다`).toBeGreaterThan(index)
  requests[index].reject(error)
  await settle()
}

async function navigate(move) {
  const before = router.currentRoute.value.fullPath
  move()
  await vi.waitFor(() => expect(router.currentRoute.value.fullPath).not.toBe(before))
  await settle()
}
const goBack = () => navigate(() => router.back())

const cards = () => wrapper.findAllComponents(WatchCard)
const cardTitles = () => cards().map((card) => card.find('h3').text())
const hasPagination = () => wrapper.find('.list-pagination').exists()
const buttonByText = (text) => wrapper.findAll('button').find((b) => b.text() === text)
const pageButton = (n) =>
  wrapper.findAll('.list-pagination button').find((b) => b.text() === String(n))

// FR-BID-02.25: 목록 한 쪽 8개로 고정해 요청에 size=8이 붙는다 (12/09 예진 지시 13-2)
describe('WatchListView (FR-WATCH-03.7)', () => {
  describe('진입·머리말', () => {
    it('[1] /watches에 들어오면 getWatches를 쪽 1·마감순으로 한 번 부른다', async () => {
      await mountAt('/watches')

      expect(getWatches).toHaveBeenCalledTimes(1)
      expect(getWatches).toHaveBeenCalledWith({ page: 1, size: 8, sort: 'closeAt' })
    })

    it('[1] 제목 「찜한 공고」 옆에 건수 「3」이 보인다', async () => {
      await mountAt('/watches')
      await answer(0)

      expect(wrapper.findAll('h1').map((h) => h.text())).toEqual(['찜한 공고'])
      // FR-MYPAGE-01.12 (디자이너 검수): 건수는 제목 옆 글자(읽기용 「건」), 「찜한 공고 n건」 줄은 없다
      expect(wrapper.find('[data-testid="watch-count"]').text()).toBe('3건')
      expect(wrapper.text()).not.toContain('찜한 공고 3건')
    })

    // FR-MYPAGE-01.11 (디자이너 검수 12/08): 제목 옆 기준 시각 글자를 없애고 LNB 상자(SectionShell)로 넘긴다. 상자 글자는 SectionShell 테스트가 본다
    it('[1] 응답 기준 시각을 묶음 틀로 넘기고, 건수 줄 옆에는 「○시 기준」 글자가 없다', async () => {
      await mountAt('/watches')
      await answer(0)

      expect(reportedCollectedAt.at(-1)).toBe(COLLECTED_AT)
      expect(wrapper.text()).not.toContain(formatCollectedAt(COLLECTED_AT))
    })

    it('[2] collectedAt이 null이면 묶음 틀로 넘기지 않고 「기준」 글자는 없고 건수는 그대로 있다', async () => {
      await mountAt('/watches')
      await answer(0, body({ collectedAt: null }))

      expect(reportedCollectedAt).toEqual([])
      expect(wrapper.find('[data-testid="watch-count"]').text()).toBe('3건')
      expect(wrapper.text()).not.toContain('기준')
    })
  })

  describe('목록·로딩·오류', () => {
    it('[3] 응답 3건이면 WatchCard 3장이 응답 순서 그대로 그려진다', async () => {
      await mountAt('/watches')
      await answer(0, body({ items: [watchItem(3), watchItem(1), watchItem(2)] }))

      expect(cardTitles()).toEqual(['찜한 공고 3', '찜한 공고 1', '찜한 공고 2'])
    })

    // FR-MYPAGE-01.8(12/08): v-col 격자 대신 굵은 윗선 아래 줄 목록이 되어, 「한 줄에 하나씩」을 줄 묶음 구조로 확인한다
    it('[3] 카드는 v-col 없이 목록(.watch-list__rows, FR-MYPAGE-01.22로 2열 격자)에 그려진다', async () => {
      await mountAt('/watches')
      await answer(0)

      expect(cards()).toHaveLength(3)
      const rows = wrapper.find('.watch-list__rows')
      expect(rows.exists()).toBe(true)
      for (const card of cards()) {
        expect(card.element.closest('.watch-list__rows')).toBe(rows.element)
        expect(card.element.closest('.v-col')).toBeNull()
      }
    })

    it('[4] 불러오는 중에는 스켈레톤이 검색 결과와 같은 개수로 보인다', async () => {
      await mountAt('/watches')

      expect(getWatches).toHaveBeenCalledTimes(1)
      expect(wrapper.findAllComponents(BidCardSkeleton)).toHaveLength(SKELETON_COUNT)
    })

    it('[4] 불러오는 중에는 카드·빈 화면 문구·다시 시도 안내가 없다', async () => {
      await mountAt('/watches')

      expect(getWatches).toHaveBeenCalledTimes(1)
      expect(cards()).toHaveLength(0)
      expect(wrapper.text()).not.toContain('아직 찜한 공고가 없습니다')
      expect(wrapper.findComponent(RetryNotice).exists()).toBe(false)
    })

    it('[5] 불러오기가 실패하면 RetryNotice와 「다시 시도」가 보이고 카드는 없다', async () => {
      await mountAt('/watches')
      await fail(0, new ApiError({ code: 'INTERNAL_ERROR', message: '서버 오류', status: 500 }))

      expect(wrapper.findComponent(RetryNotice).exists()).toBe(true)
      expect(buttonByText('다시 시도')).toBeDefined()
      expect(cards()).toHaveLength(0)
    })

    it('[5] 「다시 시도」를 누르면 같은 쪽(2쪽)으로 getWatches를 한 번 더 부른다', async () => {
      await mountAt('/watches?page=2')
      await fail(0, new ApiError({ code: 'INTERNAL_ERROR', message: '서버 오류', status: 500 }))

      await buttonByText('다시 시도').trigger('click')
      await settle()

      expect(calls()).toEqual([
        { page: 2, size: 8, sort: 'closeAt' },
        { page: 2, size: 8, sort: 'closeAt' },
      ])
    })
  })

  describe('빈 목록', () => {
    it('[6] 찜이 0건이면 「아직 찜한 공고가 없습니다」와 「0건」이 보인다', async () => {
      await mountAt('/watches')
      await answer(0, body({ items: [], totalCount: 0 }))

      expect(wrapper.text()).toContain('아직 찜한 공고가 없습니다')
      expect(wrapper.find('[data-testid="watch-count"]').text()).toBe('0건')
      expect(cards()).toHaveLength(0)
    })

    it('[6] 「공고 검색으로」를 누르면 /bids로 간다', async () => {
      await mountAt('/watches')
      await answer(0, body({ items: [], totalCount: 0 }))
      const button = [...wrapper.findAll('a, button')].find((el) => el.text() === '공고 검색으로')
      expect(button, '「공고 검색으로」 링크나 버튼이 있어야 한다').toBeDefined()

      await button.trigger('click')

      await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/bids'))
    })

    it('[6] 찜이 0건이면 페이지 이동이 없다', async () => {
      await mountAt('/watches')
      await answer(0, body({ items: [], totalCount: 0 }))

      expect(wrapper.text()).toContain('아직 찜한 공고가 없습니다')
      expect(hasPagination()).toBe(false)
    })
  })

  describe('페이지', () => {
    it('[7] totalCount가 21(한 쪽 20건)이면 페이지 이동이 보인다', async () => {
      await mountAt('/watches')
      await answer(0, body({ totalCount: 21 }))

      expect(hasPagination()).toBe(true)
    })

    it('[7] 페이지 이동에서 2쪽을 고르면 주소가 ?page=2가 된다', async () => {
      await mountAt('/watches')
      await answer(0, body({ totalCount: 21 }))
      expect(pageButton(2), '2쪽 버튼이 있어야 한다').toBeDefined()

      await pageButton(2).trigger('click')
      await settle()

      expect(url()).toBe('/watches?page=2')
    })

    it('[7] 2쪽을 고르면 getWatches를 2쪽으로 부른다', async () => {
      await mountAt('/watches')
      await answer(0, body({ totalCount: 21 }))
      expect(pageButton(2), '2쪽 버튼이 있어야 한다').toBeDefined()

      await pageButton(2).trigger('click')
      await settle()

      expect(calls()).toEqual([
        { page: 1, size: 8, sort: 'closeAt' },
        { page: 2, size: 8, sort: 'closeAt' },
      ])
    })

    it('[8] totalCount가 20이면 카드는 그려지고 페이지 이동은 없다', async () => {
      await mountAt('/watches')
      await answer(0, body({ items: [watchItem(1), watchItem(2)], totalCount: 20 }))

      expect(cards()).toHaveLength(2)
      expect(hasPagination()).toBe(false)
    })

    it.each([
      ['abc', '/watches?page=abc'],
      ['0', '/watches?page=0'],
      ['-1', '/watches?page=-1'],
    ])('[9] page=%s이면 1쪽으로 부른다', async (_value, path) => {
      await mountAt(path)

      expect(calls()).toEqual([{ page: 1, size: 8, sort: 'closeAt' }])
    })

    it.each([
      ['abc', '/watches?page=abc'],
      ['0', '/watches?page=0'],
      ['-1', '/watches?page=-1'],
    ])('[9] page=%s이어도 주소는 고쳐 쓰지 않는다', async (_value, path) => {
      await mountAt(path)
      await answer(0)

      expect(getWatches).toHaveBeenCalledTimes(1)
      expect(url()).toBe(path)
    })

    it('[10] /watches?page=3으로 들어오면 3쪽을 부른다', async () => {
      await mountAt('/watches?page=3')

      expect(calls()).toEqual([{ page: 3, size: 8, sort: 'closeAt' }])
    })

    it('[10] 2쪽으로 옮겼다가 뒤로 가면 주소가 ?page=3으로 돌아오고 3쪽을 다시 부른다', async () => {
      await mountAt('/watches?page=3')
      await answer(0, body({ page: 3, totalCount: 45 }))
      await router.push('/watches?page=2')
      await settle()
      expect(getWatches).toHaveBeenCalledTimes(2)

      await goBack()

      expect(url()).toBe('/watches?page=3')
      expect(calls()).toEqual([
        { page: 3, size: 8, sort: 'closeAt' },
        { page: 2, size: 8, sort: 'closeAt' },
        { page: 3, size: 8, sort: 'closeAt' },
      ])
    })

    it('[11] 5쪽 응답이 비었고 totalCount 25(size 20)이면 주소가 ?page=2로 바뀐다', async () => {
      await mountAt('/watches?page=5')

      await answer(0, body({ items: [], page: 5, size: 20, totalCount: 25 }))

      expect(url()).toBe('/watches?page=2')
    })

    it('[11] 쪽을 맞춘 뒤 2쪽을 부른다', async () => {
      await mountAt('/watches?page=5')

      await answer(0, body({ items: [], page: 5, size: 20, totalCount: 25 }))

      expect(calls()).toEqual([
        { page: 5, size: 8, sort: 'closeAt' },
        { page: 2, size: 8, sort: 'closeAt' },
      ])
    })

    it('[11] 쪽을 맞출 때 기록을 쌓지 않아 뒤로 가면 5쪽이 아니라 이전 화면(/)으로 간다', async () => {
      await mountAt('/watches?page=5')
      await answer(0, body({ items: [], page: 5, size: 20, totalCount: 25 }))
      expect(url()).toBe('/watches?page=2')

      await goBack()

      expect(url()).toBe('/')
    })

    it('[12] 3쪽 응답이 비었고 totalCount가 0이면 주소를 옮기지 않고 부르기도 한 번뿐이다', async () => {
      await mountAt('/watches?page=3')

      await answer(0, body({ items: [], page: 3, totalCount: 0 }))

      expect(url()).toBe('/watches?page=3')
      expect(getWatches).toHaveBeenCalledTimes(1)
    })

    it('[12] 3쪽 응답이 비었고 totalCount가 0이면 빈 화면이 보인다', async () => {
      await mountAt('/watches?page=3')

      await answer(0, body({ items: [], page: 3, totalCount: 0 }))

      expect(wrapper.text()).toContain('아직 찜한 공고가 없습니다')
    })
  })

  describe('다시 들어오기·범위 밖', () => {
    it('[13] 다른 화면으로 갔다가 /watches로 다시 들어오면 다시 부른다', async () => {
      await mountAt('/watches')
      await answer(0)

      await router.push('/')
      await settle()
      await router.push('/watches')
      await settle()

      expect(calls()).toEqual([
        { page: 1, size: 8, sort: 'closeAt' },
        { page: 1, size: 8, sort: 'closeAt' },
      ])
    })

    // FR-PLAN-01.12로 바뀜: 포기하지 않은 카드에 「보드에서 보기」가 생겼다 (새 테스트는 WatchListView.giveUp.spec.js [5])
    // FR-MYPAGE-01.14 (디자이너 검수 2차)로 다시 바뀜: 줄마다 빼고 목록 위 작은 링크 하나만 둔다
    it('[14] 「보드에서 보기」는 목록 위에 하나뿐이다 (FR-MYPAGE-01.14로 바뀜)', async () => {
      await mountAt('/watches')
      await answer(0)

      expect(cards()).toHaveLength(3)
      expect(wrapper.text().match(/보드에서 보기/g)).toHaveLength(1)
    })
  })
})
