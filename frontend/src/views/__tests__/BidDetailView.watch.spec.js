// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getBidDetail } from '@/api/bids'
import { BID_DETAIL_MOCK } from '@/api/mocks/bidDetail'
import { unwatchBid, watchBid } from '@/api/watches'
import {
  confirmRemove,
  deferred,
  hold,
  loginAs,
  messageOf,
  LOGIN_DIALOG_TITLE,
  stubVisualViewport,
  waitLoginDialogText,
} from '@/components/watch/__tests__/watchTestHelpers'
import { useAuthStore } from '@/stores/auth'
import BidDetailView from '@/views/BidDetailView.vue'

// FR-WATCH-01.7 상세 하트(찜하기) 연결과 로그인 상태 변화 (docs/tdd/FR-WATCH-01/FR-WATCH-01.7.md 케이스 3·4·5·7·8·11·12).
vi.mock('@/api/bids')
vi.mock('@/api/watches', () => ({
  watchBid: vi.fn(),
  unwatchBid: vi.fn(),
  watchPreSpec: vi.fn(),
  unwatchPreSpec: vi.fn(),
}))

const NO = 'R26BK01736987'
const PATH = `/bids/${NO}`
const detail = (overrides = {}) => ({ ...BID_DETAIL_MOCK, ...overrides })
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
const header = (w) => w.find('.bid-detail-header')

async function press(w) {
  await watchButton(w).trigger('click')
  await flushPromises()
}

describe('FR-WATCH-01.7 BidDetailView 찜하기 연결', () => {
  it('[11] 로그인 상태에서 「찜하기」를 누르면 watchBid가 공고번호로 한 번 불리고 버튼이 「찜함」이 된다', async () => {
    loginAs()
    vi.mocked(getBidDetail).mockResolvedValue(detail({ watched: false }))
    hold(watchBid)
    const w = await mountDetail()

    await press(w)

    expect(watchBid).toHaveBeenCalledTimes(1)
    expect(watchBid).toHaveBeenCalledWith(NO)
    expect(watchButton(w).text()).toBe('찜함')
  })

  it('[11] 「찜함」을 누르면 unwatchBid가 불리고 「찜하기」로 돌아온다', async () => {
    loginAs()
    vi.mocked(getBidDetail).mockResolvedValue(detail({ watched: true }))
    hold(unwatchBid)
    const w = await mountDetail()

    await press(w)
    await confirmRemove()

    expect(unwatchBid).toHaveBeenCalledWith(NO)
    expect(watchBid).not.toHaveBeenCalled()
    expect(watchButton(w).text()).toBe('찜하기')
  })

  it('[3] 서버 상세 watched가 true면 처음부터 「찜함」(찬 하트)으로 그려진다', async () => {
    vi.mocked(getBidDetail).mockResolvedValue(detail({ watched: true }))

    const w = await mountDetail()

    expect(watchButton(w).text()).toBe('찜함')
    expect(watchButton(w).find('svg.lucide-heart[fill="currentColor"]').exists()).toBe(true)
  })

  it('[11] 찜이 실패하면 버튼이 「찜하기」로 되돌아가고 헤더 하트 옆에 「찜하지 못했습니다」가 보인다', async () => {
    loginAs()
    vi.mocked(getBidDetail).mockResolvedValue(detail({ watched: false }))
    const request = hold(watchBid)
    const w = await mountDetail()
    await press(w)

    request.reject(serverError())
    await flushPromises()

    expect(watchButton(w).text()).toBe('찜하기')
    expect(messageOf(header(w))).toBe('찜하지 못했습니다')
  })

  it('[4] 해제가 실패하면 헤더 하트 옆에 「찜을 해제하지 못했습니다」가 보인다', async () => {
    loginAs()
    vi.mocked(getBidDetail).mockResolvedValue(detail({ watched: true }))
    const request = hold(unwatchBid)
    const w = await mountDetail()
    await press(w)
    await confirmRemove()

    request.reject(serverError())
    await flushPromises()

    expect(messageOf(header(w))).toBe('찜을 해제하지 못했습니다')
  })

  it('[4] 찜 요청이 404 BID_NOT_FOUND면 「찾을 수 없는 공고입니다」가 보인다', async () => {
    loginAs()
    vi.mocked(getBidDetail).mockResolvedValue(detail({ watched: false }))
    const request = hold(watchBid)
    const w = await mountDetail()
    await press(w)

    request.reject(new ApiError({ code: 'BID_NOT_FOUND', message: '서버 메시지', status: 404 }))
    await flushPromises()

    expect(messageOf(header(w))).toBe('찾을 수 없는 공고입니다')
  })

  it('[4] 실패 문구가 보일 때 찜 버튼을 다시 누르면 문구가 사라진다', async () => {
    loginAs()
    vi.mocked(getBidDetail).mockResolvedValue(detail({ watched: false }))
    const first = hold(watchBid)
    const w = await mountDetail()
    await press(w)
    first.reject(serverError())
    await flushPromises()
    hold(watchBid)

    await press(w)

    expect(messageOf(header(w))).toBe('')
  })

  it('[5] 비로그인이 「찜하기」를 누르면 찜 요청은 없고 「로그인하면 찜할 수 있습니다」 창이 열린다', async () => {
    vi.mocked(getBidDetail).mockResolvedValue(detail({ watched: false }))
    const w = await mountDetail()

    await press(w)

    expect(watchBid).not.toHaveBeenCalled()
    expect(watchButton(w).text()).toBe('찜하기')
    expect(await waitLoginDialogText()).toContain(LOGIN_DIALOG_TITLE)
  })

  it('[7] 요청 중에는 찜 버튼이 aria-busy="true"이고 끝나면 아니다', async () => {
    loginAs()
    vi.mocked(getBidDetail).mockResolvedValue(detail({ watched: false }))
    const request = hold(watchBid)
    const w = await mountDetail()

    await press(w)
    expect(watchButton(w).attributes('aria-busy')).toBe('true')

    request.resolve({ watchId: 1, stage: 'NOTICE' })
    await flushPromises()

    expect(watchButton(w).attributes('aria-busy')).not.toBe('true')
  })

  it('[8] 찜 버튼을 눌러도 라우터 이동이 없다', async () => {
    loginAs()
    vi.mocked(getBidDetail).mockResolvedValue(detail({ watched: false }))
    hold(watchBid)
    const w = await mountDetail()

    await press(w)

    expect(router.currentRoute.value.fullPath).toBe(PATH)
  })
})

describe('FR-WATCH-01.7 BidDetailView 로그인 상태가 바뀌면 다시 불러온다', () => {
  // 로그인 상태에서 시작하는지(startLoggedIn)와 상태를 바꾸는 동작
  it.each([
    ['로그인', false, () => loginAs(2)],
    ['로그아웃(auth.logout)', true, () => useAuthStore().logout()],
    ['세션 만료(auth.clear)', true, () => useAuthStore().clear()],
  ])('[12] %s 뒤에는 같은 공고번호로 상세를 다시 부른다', async (_name, startLoggedIn, change) => {
    if (startLoggedIn) loginAs()
    vi.mocked(getBidDetail).mockResolvedValue(detail())
    await mountDetail()
    expect(getBidDetail).toHaveBeenCalledTimes(1)

    await change()
    await flushPromises()

    expect(getBidDetail).toHaveBeenCalledTimes(2)
    expect(getBidDetail).toHaveBeenLastCalledWith(NO)
  })

  it('[12] 로그인해서 다시 받은 상세의 watched가 하트에 그대로 반영된다', async () => {
    const second = deferred()
    vi.mocked(getBidDetail)
      .mockResolvedValueOnce(detail({ watched: false }))
      .mockReturnValueOnce(second.promise)
    const w = await mountDetail()
    expect(watchButton(w).text()).toBe('찜하기')

    loginAs()
    await flushPromises()
    second.resolve(detail({ watched: true }))
    await flushPromises()

    expect(watchButton(w).text()).toBe('찜함')
  })

  it('[12] 로그아웃하면 이전 사용자가 누른 하트가 남지 않고 다시 받은 서버 값으로 보인다', async () => {
    loginAs()
    const second = deferred()
    vi.mocked(getBidDetail)
      .mockResolvedValueOnce(detail({ watched: false }))
      .mockReturnValueOnce(second.promise)
    hold(watchBid)
    const w = await mountDetail()
    await press(w)
    expect(watchButton(w).text()).toBe('찜함')

    useAuthStore().clear()
    await flushPromises()
    second.resolve(detail({ watched: false }))
    await flushPromises()

    expect(watchButton(w).text()).toBe('찜하기')
  })
})
