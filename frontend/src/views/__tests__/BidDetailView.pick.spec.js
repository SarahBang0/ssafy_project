// FR-PLAN-06.5 공고 상세: 하트로 찜하면 자격 검사에 바로 체크 칸이 생기고, 담다가 찜이 풀렸으면(404) 상세를 다시 부른다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getBidDetail } from '@/api/bids'
import { getChecklist } from '@/api/plans'
import { BID_DETAIL_MOCK } from '@/api/mocks/bidDetail'
import * as qualificationApi from '@/api/qualification'
import { addBidChecklist, watchBid } from '@/api/watches'
import { loginAs, stubVisualViewport } from '@/components/watch/__tests__/watchTestHelpers'
import { QUALIFICATION } from '@/components/biddetail/__tests__/qualificationFixtures'
import BidDetailView from '@/views/BidDetailView.vue'

vi.mock('@/api/bids')
vi.mock('@/api/qualification', () => ({
  getQualification: vi.fn(),
  requestQualificationExplain: vi.fn(),
  getQualificationQuestion: vi.fn(),
}))
vi.mock('@/api/watches', () => ({
  watchBid: vi.fn(),
  unwatchBid: vi.fn(),
  watchPreSpec: vi.fn(),
  unwatchPreSpec: vi.fn(),
  addBidChecklist: vi.fn(),
}))
vi.mock('@/api/plans', () => ({ getChecklist: vi.fn() }))

const NO = BID_DETAIL_MOCK.bidNoticeNo
let wrapper

async function mountDetail() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/bids/:bidNo', component: BidDetailView },
      { path: '/:pathMatch(.*)*', component: { template: '<div />' } },
    ],
  })
  await router.push(`/bids/${NO}`)
  await router.isReady()
  wrapper = mount(BidDetailView, { global: { plugins: [router] }, attachTo: document.body })
  await flushPromises()
}

const checks = () => wrapper.findAll('.qualification tbody input[type="checkbox"]')
const note = () => wrapper.find('.qualification [data-testid="checklist-watch-note"]')

describe('FR-PLAN-06.5 공고 상세의 담기', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    stubVisualViewport()
    loginAs()
    vi.mocked(qualificationApi.getQualification).mockResolvedValue(structuredClone(QUALIFICATION))
    vi.mocked(qualificationApi.requestQualificationExplain).mockReturnValue(new Promise(() => {}))
  })
  afterEach(() => {
    wrapper?.unmount()
    vi.unstubAllGlobals()
  })

  it('찜하지 않았으면 안내, 하트를 누르면 바로 체크 칸과 담기 버튼이 생긴다', async () => {
    vi.mocked(getBidDetail).mockResolvedValue({ ...BID_DETAIL_MOCK, watched: false })
    vi.mocked(watchBid).mockResolvedValue(null)
    await mountDetail()
    expect(note().exists()).toBe(true)
    expect(checks()).toHaveLength(0)

    await wrapper.get('.bid-detail-header__watch').trigger('click')
    await flushPromises()
    expect(watchBid).toHaveBeenCalledWith(NO)
    expect(note().exists()).toBe(false)
    expect(checks()).toHaveLength(2) // 지역 · 면허 모두 확인 필요
    expect(wrapper.find('[data-testid="checklist-pick-button"]').exists()).toBe(true)
  })

  // FR-BID-03.25: 상세 응답의 찜 번호로 체크리스트를 받아 이미 있는 줄은 「이미 담김」
  it('상세 응답에 watchId가 있으면 그 번호로 체크리스트를 받아 이미 있는 줄을 「이미 담김」으로 보인다', async () => {
    vi.mocked(getBidDetail).mockResolvedValue({ ...BID_DETAIL_MOCK, watched: true, watchId: 37 })
    vi.mocked(getChecklist).mockResolvedValue({
      items: [{ itemId: 1, title: '회사 프로필에 면허 등록', done: false, sortOrder: 5 }], // FR-PLAN-06.7 담는 글
    })
    await mountDetail()
    expect(getChecklist).toHaveBeenCalledWith(37)
    expect(checks()).toHaveLength(1) // 지역만 남고 면허는 이미 담김
    expect(wrapper.findAll('.qualification [data-testid="checklist-taken"]')).toHaveLength(1)
  })

  it('담다가 404 WATCH_NOT_FOUND면 상세를 다시 불러 찜 안내로 바뀐다', async () => {
    vi.mocked(getBidDetail)
      .mockResolvedValueOnce({ ...BID_DETAIL_MOCK, watched: true })
      .mockResolvedValue({ ...BID_DETAIL_MOCK, watched: false })
    vi.mocked(addBidChecklist).mockRejectedValue(
      new ApiError({ code: 'WATCH_NOT_FOUND', message: 'x', status: 404 }),
    )
    await mountDetail()
    await checks()[0].setValue(true)
    await wrapper.get('[data-testid="checklist-pick-button"]').trigger('click')
    await flushPromises()

    expect(getBidDetail).toHaveBeenCalledTimes(2)
    expect(note().exists()).toBe(true)
    expect(checks()).toHaveLength(0)
  })
})
