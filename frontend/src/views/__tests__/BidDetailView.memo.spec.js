import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getBidDetail } from '@/api/bids'
import { BID_DETAIL_MOCK } from '@/api/mocks/bidDetail'
import { saveBidMemo, unwatchBid, watchBid } from '@/api/watches'
import BidAgencyCard from '@/components/biddetail/BidAgencyCard.vue'
import WatchMemoLine from '@/components/watch/WatchMemoLine.vue'
import {
  confirmRemove,
  deferred,
  hold,
  loginAs,
  stubVisualViewport,
} from '@/components/watch/__tests__/watchTestHelpers'
import { useAuthStore } from '@/stores/auth'
import BidDetailView from '@/views/BidDetailView.vue'

// FR-WATCH-02.3 공고 상세에 메모 (docs/tdd/FR-WATCH-02/FR-WATCH-02.3.md 케이스 1~9, 10은 수동).
// 상세 응답의 memo는 목으로 준다 (백엔드 01.4가 채운다).
vi.mock('@/api/bids')
vi.mock('@/api/watches', () => ({
  watchBid: vi.fn(),
  unwatchBid: vi.fn(),
  watchPreSpec: vi.fn(),
  unwatchPreSpec: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const NO = 'R26BK01736987'
const PATH = `/bids/${NO}`
const MEMO = '회의 전 확인'
const detail = (overrides = {}) => ({ ...BID_DETAIL_MOCK, ...overrides })
const watchedDetail = (overrides = {}) => detail({ watched: true, memo: MEMO, ...overrides })
const serverError = () =>
  new ApiError({ code: 'INTERNAL_ERROR', message: '서버 메시지', status: 500 })

let router
let wrapper

beforeEach(() => {
  vi.resetAllMocks()
  stubVisualViewport()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
})

async function mountDetail() {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/bids', component: { template: '<div />' } },
      { path: '/bids/:bidNo', component: BidDetailView },
      { path: '/login', component: { template: '<div />' } },
    ],
  })
  await router.push(PATH)
  await router.isReady()
  wrapper = mount(BidDetailView, { global: { plugins: [router] }, attachTo: document.body })
  await flushPromises()
  return wrapper
}

const watchButton = (w) => w.find('.bid-detail-header__watch')
const memoLine = (w) => w.findComponent(WatchMemoLine)

// 메모 줄의 글자 (줄이 없으면 이유를 알 수 있게 실패한다)
function memoText(w) {
  expect(memoLine(w).exists(), '헤더 아래에 메모 줄(WatchMemoLine)이 있어야 한다').toBe(true)
  return memoLine(w).get('.watch-memo-text').text()
}

async function press(w) {
  await watchButton(w).trigger('click')
  await flushPromises()
}

// 메모 줄에서 「수정」 → 글자 입력 → 「저장」
async function editMemo(w, value) {
  const line = memoLine(w)
  expect(line.exists(), '헤더 아래에 메모 줄(WatchMemoLine)이 있어야 한다').toBe(true)
  await line
    .findAll('button')
    .find((b) => b.text() === '수정')
    .trigger('click')
  await flushPromises()
  await line.find('textarea').setValue(value)
  await line
    .findAll('button')
    .find((b) => b.text() === '저장')
    .trigger('click')
  await flushPromises()
}

describe('FR-WATCH-02.3 BidDetailView 메모 줄', () => {
  // FR-BID-01.66 2차-5: 메모는 기관 카드 다음 상자이고 내용에 「메모: 」 머리말이 없다
  it('[1] 상세 watched가 true이면 요약 상자 앞에 「회의 전 확인」 메모 상자가 보이고 공고번호와 메모가 넘어간다', async () => {
    vi.mocked(getBidDetail).mockResolvedValue(watchedDetail())

    const w = await mountDetail()

    expect(memoText(w)).toBe(MEMO)
    // 기관 카드(이 테스트에서는 받지 못해 빈 자리) → 메모 → 요약 상자 순서
    const agency = w.findComponent(BidAgencyCard).element
    expect(
      agency.compareDocumentPosition(memoLine(w).element) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()
    expect(memoLine(w).element.nextElementSibling.classList).toContain('bid-detail-summary')
    expect(memoLine(w).props()).toMatchObject({ kind: 'BID', number: NO, memo: MEMO })
  })

  it('[2] 상세 watched가 false이면 메모 줄이 없다', async () => {
    vi.mocked(getBidDetail).mockResolvedValue(detail({ watched: false }))

    const w = await mountDetail()

    expect(memoLine(w).exists()).toBe(false)
  })

  it('[3] 메모를 저장하면 줄이 서버가 돌려준 메모로 바뀌고 상세는 다시 부르지 않는다', async () => {
    loginAs()
    vi.mocked(getBidDetail).mockResolvedValue(watchedDetail())
    vi.mocked(saveBidMemo).mockResolvedValue({ memo: '새 메모' })
    const w = await mountDetail()

    await editMemo(w, '새 메모')

    expect(saveBidMemo).toHaveBeenCalledWith(NO, '새 메모')
    expect(memoText(w)).toBe('새 메모')
    expect(getBidDetail).toHaveBeenCalledTimes(1)
  })

  it('[4] 하트로 해제하면 메모 줄이 사라진다', async () => {
    loginAs()
    vi.mocked(getBidDetail).mockResolvedValue(watchedDetail())
    vi.mocked(unwatchBid).mockResolvedValue(null)
    const w = await mountDetail()
    expect(memoText(w)).toBe(MEMO)

    await press(w)
    await confirmRemove()

    expect(unwatchBid).toHaveBeenCalledWith(NO)
    expect(memoLine(w).exists()).toBe(false)
  })

  it('[5] 해제가 성공한 뒤 다시 찜하면 원래 메모가 있었어도 「메모 없음」이다', async () => {
    loginAs()
    vi.mocked(getBidDetail).mockResolvedValue(watchedDetail())
    vi.mocked(unwatchBid).mockResolvedValue(null)
    vi.mocked(watchBid).mockResolvedValue({ watchId: 1, stage: 'NOTICE' })
    const w = await mountDetail()
    await press(w)
    await confirmRemove()

    await press(w)

    expect(watchBid).toHaveBeenCalledWith(NO)
    expect(memoText(w)).toContain('메모 없음')
  })

  // 찜 응답이 오기 전(누르자마자)과 온 뒤 모두
  it.each([
    ['응답 전', false],
    ['응답 후', true],
  ])('[6] watched false에서 찜한 직후(%s)에는 「메모 없음」이다', async (_name, settle) => {
    loginAs()
    vi.mocked(getBidDetail).mockResolvedValue(detail({ watched: false, memo: null }))
    const request = hold(watchBid)
    const w = await mountDetail()
    await press(w)
    if (settle) {
      request.resolve({ watchId: 1, stage: 'NOTICE' })
      await flushPromises()
    }

    expect(memoText(w)).toContain('메모 없음')
  })

  it('[7] 찜이 실패해 되돌아가면 메모 줄이 없다', async () => {
    loginAs()
    vi.mocked(getBidDetail).mockResolvedValue(detail({ watched: false, memo: null }))
    const request = hold(watchBid)
    const w = await mountDetail()
    await press(w)

    request.reject(serverError())
    await flushPromises()

    expect(memoLine(w).exists()).toBe(false)
  })

  it('[7] 해제가 실패해 되돌아가면 원래 메모가 「회의 전 확인」 그대로 보인다', async () => {
    loginAs()
    vi.mocked(getBidDetail).mockResolvedValue(watchedDetail())
    const request = hold(unwatchBid)
    const w = await mountDetail()
    await press(w)
    await confirmRemove()

    request.reject(serverError())
    await flushPromises()

    expect(memoText(w)).toBe(MEMO)
  })

  it('[8] 메모 저장이 404 WATCH_NOT_FOUND면 상세를 다시 불러 서버가 watched false를 주면 하트가 비고 메모 줄이 없다', async () => {
    loginAs()
    vi.mocked(getBidDetail)
      .mockResolvedValueOnce(watchedDetail())
      .mockResolvedValueOnce(detail({ watched: false, memo: null }))
    vi.mocked(saveBidMemo).mockRejectedValue(
      new ApiError({ code: 'WATCH_NOT_FOUND', message: '서버 메시지', status: 404 }),
    )
    const w = await mountDetail()

    await editMemo(w, '새 메모')

    expect(getBidDetail).toHaveBeenCalledTimes(2)
    expect(watchButton(w).text()).toBe('찜하기')
    expect(memoLine(w).exists()).toBe(false)
  })

  it('[9] 로그인 상태가 바뀌어 상세를 다시 불러오면 새 응답의 메모가 보인다', async () => {
    loginAs()
    const second = deferred()
    vi.mocked(getBidDetail)
      .mockResolvedValueOnce(watchedDetail())
      .mockReturnValueOnce(second.promise)
    const w = await mountDetail()
    expect(memoText(w)).toBe(MEMO)

    useAuthStore().clear()
    await flushPromises()
    second.resolve(watchedDetail({ memo: '다른 메모' }))
    await flushPromises()

    expect(memoText(w)).toBe('다른 메모')
  })
})
