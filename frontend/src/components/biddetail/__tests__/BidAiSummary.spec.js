import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import ApiError from '@/api/ApiError'
import { getBidSummary, requestBidSummary } from '@/api/bids'
import BidAiSummary from '@/components/biddetail/BidAiSummary.vue'

// FR-BID-03.14 3줄 요약 상자: GET /api/bids/{bidNo}/summary. FR-BID-03.21 3번: summary가 null · 빈 줄 · 실패여도 자리를 두고
// 「요약을 만들지 못했습니다」 + 「다시 시도」를 보인다 (전에는 아무것도 그리지 않았다).
vi.mock('@/api/bids', () => ({ getBidSummary: vi.fn(), requestBidSummary: vi.fn() }))

const LINES = ['민원 안내 챗봇을 만드는 사업입니다', '협상 계약입니다', '지역 제한은 서울입니다']
const body = (summary) => ({ bidNoticeNo: 'R1', bidNoticeOrd: '000', summary })

let wrapper
async function mountBox(bidNo = 'R1') {
  wrapper = mount(BidAiSummary, { props: { bidNo } })
  await flushPromises()
}
const box = () => wrapper.find('[data-testid="bid-ai-summary"]')

// 만들기(POST) 기본값: 200인데 summary가 null (요약 기능 꺼짐). FR-AI-02.9 테스트가 필요한 값으로 바꾼다.
const made = (status, summary) => ({ status, data: body(summary) })
beforeEach(() => {
  vi.mocked(getBidSummary).mockReset()
  vi.mocked(requestBidSummary).mockReset()
  vi.mocked(requestBidSummary).mockResolvedValue(made(200, null))
})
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

  // FR-AI-02.9로 바뀜: 조회가 null이면 만들기(POST)를 한 번 부르고, 만들기도 summary null이면 실패 문구
  it('summary가 null이고 만들기도 null이면 상자 안에 「요약을 만들지 못했습니다」가 보인다', async () => {
    vi.mocked(getBidSummary).mockResolvedValue(body(null))
    await mountBox()

    expect(box().exists()).toBe(true)
    expect(box().text()).toContain('요약을 만들지 못했습니다')
    expect(box().find('li').exists()).toBe(false)
  })

  it('줄이 비었으면 실패 한 줄이고, 빈 글자 줄은 뺀다', async () => {
    vi.mocked(getBidSummary).mockResolvedValue(body({ lines: [], madeAt: null }))
    await mountBox()
    expect(box().find('[data-testid="bid-ai-summary-failed"]').exists()).toBe(true)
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
  ])('%s이면 자리는 두고 실패 한 줄만 보인다 (오류 알림은 없다)', async (_, code, status) => {
    vi.mocked(getBidSummary).mockRejectedValueOnce(new ApiError({ code, message: 'x', status }))
    await mountBox()

    expect(box().text()).toContain('요약을 만들지 못했습니다')
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  // FR-AI-02.9로 바뀜: 「다시 시도」는 조회가 아니라 만들기(POST)부터 다시 한다
  it('부르는 중이면 3줄 뼈대, 실패하면 「다시 시도」로 다시 만들어 줄이 나온다', async () => {
    vi.mocked(getBidSummary).mockReturnValueOnce(new Promise(() => {}))
    wrapper = mount(BidAiSummary, { props: { bidNo: 'R1' } })
    await flushPromises()
    expect(box().find('[data-testid="bid-ai-summary-skeleton"]').exists()).toBe(true)
    expect(box().text()).not.toContain('요약을 만들지 못했습니다')
    wrapper.unmount()

    vi.mocked(getBidSummary).mockReset()
    vi.mocked(getBidSummary).mockResolvedValueOnce(body(null))
    vi.mocked(requestBidSummary)
      .mockResolvedValueOnce(made(200, null))
      .mockResolvedValueOnce(made(200, { lines: LINES, madeAt: null }))
    await mountBox()
    expect(box().find('[data-testid="bid-ai-summary-skeleton"]').exists()).toBe(false)
    await box().find('.bid-ai-summary__retry').trigger('click')
    await flushPromises()

    expect(requestBidSummary).toHaveBeenCalledTimes(2)
    expect(box().findAll('li')).toHaveLength(3)
    expect(box().find('[data-testid="bid-ai-summary-failed"]').exists()).toBe(false)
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

describe('FR-AI-02.9 요약이 없으면 만들기(POST) · 만드는 중 폴링', () => {
  const ready = { lines: LINES, madeAt: '2026-12-11T09:00:00+09:00' }
  const text = () => box().text()
  const failedBox = () => box().find('[data-testid="bid-ai-summary-failed"]')
  const retryButton = () => box().find('.bid-ai-summary__retry')
  const apiError = (code, status) => new ApiError({ code, message: 'x', status })

  afterEach(() => vi.useRealTimers())

  it('[1] 조회가 null이면 만들기를 정확히 한 번 부르고, 200에 요약이 있으면 바로 세 줄을 그린다', async () => {
    vi.mocked(getBidSummary).mockResolvedValue(body(null))
    vi.mocked(requestBidSummary).mockResolvedValue(made(200, ready))
    await mountBox('R1')

    expect(requestBidSummary).toHaveBeenCalledTimes(1)
    expect(requestBidSummary).toHaveBeenCalledWith('R1')
    expect(box().findAll('li')).toHaveLength(3)
    expect(failedBox().exists()).toBe(false)
  })

  it('[1] 조회에 요약이 있으면 만들기를 부르지 않는다', async () => {
    vi.mocked(getBidSummary).mockResolvedValue(body(ready))
    await mountBox()

    expect(requestBidSummary).not.toHaveBeenCalled()
    expect(box().findAll('li')).toHaveLength(3)
  })

  it('[1] 만들기가 200인데 summary가 null이면 바로 실패 문구이고, 3초 뒤에도 조회는 더 없다', async () => {
    vi.useFakeTimers()
    vi.mocked(getBidSummary).mockResolvedValue(body(null))
    vi.mocked(requestBidSummary).mockResolvedValue(made(200, null))
    await mountBox()

    expect(text()).toContain('요약을 만들지 못했습니다')
    expect(retryButton().exists()).toBe(true)
    await vi.advanceTimersByTimeAsync(3000)
    expect(getBidSummary).toHaveBeenCalledTimes(1)
  })

  it('[2] 202면 「요약을 만드는 중입니다」와 도는 아이콘을 보이고 3초마다 조회해 요약이 오면 세 줄을 그린다', async () => {
    vi.useFakeTimers()
    vi.mocked(getBidSummary)
      .mockResolvedValueOnce(body(null))
      .mockResolvedValueOnce(body(null))
      .mockResolvedValueOnce(body(ready))
    vi.mocked(requestBidSummary).mockResolvedValue(made(202, null))
    await mountBox()

    const making = () => box().find('[data-testid="bid-ai-summary-making"]')
    expect(making().text()).toContain('요약을 만드는 중입니다')
    // FR-PRESPEC-01.11: 회색 줄 뼈대 대신 도는 아이콘(36)
    expect(making().findComponent({ name: 'VSkeletonLoader' }).exists()).toBe(false)
    expect(making().find('.ui-spinner').attributes('width')).toBe('36')
    expect(box().attributes('aria-busy')).toBe('true')
    expect(getBidSummary).toHaveBeenCalledTimes(1)

    await vi.advanceTimersByTimeAsync(2999)
    expect(getBidSummary).toHaveBeenCalledTimes(1)
    await vi.advanceTimersByTimeAsync(1)
    expect(getBidSummary).toHaveBeenCalledTimes(2)
    expect(making().exists()).toBe(true)

    await vi.advanceTimersByTimeAsync(3000)
    expect(getBidSummary).toHaveBeenCalledTimes(3)
    expect(box().findAll('li')).toHaveLength(3)
    expect(making().exists()).toBe(false)

    await vi.advanceTimersByTimeAsync(9000)
    expect(getBidSummary).toHaveBeenCalledTimes(3)
    expect(requestBidSummary).toHaveBeenCalledTimes(1)
  })

  it('[2] 202를 받고 59초까지는 만드는 중이고, 60초에 실패 문구로 바뀌며 그 뒤 조회는 0건이다', async () => {
    vi.useFakeTimers()
    vi.mocked(getBidSummary).mockResolvedValue(body(null))
    vi.mocked(requestBidSummary).mockResolvedValue(made(202, null))
    await mountBox()

    await vi.advanceTimersByTimeAsync(59000)
    expect(box().find('[data-testid="bid-ai-summary-making"]').exists()).toBe(true)
    expect(failedBox().exists()).toBe(false)

    await vi.advanceTimersByTimeAsync(1000)
    expect(box().find('[data-testid="bid-ai-summary-making"]').exists()).toBe(false)
    expect(text()).toContain('요약을 만들지 못했습니다')
    expect(retryButton().exists()).toBe(true)

    const calls = vi.mocked(getBidSummary).mock.calls.length
    await vi.advanceTimersByTimeAsync(30000)
    expect(getBidSummary).toHaveBeenCalledTimes(calls)
  })

  it('[3] 실패에서 「다시 시도」를 누르면 만들기부터 다시 한다 (합계 2번)', async () => {
    vi.mocked(getBidSummary).mockResolvedValue(body(null))
    vi.mocked(requestBidSummary)
      .mockResolvedValueOnce(made(200, null))
      .mockResolvedValueOnce(made(200, ready))
    await mountBox()
    expect(requestBidSummary).toHaveBeenCalledTimes(1)

    await retryButton().trigger('click')
    await flushPromises()

    expect(requestBidSummary).toHaveBeenCalledTimes(2)
    expect(getBidSummary).toHaveBeenCalledTimes(1)
    expect(box().findAll('li')).toHaveLength(3)
  })

  const CLOSED_TEXT = '마감되거나 취소된 공고는 요약을 만들지 않습니다'
  const unavailable = () => box().find('[data-testid="bid-ai-summary-unavailable"]')
  it.each([
    [
      'closed prop이면 만들기를 부르지 않는다',
      async () => {
        vi.mocked(getBidSummary).mockResolvedValue(body(null))
        wrapper = mount(BidAiSummary, { props: { bidNo: 'R1', closed: true } })
        await flushPromises()
        expect(requestBidSummary).not.toHaveBeenCalled()
      },
    ],
    [
      '만들기가 409 SUMMARY_NOT_AVAILABLE을 줘도 같다',
      async () => {
        vi.mocked(getBidSummary).mockResolvedValue(body(null))
        vi.mocked(requestBidSummary).mockRejectedValue(apiError('SUMMARY_NOT_AVAILABLE', 409))
        await mountBox()
        expect(requestBidSummary).toHaveBeenCalledTimes(1)
      },
    ],
  ])('[4] %s: 마감 문구만 보이고 다시 시도는 없다', async (_, arrange) => {
    await arrange()

    expect(unavailable().text()).toBe(CLOSED_TEXT)
    expect(retryButton().exists()).toBe(false)
    expect(failedBox().exists()).toBe(false)
  })

  it.each([
    [
      '429 TOO_MANY_REQUESTS',
      apiError('TOO_MANY_REQUESTS', 429),
      '요청이 많아 요약을 만들지 못했습니다',
    ],
    ['NETWORK_ERROR', apiError('NETWORK_ERROR', 0), '요약을 만들지 못했습니다'],
  ])('[5] 만들기가 %s면 해당 문구와 「다시 시도」가 보인다', async (_, error, message) => {
    vi.mocked(getBidSummary).mockResolvedValue(body(null))
    vi.mocked(requestBidSummary).mockRejectedValue(error)
    await mountBox()

    expect(failedBox().find('p').text()).toBe(message)
    expect(retryButton().exists()).toBe(true)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  it('[6] 만드는 중에 언마운트하면 시간이 흘러도 조회·만들기는 더 없다', async () => {
    vi.useFakeTimers()
    vi.mocked(getBidSummary).mockResolvedValue(body(null))
    vi.mocked(requestBidSummary).mockResolvedValue(made(202, null))
    await mountBox()
    await vi.advanceTimersByTimeAsync(3000)
    const gets = vi.mocked(getBidSummary).mock.calls.length

    wrapper.unmount()
    await vi.advanceTimersByTimeAsync(120000)

    expect(getBidSummary).toHaveBeenCalledTimes(gets)
    expect(requestBidSummary).toHaveBeenCalledTimes(1)
  })

  it('[6] 만드는 중에 공고가 바뀌면 앞 공고 조회는 0건이고 새 공고 흐름이 시작된다', async () => {
    vi.useFakeTimers()
    vi.mocked(getBidSummary).mockResolvedValue(body(null))
    vi.mocked(requestBidSummary).mockResolvedValue(made(202, null))
    await mountBox('R1')

    await wrapper.setProps({ bidNo: 'R2' })
    await flushPromises()
    expect(getBidSummary).toHaveBeenLastCalledWith('R2')
    expect(requestBidSummary).toHaveBeenLastCalledWith('R2')
    vi.mocked(getBidSummary).mockClear()

    await vi.advanceTimersByTimeAsync(3000)
    expect(getBidSummary.mock.calls.map((call) => call[0])).toEqual(['R2'])
    expect(requestBidSummary).toHaveBeenCalledTimes(2)
  })
})

describe('FR-AI-02.6 3줄 요약 「이름 · 내용」의 이름 굵게', () => {
  const show = async (lines) => {
    vi.mocked(getBidSummary).mockResolvedValue(body({ lines, madeAt: null }))
    await mountBox()
  }
  const items = () => box().findAll('li')
  const bold = (index) => items()[index].find('strong')

  it('[1] 첫 「 · 」 앞이 8자 이하면 앞만 굵게, 「 · 」와 뒤는 보통 굵기', async () => {
    await show(['자격 · 서울 소재 소프트웨어사업자', '평가 방식 · 협상에 의한 계약'])

    expect(bold(0).text()).toBe('자격')
    expect(bold(0).classes()).toContain('bid-ai-summary__name')
    expect(items()[0].text()).toBe('1자격 · 서울 소재 소프트웨어사업자')
    expect(items()[0].findAll('strong')).toHaveLength(1)
    expect(bold(1).text()).toBe('평가 방식')
  })

  it.each([
    ['정확히 8자', '가나다라마바사아 · 내용', '가나다라마바사아'],
    ['영문 · 숫자', 'D-3 · 마감 12/12 18:00', 'D-3'],
    ['이모지도 1자', '📌가나다라마바사 · 내용', '📌가나다라마바사'],
    ['앞뒤 공백은 빼고 센다', '  일정  · 12/12 마감  ', '일정'],
  ])('[1][4] %s', async (_, line, name) => {
    await show([line])

    expect(bold(0).text()).toBe(name)
  })

  it.each([
    ['「 · 」 없음', '민원 안내 챗봇을 만드는 사업입니다'],
    ['앞이 9자', '가나다라마바사아자 · 내용'],
    ['앞이 빔', ' · 내용만 있습니다'],
    ['뒤가 빔', '자격 · '],
    ['띄어 쓰지 않은 가운뎃점', '자격·서울 소재'],
    ['한쪽만 띄운 가운뎃점', '자격 ·서울 소재'],
  ])('[2] %s이면 줄 전체가 보통 굵기', async (_, line) => {
    await show([line])

    expect(items()[0].find('strong').exists()).toBe(false)
    expect(items()[0].text()).toBe(`1${line.trim()}`)
  })

  it('[3] 둘째 「 · 」부터는 내용 글자 그대로', async () => {
    await show(['금액 · 추정가격 14억 · 배정예산 15억'])

    expect(bold(0).text()).toBe('금액')
    expect(items()[0].findAll('strong')).toHaveLength(1)
    expect(items()[0].text()).toBe('1금액 · 추정가격 14억 · 배정예산 15억')
  })

  it('[5] 줄마다 따로 정하고, 줄 번호 · 줄 수는 그대로', async () => {
    await show(['자격 · 서울', '협상 계약입니다', '일정 · 12/12 마감'])

    expect(items().map((li) => li.find('.bid-ai-summary__num').text())).toEqual(['1', '2', '3'])
    expect(items().map((li) => li.find('strong').exists())).toEqual([true, false, true])
  })
})
