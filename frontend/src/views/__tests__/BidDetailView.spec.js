// FR-BID-03.13 (디자인 시안 v2): 상세 화면 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getBidDetail } from '@/api/bids'
import { BID_DETAIL_MOCK } from '@/api/mocks/bidDetail'
import BidDetailHeader from '@/components/BidDetailHeader.vue'
import BidDetailInfo from '@/components/BidDetailInfo.vue'
import BidDetailState from '@/components/BidDetailState.vue'
import BidDetailSummary from '@/components/BidDetailSummary.vue'
import BidAiSummary from '@/components/biddetail/BidAiSummary.vue'
import BidChanges from '@/components/biddetail/BidChanges.vue'
import { useChatStore } from '@/stores/chat'
import BidDetailView from '@/views/BidDetailView.vue'
import { stubVisualViewport } from '@/components/watch/__tests__/watchTestHelpers'

vi.mock('@/api/bids')

const FIXED_NOW = new Date('2026-12-01T09:00:00+09:00')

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

const apiError = (code, status) => new ApiError({ code, message: '서버 메시지', status })

async function mountAt(path) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/bids/:bidNo', component: BidDetailView }],
  })
  await router.push(path)
  await router.isReady()
  const wrapper = mount(BidDetailView, { global: { plugins: [router] } })
  return { wrapper, router }
}

const state = (wrapper) => wrapper.findComponent(BidDetailState)
const contentFound = (wrapper) =>
  wrapper.findComponent(BidDetailHeader).exists() ||
  wrapper.findComponent(BidDetailSummary).exists() ||
  wrapper.findComponent(BidDetailInfo).exists()

describe('BidDetailView (FR-BID-03.12)', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    vi.setSystemTime(FIXED_NOW)
    vi.mocked(getBidDetail).mockReset()
  })

  afterEach(() => {
    vi.useRealTimers()
    vi.unstubAllGlobals()
  })

  it('[2] 들어오면 공고번호로 한 번 부르고, 응답 전에는 로딩이다', async () => {
    const pending = deferred()
    vi.mocked(getBidDetail).mockReturnValue(pending.promise)

    const { wrapper } = await mountAt('/bids/R26BK01736987')
    await flushPromises()

    expect(getBidDetail).toHaveBeenCalledTimes(1)
    expect(getBidDetail).toHaveBeenCalledWith('R26BK01736987')
    expect(state(wrapper).props('status')).toBe('loading')
    expect(contentFound(wrapper)).toBe(false)
  })

  it('[3] 성공하면 세 조각이 응답 객체를 받고, now는 부른 시각이다', async () => {
    vi.mocked(getBidDetail).mockResolvedValue(BID_DETAIL_MOCK)

    const { wrapper } = await mountAt('/bids/R26BK01736987')
    await flushPromises()

    expect(wrapper.findComponent(BidDetailHeader).props('bid')).toBe(BID_DETAIL_MOCK)
    expect(wrapper.findComponent(BidDetailSummary).props('bid')).toBe(BID_DETAIL_MOCK)
    expect(wrapper.findComponent(BidDetailInfo).props('bid')).toBe(BID_DETAIL_MOCK)
    expect(wrapper.findComponent(BidDetailSummary).props('now').getTime()).toBe(FIXED_NOW.getTime())
    expect(state(wrapper).exists()).toBe(false)
  })

  it.each([
    ['BID_NOT_FOUND', 404],
    ['INVALID_INPUT', 400],
  ])('[4] %s(%i)는 찾을 수 없음이다', async (code, status) => {
    vi.mocked(getBidDetail).mockRejectedValue(apiError(code, status))

    const { wrapper } = await mountAt('/bids/R26BK01736987')
    await flushPromises()

    expect(state(wrapper).props('status')).toBe('not-found')
    expect(wrapper.text()).toContain('찾을 수 없는 공고입니다')
    expect(contentFound(wrapper)).toBe(false)
  })

  it.each([
    ['INTERNAL_ERROR', apiError('INTERNAL_ERROR', 500)],
    ['NETWORK_ERROR', apiError('NETWORK_ERROR', undefined)],
    ['ApiError가 아닌 예외', new Error('boom')],
  ])('[5] %s는 오류다', async (_name, error) => {
    vi.mocked(getBidDetail).mockRejectedValue(error)

    const { wrapper } = await mountAt('/bids/R26BK01736987')
    await flushPromises()

    expect(state(wrapper).props('status')).toBe('error')
    expect(state(wrapper).props('retrying')).toBe(false)
    expect(contentFound(wrapper)).toBe(false)
  })

  describe('[5] 다시 시도', () => {
    async function mountWithError() {
      vi.mocked(getBidDetail).mockRejectedValueOnce(apiError('INTERNAL_ERROR', 500))
      const result = await mountAt('/bids/R26BK01736987')
      await flushPromises()
      return result
    }

    it('버튼을 누르면 한 번 더 부르고, 기다리는 동안 retrying이며 성공하면 내용이 보인다', async () => {
      const { wrapper } = await mountWithError()
      const retryCall = deferred()
      vi.mocked(getBidDetail).mockReturnValueOnce(retryCall.promise)

      await wrapper.find('.bid-detail-state__retry').trigger('click')
      await flushPromises()

      expect(getBidDetail).toHaveBeenCalledTimes(2)
      expect(getBidDetail).toHaveBeenLastCalledWith('R26BK01736987')
      expect(state(wrapper).props('status')).toBe('error')
      expect(state(wrapper).props('retrying')).toBe(true)
      expect(wrapper.find('.bid-detail-state__retry').attributes('disabled')).toBeDefined()
      expect(wrapper.text()).toContain('공고를 불러오지 못했습니다')

      retryCall.resolve(BID_DETAIL_MOCK)
      await flushPromises()

      expect(wrapper.findComponent(BidDetailHeader).props('bid')).toBe(BID_DETAIL_MOCK)
      expect(state(wrapper).exists()).toBe(false)
    })

    it('retry 이벤트로도 다시 부른다', async () => {
      const { wrapper } = await mountWithError()
      vi.mocked(getBidDetail).mockResolvedValueOnce(BID_DETAIL_MOCK)

      state(wrapper).vm.$emit('retry')
      await flushPromises()

      expect(getBidDetail).toHaveBeenCalledTimes(2)
      expect(wrapper.findComponent(BidDetailInfo).exists()).toBe(true)
    })

    it('다시 시도에서 404가 오면 찾을 수 없음이다', async () => {
      const { wrapper } = await mountWithError()
      vi.mocked(getBidDetail).mockRejectedValueOnce(apiError('BID_NOT_FOUND', 404))

      await wrapper.find('.bid-detail-state__retry').trigger('click')
      await flushPromises()

      expect(state(wrapper).props('status')).toBe('not-found')
    })

    it('다시 시도에서 또 500이 오면 오류이고 retrying이 풀린다', async () => {
      const { wrapper } = await mountWithError()
      vi.mocked(getBidDetail).mockRejectedValueOnce(apiError('INTERNAL_ERROR', 500))

      await wrapper.find('.bid-detail-state__retry').trigger('click')
      await flushPromises()

      expect(state(wrapper).props('status')).toBe('error')
      expect(state(wrapper).props('retrying')).toBe(false)
    })

    it('다시 시도하면 now를 새로 정한다', async () => {
      const { wrapper } = await mountWithError()
      vi.setSystemTime(new Date('2026-12-01T09:30:00+09:00'))
      vi.mocked(getBidDetail).mockResolvedValueOnce(BID_DETAIL_MOCK)

      await wrapper.find('.bid-detail-state__retry').trigger('click')
      await flushPromises()

      expect(wrapper.findComponent(BidDetailSummary).props('now').getTime()).toBe(
        new Date('2026-12-01T09:30:00+09:00').getTime(),
      )
    })
  })

  it('[6] 주소의 공고번호를 정리하지 않고 디코딩한 값 그대로 보낸다', async () => {
    vi.mocked(getBidDetail).mockResolvedValue(BID_DETAIL_MOCK)

    await mountAt('/bids/%20r26bk01773383%20')
    await flushPromises()

    expect(getBidDetail).toHaveBeenCalledTimes(1)
    expect(getBidDetail).toHaveBeenCalledWith(' r26bk01773383 ')
  })

  describe('[7] 공고번호가 바뀜', () => {
    const bidA = { ...BID_DETAIL_MOCK, bidNoticeNo: 'A', title: 'A 공고' }
    const bidB = { ...BID_DETAIL_MOCK, bidNoticeNo: 'B', title: 'B 공고' }

    it('B로 다시 부르고 그동안 로딩이다', async () => {
      vi.mocked(getBidDetail).mockResolvedValueOnce(bidA)
      const { wrapper, router } = await mountAt('/bids/A')
      await flushPromises()
      expect(wrapper.findComponent(BidDetailHeader).props('bid')).toBe(bidA)

      const callB = deferred()
      vi.mocked(getBidDetail).mockReturnValueOnce(callB.promise)
      await router.push('/bids/B')
      await flushPromises()

      expect(getBidDetail).toHaveBeenCalledTimes(2)
      expect(getBidDetail).toHaveBeenLastCalledWith('B')
      expect(state(wrapper).props('status')).toBe('loading')
      expect(contentFound(wrapper)).toBe(false)

      callB.resolve(bidB)
      await flushPromises()
      expect(wrapper.findComponent(BidDetailHeader).props('bid')).toBe(bidB)
    })

    it('A 응답이 B 응답보다 늦게 와도 B 내용만 남는다', async () => {
      const callA = deferred()
      const callB = deferred()
      vi.mocked(getBidDetail).mockReturnValueOnce(callA.promise).mockReturnValueOnce(callB.promise)

      const { wrapper, router } = await mountAt('/bids/A')
      await flushPromises()
      await router.push('/bids/B')
      await flushPromises()

      callB.resolve(bidB)
      await flushPromises()
      callA.resolve(bidA)
      await flushPromises()

      expect(wrapper.findComponent(BidDetailHeader).props('bid')).toBe(bidB)
      expect(wrapper.findComponent(BidDetailInfo).props('bid')).toBe(bidB)
      expect(state(wrapper).exists()).toBe(false)
    })

    it('늦게 온 A 오류는 B 내용을 건드리지 않는다', async () => {
      const callA = deferred()
      const callB = deferred()
      vi.mocked(getBidDetail).mockReturnValueOnce(callA.promise).mockReturnValueOnce(callB.promise)

      const { wrapper, router } = await mountAt('/bids/A')
      await flushPromises()
      await router.push('/bids/B')
      await flushPromises()

      callB.resolve(bidB)
      await flushPromises()
      callA.reject(apiError('INTERNAL_ERROR', 500))
      await flushPromises()

      expect(wrapper.findComponent(BidDetailHeader).props('bid')).toBe(bidB)
      expect(state(wrapper).exists()).toBe(false)
    })

    it('늦게 온 A 오류는 B 로딩도 끊지 않는다', async () => {
      const callA = deferred()
      const callB = deferred()
      vi.mocked(getBidDetail).mockReturnValueOnce(callA.promise).mockReturnValueOnce(callB.promise)

      const { wrapper, router } = await mountAt('/bids/A')
      await flushPromises()
      await router.push('/bids/B')
      await flushPromises()

      callA.reject(apiError('BID_NOT_FOUND', 404))
      await flushPromises()

      expect(state(wrapper).props('status')).toBe('loading')
    })
  })

  it('[8] toggle-watch를 받아도 다시 부르지 않고 경로·화면 그대로다', async () => {
    // 비로그인 하트는 01.6 로그인 창을 연다. jsdom에 없는 visualViewport를 채운다 (FR-WATCH-01.7 케이스 14)
    stubVisualViewport()
    vi.mocked(getBidDetail).mockResolvedValue(BID_DETAIL_MOCK)
    const { wrapper, router } = await mountAt('/bids/R26BK01736987')
    await flushPromises()

    wrapper.findComponent(BidDetailHeader).vm.$emit('toggle-watch', 'R26BK01736987')
    await flushPromises()

    expect(getBidDetail).toHaveBeenCalledTimes(1)
    expect(router.currentRoute.value.fullPath).toBe('/bids/R26BK01736987')
    expect(wrapper.findComponent(BidDetailHeader).props('bid')).toBe(BID_DETAIL_MOCK)
    expect(state(wrapper).exists()).toBe(false)
  })

  it('FR-BID-05.6 공고 상세 status가 CANCELED일 때만 변경 내역에 canceled를 넘긴다', async () => {
    vi.mocked(getBidDetail).mockResolvedValue({ ...BID_DETAIL_MOCK, status: 'CANCELED' })
    const { wrapper } = await mountAt('/bids/R26BK01736987')
    await flushPromises()
    expect(wrapper.findComponent(BidChanges).props('canceled')).toBe(true)

    vi.mocked(getBidDetail).mockResolvedValue({ ...BID_DETAIL_MOCK, status: 'ACTIVE' })
    const active = await mountAt('/bids/R26BK01736987')
    await flushPromises()
    expect(active.wrapper.findComponent(BidChanges).props('canceled')).toBe(false)
  })

  it.each([
    ['CANCELED 공고', { status: 'CANCELED', closeAt: '2026-12-20T18:00:00+09:00' }, true],
    ['마감이 지난 공고', { status: 'ACTIVE', closeAt: '2026-11-11T10:00:00+09:00' }, true],
    ['마감 전 공고', { status: 'ACTIVE', closeAt: '2026-12-20T18:00:00+09:00' }, false],
    ['마감이 없는 공고', { status: 'ACTIVE', closeAt: null }, false],
  ])('FR-AI-02.9 %s면 3줄 요약 상자에 closed=%s를 넘긴다', async (_, fields, closed) => {
    vi.mocked(getBidDetail).mockResolvedValue({ ...BID_DETAIL_MOCK, ...fields })
    const { wrapper } = await mountAt('/bids/R26BK01736987')
    await flushPromises()

    expect(wrapper.findComponent(BidAiSummary).props('closed')).toBe(closed)
  })
})

// FR-BID-03.15 (디자이너 검수): AI 버튼은 공용 UiAiButton 「AI 분석」. 누르면 지금처럼 이 공고로 챗봇 창이 열린다
describe('AI 분석 버튼 (FR-BID-03.15)', () => {
  afterEach(() => vi.useRealTimers())

  it('「AI 분석」 공용 버튼이 하나 있고, 누르면 이 공고로 챗봇 창이 열린다', async () => {
    vi.useFakeTimers()
    vi.setSystemTime(FIXED_NOW)
    vi.mocked(getBidDetail).mockReset().mockResolvedValue(BID_DETAIL_MOCK)
    const { wrapper } = await mountAt(`/bids/${BID_DETAIL_MOCK.bidNoticeNo}`)
    await flushPromises()

    const buttons = wrapper.findAll('.ui-ai-btn')
    expect(buttons).toHaveLength(1)
    expect(buttons[0].text()).toBe('AI 분석')
    expect(wrapper.text()).not.toContain('AI와 분석하기')

    await buttons[0].trigger('click')
    const chat = useChatStore()
    expect(chat.open).toBe(true)
    expect(chat.target).not.toBeNull()
  })
})
