import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import ApiError from '@/api/ApiError'
import { getBidSummary } from '@/api/bids'
import BidAiSummary from '@/components/biddetail/BidAiSummary.vue'

// FR-BID-03.14 3줄 요약 상자: GET /api/bids/{bidNo}/summary. FR-BID-03.21 3번: summary가 null · 빈 줄 · 실패여도 자리를 두고
// 「요약을 만들지 못했습니다」 + 「다시 시도」를 보인다 (전에는 아무것도 그리지 않았다).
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

  it('summary가 null이면 상자 안에 「요약을 만들지 못했습니다」가 보인다', async () => {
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

  it('부르는 중이면 3줄 뼈대, 실패하면 「다시 시도」로 다시 불러 줄이 나온다', async () => {
    vi.mocked(getBidSummary)
      .mockReturnValueOnce(new Promise(() => {}))
      .mockResolvedValue(body(null))
    wrapper = mount(BidAiSummary, { props: { bidNo: 'R1' } })
    await flushPromises()
    expect(box().find('[data-testid="bid-ai-summary-skeleton"]').exists()).toBe(true)
    expect(box().text()).not.toContain('요약을 만들지 못했습니다')
    wrapper.unmount()

    vi.mocked(getBidSummary).mockReset()
    vi.mocked(getBidSummary)
      .mockResolvedValueOnce(body(null))
      .mockResolvedValueOnce(body({ lines: LINES, madeAt: null }))
    await mountBox()
    expect(box().find('[data-testid="bid-ai-summary-skeleton"]').exists()).toBe(false)
    await box().find('.bid-ai-summary__retry').trigger('click')
    await flushPromises()

    expect(getBidSummary).toHaveBeenCalledTimes(2)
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
