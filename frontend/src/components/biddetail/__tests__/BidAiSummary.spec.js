import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import ApiError from '@/api/ApiError'
import { getBidSummary } from '@/api/bids'
import BidAiSummary from '@/components/biddetail/BidAiSummary.vue'

// FR-BID-03.14 3줄 요약 상자: GET /api/bids/{bidNo}/summary. summary가 null · 빈 줄 · 실패면 아무것도 그리지 않는다.
vi.mock('@/api/bids', () => ({ getBidSummary: vi.fn() }))

const LINES = ['민원 안내 챗봇을 만드는 사업입니다', '협상 계약입니다', '지역 제한은 서울입니다']
const body = (summary) => ({ bidNoticeNo: 'R1', bidNoticeOrd: '000', summary })

let wrapper
async function mountBox(bidNo = 'R1') {
  wrapper = mount(BidAiSummary, { props: { bidNo } })
  await flushPromises()
}
const box = () => wrapper.find('[data-testid="bid-ai-summary"]')

beforeEach(() => vi.mocked(getBidSummary).mockReset())
afterEach(() => wrapper?.unmount())

describe('BidAiSummary (FR-BID-03.14)', () => {
  it('요약이 있으면 「3줄 요약 · AI」 제목과 번호 붙은 세 줄이 보인다', async () => {
    vi.mocked(getBidSummary).mockResolvedValue(
      body({ lines: LINES, madeAt: '2026-12-08T09:00:00+09:00' }),
    )
    await mountBox()

    expect(getBidSummary).toHaveBeenCalledWith('R1')
    expect(box().find('h3').text()).toBe('3줄 요약 AI')
    const items = box().findAll('li')
    expect(items.map((li) => li.text())).toEqual(LINES.map((line, i) => `${i + 1}${line}`))
    expect(box().find('ol').exists()).toBe(true)
  })

  it('summary가 null이면 상자가 없다', async () => {
    vi.mocked(getBidSummary).mockResolvedValue(body(null))
    await mountBox()

    expect(box().exists()).toBe(false)
    expect(wrapper.text()).toBe('')
  })

  it('줄이 비었거나 빈 글자뿐이면 상자가 없고, 빈 글자 줄은 뺀다', async () => {
    vi.mocked(getBidSummary).mockResolvedValue(body({ lines: [], madeAt: null }))
    await mountBox()
    expect(box().exists()).toBe(false)
    wrapper.unmount()

    vi.mocked(getBidSummary).mockResolvedValue(body({ lines: ['  ', '한 줄'], madeAt: null }))
    await mountBox()
    expect(
      box()
        .findAll('li')
        .map((li) => li.text()),
    ).toEqual(['1한 줄'])
  })

  it.each([
    ['서버 없음 404', 'NOT_FOUND', 404],
    ['네트워크 오류', 'NETWORK_ERROR', 0],
  ])('%s이면 상자가 없고 오류 문구도 없다', async (_, code, status) => {
    vi.mocked(getBidSummary).mockRejectedValueOnce(new ApiError({ code, message: 'x', status }))
    await mountBox()

    expect(box().exists()).toBe(false)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  it('공고번호가 바뀌면 다시 부르고, 늦게 온 앞 공고 응답은 버린다', async () => {
    let resolveFirst
    vi.mocked(getBidSummary)
      .mockReturnValueOnce(new Promise((resolve) => (resolveFirst = resolve)))
      .mockResolvedValueOnce(body({ lines: ['두 번째 공고'], madeAt: null }))
    await mountBox('R1')

    await wrapper.setProps({ bidNo: 'R2' })
    await flushPromises()
    resolveFirst(body({ lines: ['첫 번째 공고'], madeAt: null }))
    await flushPromises()

    expect(getBidSummary).toHaveBeenLastCalledWith('R2')
    expect(box().text()).toContain('두 번째 공고')
    expect(box().text()).not.toContain('첫 번째 공고')
  })
})
