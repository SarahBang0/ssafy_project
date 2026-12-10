// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-MYPAGE-01.8(12/08): 확정 시안 C2 · C3에 맞춰 문구만 고쳤다 (「입찰 과정 보드」→「입찰 진행 보드」, 「마감 가까운 순 · N건」→「찜한 공고 N건」, 「~어요」→하십시오체). 동작 기대값은 그대로.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { h } from 'vue'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getWatches, saveBidMemo, unwatchBid, unwatchPreSpec } from '@/api/watches'
import WatchCard from '@/components/watch/WatchCard.vue'
import { deferred, stubVisualViewport, hold } from '@/components/watch/__tests__/watchTestHelpers'
import WatchListView from '@/views/WatchListView.vue'

// FR-WATCH-03.8 내 찜 카드 동작 (docs/tdd/FR-WATCH-03/FR-WATCH-03.8.md 케이스 1~11)
// 03.7 WatchListView.spec.js와 같은 방식: getWatches는 호출마다 테스트가 쥔 deferred를 돌려주고, 라우터는 실제 vue-router(메모리 기록),
// 카드·확인 창은 실제 WatchCard·ConfirmDialog다. 찜 API(해제·메모)만 목이다.
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  unwatchBid: vi.fn(),
  unwatchPreSpec: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const COLLECTED_AT = '2026-12-03T10:00:00+09:00'
const CONFIRM_MESSAGE = '찜을 해제하면 메모와 준비 체크리스트도 함께 지워집니다'
const UNWATCH_FAILED = '찜을 해제하지 못했습니다'
const WATCH_GONE = '찜이 해제된 공고입니다'

const bidNo = (n) => `R26BK${String(n).padStart(8, '0')}`

// 07 WatchItem (공고 찜). 제목으로 카드를 구분한다.
function watchItem(n, overrides = {}) {
  const closeAt = '2026-12-05T17:00:00+09:00'
  return {
    watchId: n,
    targetType: 'BID',
    bid: {
      bidNoticeNo: bidNo(n),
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

// 07 WatchItem (사전규격 찜)
function preSpecItem(n, overrides = {}) {
  const closeAt = '2026-12-04T10:00:00+09:00'
  return {
    watchId: n,
    targetType: 'PRE_SPEC',
    bid: null,
    preSpec: {
      preSpecNo: `R26BD${String(n).padStart(8, '0')}`,
      title: `찜한 사전규격 ${n}`,
      demandAgencyName: '○○공사',
      budgetAmount: 88000000,
      opinionCloseAt: closeAt,
      registeredAt: '2026-11-20T09:00:00+09:00',
      attachmentUrl: null,
      watched: true,
    },
    memo: null,
    stage: 'PRE_SPEC',
    gaveUpAt: null,
    closeAt,
    closed: false,
    canceled: false,
    fromPreSpec: false,
    ...overrides,
  }
}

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

let requests // getWatches 호출마다 하나씩 쌓이는 deferred (호출 순서대로)
let router
let wrapper

const calls = () => vi.mocked(getWatches).mock.calls.map(([params]) => params)
const url = () => router.currentRoute.value.fullPath

let pendingNavigations = 0

function createTestRouter() {
  const blank = { render: () => null }
  const testRouter = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: blank },
      { path: '/bids', name: 'bids', component: blank },
      { path: '/bids/:bidNo', name: 'bid-detail', component: blank },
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

async function settle() {
  await flushPromises()
  await vi.waitFor(() => expect(pendingNavigations).toBe(0))
  await flushPromises()
}

// v-dialog는 body 쪽 오버레이로 옮겨 그려지므로 화면은 문서에 붙이고, 창 안은 document.body에서 찾는다.
async function mountAt(path) {
  router = createTestRouter()
  await router.push('/')
  await router.push(path)
  await router.isReady()
  wrapper = mount(
    { render: () => h(RouterView) },
    { attachTo: document.body, global: { plugins: [router], stubs: { transition: false } } },
  )
  await settle()
}

beforeEach(() => {
  stubVisualViewport()
  requests = []
  vi.resetAllMocks()
  vi.mocked(getWatches).mockImplementation(() => {
    const pending = deferred()
    requests.push(pending)
    return pending.promise
  })
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
})

async function answer(index, response = body()) {
  await vi.waitFor(() =>
    expect(requests.length, `${index + 1}번째 getWatches 호출이 있어야 한다`).toBeGreaterThan(
      index,
    ),
  )
  requests[index].resolve(response)
  await settle()
}

const apiError = (code, status) => new ApiError({ code, message: `${code} 메시지`, status })

const cards = () => wrapper.findAllComponents(WatchCard)
const cardTitles = () => cards().map((card) => card.find('h3').text())
const unwatchButtonOf = (card) => card.findAll('button').find((b) => b.text().includes('찜 해제'))
const openUnwatch = async (cardIndex) => {
  await unwatchButtonOf(cards()[cardIndex]).trigger('click')
  await flushPromises()
}

// 확인 창 (jsdom에서는 닫혀도 요소가 남으므로 열림은 활성 표시로 본다)
const openDialog = () => document.body.querySelector('[role="dialog"].v-overlay--active')
const dialogButton = (text) =>
  [...(openDialog()?.querySelectorAll('button') ?? [])].find((b) => b.textContent.trim() === text)
const waitDialogOpen = async () => {
  await vi.waitFor(() => expect(openDialog()).not.toBeNull())
  await vi.waitFor(() => expect(openDialog().contains(document.activeElement)).toBe(true))
  await flushPromises()
}
const waitDialogClosed = () => vi.waitFor(() => expect(openDialog()).toBeNull())
const pressConfirm = async () => {
  dialogButton('해제').click()
  await flushPromises()
}
const pressCancel = async () => {
  dialogButton('취소').click()
  await flushPromises()
}
const pressEscape = async () => {
  openDialog()
    .querySelector('.v-overlay__content')
    .dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))
  await flushPromises()
}

// 카드 index번째에서 「수정」→ 글자 입력 → 「저장」
const buttonIn = (card, text) => card.findAll('button').find((b) => b.text() === text)
async function saveMemoIn(index, text) {
  const card = cards()[index]
  await buttonIn(card, '수정').trigger('click')
  await flushPromises()
  await card.find('textarea').setValue(text)
  await buttonIn(card, '저장').trigger('click')
  await flushPromises()
}

// FR-BID-02.25: 목록 한 쪽 8개로 고정해 요청에 size=8이 붙는다 (12/09 예진 지시 13-2)
describe('WatchListView 카드 동작 (FR-WATCH-03.8)', () => {
  describe('확인 창', () => {
    it('[1] 「♥ 찜 해제」를 누르면 확인 문구가 있는 창이 뜬다', async () => {
      await mountAt('/watches')
      await answer(0)

      await openUnwatch(0)
      await waitDialogOpen()

      expect(openDialog().textContent).toContain(CONFIRM_MESSAGE)
    })

    it('[1] 확인 창에는 「해제」·「취소」 버튼이 있다', async () => {
      await mountAt('/watches')
      await answer(0)

      await openUnwatch(0)
      await waitDialogOpen()

      expect(dialogButton('해제')).toBeTruthy()
      expect(dialogButton('취소')).toBeTruthy()
    })

    it('[1] 「♥ 찜 해제」만 누른 때에는 아직 해제 요청을 보내지 않는다', async () => {
      await mountAt('/watches')
      await answer(0)

      await openUnwatch(0)
      await waitDialogOpen()

      expect(unwatchBid).not.toHaveBeenCalled()
    })

    it.each([
      ['취소 버튼', pressCancel],
      ['Esc', pressEscape],
    ])('[2] %s을(를) 누르면 창이 닫히고 해제 요청은 없다', async (_label, dismiss) => {
      await mountAt('/watches')
      await answer(0)
      await openUnwatch(0)
      await waitDialogOpen()

      await dismiss()

      await waitDialogClosed()
      expect(unwatchBid).not.toHaveBeenCalled()
      expect(unwatchPreSpec).not.toHaveBeenCalled()
      expect(getWatches).toHaveBeenCalledTimes(1)
    })
  })

  describe('해제 요청과 다시 불러오기', () => {
    it('[3] 공고 카드에서 「해제」를 누르면 unwatchBid(공고번호)를 한 번 부른다', async () => {
      vi.mocked(unwatchBid).mockResolvedValue(null)
      await mountAt('/watches')
      await answer(0)

      await openUnwatch(1)
      await waitDialogOpen()
      await pressConfirm()

      expect(unwatchBid).toHaveBeenCalledTimes(1)
      expect(unwatchBid).toHaveBeenCalledWith(bidNo(2))
      expect(unwatchPreSpec).not.toHaveBeenCalled()
    })

    it('[3] 해제가 성공하면 같은 쪽(2쪽)으로 목록을 다시 부른다', async () => {
      vi.mocked(unwatchBid).mockResolvedValue(null)
      await mountAt('/watches?page=2')
      await answer(0, body({ items: [watchItem(21), watchItem(22)], page: 2, totalCount: 22 }))

      await openUnwatch(0)
      await waitDialogOpen()
      await pressConfirm()

      await vi.waitFor(() => expect(getWatches).toHaveBeenCalledTimes(2))
      expect(calls()).toEqual([
        { page: 2, size: 8, sort: 'closeAt' },
        { page: 2, size: 8, sort: 'closeAt' },
      ])
    })

    it('[3] 다시 부른 응답에는 해제한 카드가 없다', async () => {
      vi.mocked(unwatchBid).mockResolvedValue(null)
      await mountAt('/watches')
      await answer(0)

      await openUnwatch(1)
      await waitDialogOpen()
      await pressConfirm()
      await answer(1, body({ items: [watchItem(1), watchItem(3)], totalCount: 2 }))

      expect(cardTitles()).toEqual(['찜한 공고 1', '찜한 공고 3'])
      expect(wrapper.find('[data-testid="watch-count"]').text()).toBe('2건')
    })

    it('[4] 사전규격 카드에서 「해제」를 누르면 unwatchPreSpec(사전규격번호)를 한 번 부른다', async () => {
      vi.mocked(unwatchPreSpec).mockResolvedValue(null)
      await mountAt('/watches')
      await answer(0, body({ items: [watchItem(1), preSpecItem(2)] }))

      await openUnwatch(1)
      await waitDialogOpen()
      await pressConfirm()

      expect(unwatchPreSpec).toHaveBeenCalledTimes(1)
      expect(unwatchPreSpec).toHaveBeenCalledWith('R26BD00000002')
      expect(unwatchBid).not.toHaveBeenCalled()
    })

    it('[4] 사전규격 해제가 성공하면 같은 쪽으로 목록을 다시 부른다', async () => {
      vi.mocked(unwatchPreSpec).mockResolvedValue(null)
      await mountAt('/watches')
      await answer(0, body({ items: [watchItem(1), preSpecItem(2)] }))

      await openUnwatch(1)
      await waitDialogOpen()
      await pressConfirm()

      await vi.waitFor(() => expect(getWatches).toHaveBeenCalledTimes(2))
      expect(calls()).toEqual([
        { page: 1, size: 8, sort: 'closeAt' },
        { page: 1, size: 8, sort: 'closeAt' },
      ])
    })
  })

  describe('경계', () => {
    it('[5] 마지막 쪽의 마지막 한 장을 해제하면 다시 부른 빈 응답이 앞 쪽(?page=1)으로 옮긴다', async () => {
      vi.mocked(unwatchBid).mockResolvedValue(null)
      await mountAt('/watches?page=2')
      await answer(0, body({ items: [watchItem(21)], page: 2, totalCount: 21 }))

      await openUnwatch(0)
      await waitDialogOpen()
      await pressConfirm()
      await answer(1, body({ items: [], page: 2, totalCount: 20 }))

      expect(url()).toBe('/watches?page=1')
    })

    it('[5] 쪽이 옮겨지면 1쪽을 불러온다', async () => {
      vi.mocked(unwatchBid).mockResolvedValue(null)
      await mountAt('/watches?page=2')
      await answer(0, body({ items: [watchItem(21)], page: 2, totalCount: 21 }))

      await openUnwatch(0)
      await waitDialogOpen()
      await pressConfirm()
      await answer(1, body({ items: [], page: 2, totalCount: 20 }))

      expect(calls()).toEqual([
        { page: 2, size: 8, sort: 'closeAt' },
        { page: 2, size: 8, sort: 'closeAt' },
        { page: 1, size: 8, sort: 'closeAt' },
      ])
    })

    it('[6] 해제 요청이 끝나기 전에는 그 카드의 「♥ 찜 해제」가 잠긴다', async () => {
      const request = hold(vi.mocked(unwatchBid))
      await mountAt('/watches')
      await answer(0)

      await openUnwatch(0)
      await waitDialogOpen()
      await pressConfirm()

      expect(unwatchBid).toHaveBeenCalledTimes(1)
      expect(unwatchButtonOf(cards()[0]).element.disabled).toBe(true)
      request.resolve(null)
    })

    it('[6] 「해제」를 연달아 두 번 눌러도 요청은 한 번만 나간다', async () => {
      const request = hold(vi.mocked(unwatchBid))
      await mountAt('/watches')
      await answer(0)
      await openUnwatch(0)
      await waitDialogOpen()

      const confirm = dialogButton('해제')
      confirm.click()
      confirm.click()
      await flushPromises()

      expect(unwatchBid).toHaveBeenCalledTimes(1)
      request.resolve(null)
    })

    it('[6] 요청 중에 「♥ 찜 해제」를 다시 눌러도 새 창이 뜨지 않고 요청은 한 번이다', async () => {
      const request = hold(vi.mocked(unwatchBid))
      await mountAt('/watches')
      await answer(0)
      await openUnwatch(0)
      await waitDialogOpen()
      await pressConfirm()
      await waitDialogClosed()

      await openUnwatch(0)

      expect(openDialog()).toBeNull()
      expect(unwatchBid).toHaveBeenCalledTimes(1)
      request.resolve(null)
    })

    it('[11] 한 카드의 해제 요청 중에도 다른 카드의 「♥ 찜 해제」는 잠기지 않는다', async () => {
      const request = hold(vi.mocked(unwatchBid))
      await mountAt('/watches')
      await answer(0)
      await openUnwatch(0)
      await waitDialogOpen()
      await pressConfirm()

      expect(unwatchButtonOf(cards()[0]).element.disabled).toBe(true)
      expect(unwatchButtonOf(cards()[1]).element.disabled).toBe(false)
      expect(unwatchButtonOf(cards()[2]).element.disabled).toBe(false)
      request.resolve(null)
    })

    it('[11] 한 카드의 해제 요청 중에 다른 카드의 「♥ 찜 해제」를 누르면 확인 창이 뜬다', async () => {
      const request = hold(vi.mocked(unwatchBid))
      await mountAt('/watches')
      await answer(0)
      await openUnwatch(0)
      await waitDialogOpen()
      await pressConfirm()
      await waitDialogClosed()

      await openUnwatch(1)

      await waitDialogOpen()
      expect(openDialog().textContent).toContain(CONFIRM_MESSAGE)
      request.resolve(null)
    })
  })

  describe('해제 실패', () => {
    it('[7] 해제 요청이 실패하면 그 카드에 「찜을 해제하지 못했습니다」가 보인다', async () => {
      vi.mocked(unwatchBid).mockRejectedValue(apiError('INTERNAL_ERROR', 500))
      await mountAt('/watches')
      await answer(0)

      await openUnwatch(1)
      await waitDialogOpen()
      await pressConfirm()
      await flushPromises()

      expect(cards()[1].text()).toContain(UNWATCH_FAILED)
      expect(cards()[0].text()).not.toContain(UNWATCH_FAILED)
      expect(cards()[2].text()).not.toContain(UNWATCH_FAILED)
    })

    it('[7] 해제 요청이 실패하면 카드는 그대로 있고 목록을 다시 부르지 않는다', async () => {
      vi.mocked(unwatchBid).mockRejectedValue(apiError('INTERNAL_ERROR', 500))
      await mountAt('/watches')
      await answer(0)

      await openUnwatch(1)
      await waitDialogOpen()
      await pressConfirm()
      await flushPromises()

      expect(cardTitles()).toEqual(['찜한 공고 1', '찜한 공고 2', '찜한 공고 3'])
      expect(getWatches).toHaveBeenCalledTimes(1)
    })
  })

  describe('메모', () => {
    it('[8] 메모 저장이 성공하면 목록을 다시 부르지 않는다', async () => {
      vi.mocked(saveBidMemo).mockResolvedValue({ memo: '새 메모' })
      await mountAt('/watches')
      await answer(0)

      await saveMemoIn(1, '새 메모')

      expect(saveBidMemo).toHaveBeenCalledWith(bidNo(2), '새 메모')
      expect(getWatches).toHaveBeenCalledTimes(1)
    })

    it('[8] 메모 저장이 성공하면 그 카드의 메모만 바뀐다', async () => {
      vi.mocked(saveBidMemo).mockResolvedValue({ memo: '새 메모' })
      await mountAt('/watches')
      await answer(0)

      await saveMemoIn(1, '새 메모')

      expect(cards()[1].text()).toContain('메모: 새 메모')
      expect(cards()[0].text()).toContain('메모 없음')
      expect(cards()[2].text()).toContain('메모 없음')
    })

    it('[9] 메모 저장이 404 WATCH_NOT_FOUND이면 목록을 같은 쪽으로 다시 부른다', async () => {
      vi.mocked(saveBidMemo).mockRejectedValue(apiError('WATCH_NOT_FOUND', 404))
      await mountAt('/watches')
      await answer(0)

      await saveMemoIn(1, '새 메모')

      await vi.waitFor(() => expect(getWatches).toHaveBeenCalledTimes(2))
      expect(calls()).toEqual([
        { page: 1, size: 8, sort: 'closeAt' },
        { page: 1, size: 8, sort: 'closeAt' },
      ])
    })

    it('[9] 다시 불러와 카드가 사라진 뒤에도 목록 위에 「찜이 해제된 공고입니다」가 남는다', async () => {
      vi.mocked(saveBidMemo).mockRejectedValue(apiError('WATCH_NOT_FOUND', 404))
      await mountAt('/watches')
      await answer(0)

      await saveMemoIn(1, '새 메모')
      await answer(1, body({ items: [watchItem(1), watchItem(3)], totalCount: 2 }))

      expect(cardTitles()).toEqual(['찜한 공고 1', '찜한 공고 3'])
      expect(wrapper.text()).toContain(WATCH_GONE)
    })
  })

  describe('제목 링크', () => {
    it('[10] 공고 카드의 제목 링크를 누르면 /bids/{공고번호} 상세로 간다', async () => {
      await mountAt('/watches')
      await answer(0)

      await cards()[1].find('a').trigger('click')

      await vi.waitFor(() => expect(router.currentRoute.value.path).toBe(`/bids/${bidNo(2)}`))
    })
  })
})
