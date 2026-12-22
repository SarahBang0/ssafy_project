// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { unwatchBid, watchBid } from '@/api/watches'
import SearchResultList from '@/components/SearchResultList.vue'
import {
  confirmRemove,
  heartOf,
  hold,
  loginAs,
  messageOf,
  LOGIN_DIALOG_TITLE,
  stubVisualViewport,
  waitLoginDialogText,
} from '@/components/watch/__tests__/watchTestHelpers'

// FR-BID-02.22(12/08): 검색 결과가 카드에서 줄로 바뀌어 .bid-card → .bid-row (선택자만 고침)
// FR-WATCH-01.7 검색 결과 하트 연결 (docs/tdd/FR-WATCH-01/FR-WATCH-01.7.md 케이스 4·5·7·8·9·10·14).
// 찜 API 모듈은 목이고, 요청마다 손에 쥔 deferred를 돌려주고 테스트가 원하는 때 푼다.
vi.mock('@/api/watches', () => ({
  watchBid: vi.fn(),
  unwatchBid: vi.fn(),
  watchPreSpec: vi.fn(),
  unwatchPreSpec: vi.fn(),
}))

const NOW = new Date('2026-12-03T10:00:00+09:00')
const NO_1 = 'R26BK00000001'
const LABEL_OFF = '찜하기'
const LABEL_ON = '찜 해제'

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

const serverError = () =>
  new ApiError({ code: 'INTERNAL_ERROR', message: '서버 메시지', status: 500 })

let router
let wrapper

beforeEach(async () => {
  vi.resetAllMocks()
  stubVisualViewport()
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids/:bidNo', component: { template: '<div />' } },
      { path: '/login', component: { template: '<div />' } },
    ],
  })
  router.push('/')
  await router.isReady()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
})

function mountList(items) {
  wrapper = mount(SearchResultList, {
    props: { items, totalCount: items.length, status: 'ready', now: NOW },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  return wrapper
}

const cards = (w) => w.findAll('.bid-row')
const labelOf = (card) => heartOf(card).attributes('aria-label')

async function press(card) {
  await heartOf(card).trigger('click')
  await flushPromises()
}

describe('FR-WATCH-01.7 SearchResultList 하트 연결', () => {
  it('[9] 로그인 상태에서 카드 하트를 누르면 watchBid가 그 공고번호로 한 번 불린다', async () => {
    loginAs()
    hold(watchBid)
    const w = mountList([bid(1), bid(2)])

    await press(cards(w)[0])

    expect(watchBid).toHaveBeenCalledTimes(1)
    expect(watchBid).toHaveBeenCalledWith(NO_1)
    expect(unwatchBid).not.toHaveBeenCalled()
  })

  it('[9] 누른 카드의 하트가 채워지고 다른 카드는 그대로다', async () => {
    loginAs()
    hold(watchBid)
    const w = mountList([bid(1), bid(2)])

    await press(cards(w)[0])

    expect(labelOf(cards(w)[0])).toBe(LABEL_ON)
    expect(heartOf(cards(w)[0]).find('svg.lucide-heart[fill="currentColor"]').exists()).toBe(true)
    expect(labelOf(cards(w)[1])).toBe(LABEL_OFF)
  })

  it('[9] 찜한 카드의 하트를 누르면 unwatchBid가 불리고 빈 하트로 바뀐다', async () => {
    loginAs()
    hold(unwatchBid)
    const w = mountList([bid(1, { watched: true }), bid(2)])

    await press(cards(w)[0])
    await confirmRemove()

    expect(unwatchBid).toHaveBeenCalledWith(NO_1)
    expect(watchBid).not.toHaveBeenCalled()
    expect(labelOf(cards(w)[0])).toBe(LABEL_OFF)
  })

  it('[4] 찜이 실패하면 하트가 되돌아가고 누른 카드 옆에만 「찜하지 못했습니다」가 보인다', async () => {
    loginAs()
    const request = hold(watchBid)
    const w = mountList([bid(1), bid(2)])
    await press(cards(w)[0])

    request.reject(serverError())
    await flushPromises()

    expect(labelOf(cards(w)[0])).toBe(LABEL_OFF)
    expect(messageOf(cards(w)[0])).toBe('찜하지 못했습니다')
    expect(messageOf(cards(w)[1])).toBe('')
  })

  it('[4] 실패 문구가 보이는 하트를 다시 누르면 문구가 사라진다', async () => {
    loginAs()
    const first = hold(watchBid)
    const w = mountList([bid(1), bid(2)])
    await press(cards(w)[0])
    first.reject(serverError())
    await flushPromises()
    hold(watchBid)

    await press(cards(w)[0])

    expect(messageOf(cards(w)[0])).toBe('')
  })

  it('[5] 비로그인이 하트를 누르면 찜 요청은 없고 「로그인하면 찜할 수 있습니다」 창이 열린다', async () => {
    const w = mountList([bid(1), bid(2)])

    await press(cards(w)[0])

    expect(watchBid).not.toHaveBeenCalled()
    expect(labelOf(cards(w)[0])).toBe(LABEL_OFF)
    expect(await waitLoginDialogText()).toContain(LOGIN_DIALOG_TITLE)
  })

  it('[7] 요청 중에는 누른 카드의 하트가 aria-busy="true"이고 끝나면 아니다', async () => {
    loginAs()
    const request = hold(watchBid)
    const w = mountList([bid(1), bid(2)])

    await press(cards(w)[0])
    expect(heartOf(cards(w)[0]).attributes('aria-busy')).toBe('true')
    expect(heartOf(cards(w)[1]).attributes('aria-busy')).not.toBe('true')

    request.resolve({ watchId: 1, stage: 'NOTICE' })
    await flushPromises()

    expect(heartOf(cards(w)[0]).attributes('aria-busy')).not.toBe('true')
  })

  it('[8] 하트를 눌러도 라우터 이동이 없다 (하트는 제목 링크 안에 있지 않다)', async () => {
    loginAs()
    hold(watchBid)
    const w = mountList([bid(1), bid(2)])

    await press(cards(w)[0])

    expect(router.currentRoute.value.fullPath).toBe('/')
    expect(heartOf(cards(w)[0]).element.closest('a')).toBeNull()
  })

  it('[10] 하트를 바꾼 뒤 items가 새로 오면(페이지·필터를 바꿔 다시 불러옴) 서버 값으로 덮인다', async () => {
    loginAs()
    hold(watchBid)
    const w = mountList([bid(1), bid(2)])
    await press(cards(w)[0])
    expect(labelOf(cards(w)[0])).toBe(LABEL_ON)

    await w.setProps({ items: [bid(1), bid(2)] }) // 서버는 여전히 watched=false
    await flushPromises()

    expect(labelOf(cards(w)[0])).toBe(LABEL_OFF)
  })

  it('[10] 서버가 watched true로 다시 주면 찬 하트로 덮인다', async () => {
    loginAs()
    hold(unwatchBid)
    const w = mountList([bid(1, { watched: true }), bid(2)])
    await press(cards(w)[0])
    await confirmRemove()
    expect(labelOf(cards(w)[0])).toBe(LABEL_OFF)

    await w.setProps({ items: [bid(1, { watched: true }), bid(2)] })
    await flushPromises()

    expect(labelOf(cards(w)[0])).toBe(LABEL_ON)
  })

  it('[14] 하트를 눌러도 목록은 retry·reset-filter·first-page·toggle-watch 이벤트를 올리지 않는다 (옛 「아무 일 없음」 중 이벤트 부분)', async () => {
    loginAs()
    hold(watchBid)
    const w = mountList([bid(1), bid(2, { watched: true })])
    hold(unwatchBid)

    await press(cards(w)[0])
    await press(cards(w)[1])
    await confirmRemove()

    // 눌림(click)은 DOM 이벤트가 뿌리에서 잡힌 것이라 뺀다
    const names = Object.keys(w.emitted()).filter((name) => name !== 'click')
    expect(names).toEqual([])
  })
})
