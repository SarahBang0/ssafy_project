import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import { getBidOpeningResult } from '@/api/bidOpening'
import BidOpeningResult from '@/components/biddetail/BidOpeningResult.vue'

// FR-BID-07.6 공고 상세 「개찰 결과」 카드 (BID.md 「07.6 화면 체크리스트」)
vi.mock('@/api/bidOpening')

const RESULT = {
  bidNo: 'R26BK01743600',
  status: 'OK',
  fetchedAt: '2026-12-14T11:20:00+09:00',
  totalCount: 6,
  firstPlace: { companyName: '동우바이오(주)', bidAmount: 154100, bidRate: 88.201, mine: false },
  rows: [
    {
      rank: 1,
      companyName: '동우바이오(주)',
      bidAmount: 154100,
      bidRate: 88.201,
      remark: '정상',
      mine: false,
    },
    {
      rank: 3,
      companyName: '주식회사 삼미환경',
      bidAmount: 154500,
      bidRate: 88.43,
      remark: '정상',
      mine: true,
    },
    {
      rank: null,
      companyName: '주식회사 그린웨이',
      bidAmount: 153530,
      bidRate: 87.874,
      remark: '낙찰하한선 미달',
      mine: false,
    },
  ],
}
const EMPTY_RESULT = { ...RESULT, status: 'EMPTY', totalCount: 0, firstPlace: null, rows: [] }
const text = (wrapper, selector) => wrapper.get(selector).text().replace(/\s+/g, ' ')

let wrapper
async function mountCard(result) {
  vi.mocked(getBidOpeningResult).mockResolvedValue(result)
  wrapper = mount(BidOpeningResult, { props: { bidNo: 'R26BK01743600' } })
  await flushPromises()
}

describe('FR-BID-07.6 개찰 결과 카드', () => {
  beforeEach(() => {
    vi.mocked(getBidOpeningResult).mockReset()
  })
  afterEach(() => wrapper?.unmount())

  it('불러오는 중에는 구역을 그리지 않는다', () => {
    vi.mocked(getBidOpeningResult).mockReturnValue(new Promise(() => {}))
    wrapper = mount(BidOpeningResult, { props: { bidNo: 'R26BK01743600' } })
    expect(wrapper.find('#bid-opening').exists()).toBe(false)
  })

  it.each(['NOT_OPENED', 'CANCELED'])('%s면 구역을 그리지 않는다', async (status) => {
    await mountCard({ ...EMPTY_RESULT, status, fetchedAt: null })
    expect(wrapper.find('#bid-opening').exists()).toBe(false)
  })

  it('OK 요약 한 줄과 기준 시각·출처를 보이고 「낙찰자」는 쓰지 않는다', async () => {
    await mountCard(RESULT)
    expect(getBidOpeningResult).toHaveBeenCalledWith('R26BK01743600')
    expect(text(wrapper, '[data-testid="bid-opening-summary"]')).toBe(
      '참가 6개사 · 1순위 동우바이오(주) · 154,100원 · 88.201%',
    )
    expect(text(wrapper, '[data-testid="bid-opening-source"]')).toBe(
      '조달청 나라장터 개찰결과 · 12월 14일 11:20 기준',
    )
    expect(wrapper.text()).not.toContain('낙찰자')
  })

  // FR-BID-07.7: 요약 줄은 빈 칸을 뺀다 (예진 12/15). 07.6의 「· - · -」 기대를 바꿨다
  it('1순위가 없으면 「참가 n개사」만, 1순위 금액·투찰률이 null이면 요약 줄에서 그 칸을 뺀다', async () => {
    await mountCard({ ...RESULT, totalCount: 3, firstPlace: null })
    expect(text(wrapper, '[data-testid="bid-opening-summary"]')).toBe('참가 3개사')
    wrapper.unmount()

    await mountCard({
      ...RESULT,
      firstPlace: { companyName: '동우바이오(주)', bidAmount: null, bidRate: null, mine: false },
    })
    expect(text(wrapper, '[data-testid="bid-opening-summary"]')).toBe(
      '참가 6개사 · 1순위 동우바이오(주)',
    )
    wrapper.unmount()

    await mountCard({
      ...RESULT,
      firstPlace: { companyName: '동우바이오(주)', bidAmount: 154100, bidRate: null, mine: false },
    })
    expect(text(wrapper, '[data-testid="bid-opening-summary"]')).toBe(
      '참가 6개사 · 1순위 동우바이오(주) · 154,100원',
    )
  })

  it('전체 보기: 처음엔 접혀 있고, 누르면 5칸 표가 펼쳐지고 「접기」로 바뀐다', async () => {
    await mountCard(RESULT)
    const toggle = wrapper.get('[data-testid="bid-opening-toggle"]')
    expect(toggle.text()).toContain('전체 보기')
    expect(toggle.attributes('aria-expanded')).toBe('false')
    expect(wrapper.find('table').exists()).toBe(false)

    await toggle.trigger('click')

    expect(toggle.text()).toContain('접기')
    expect(toggle.attributes('aria-expanded')).toBe('true')
    expect(wrapper.findAll('th').map((th) => th.text())).toEqual([
      '순위',
      '업체명',
      '투찰금액',
      '투찰률',
      '비고',
    ])
    expect(
      wrapper
        .get(`#${toggle.attributes('aria-controls')}`)
        .find('table')
        .exists(),
    ).toBe(true)
    expect(
      wrapper
        .findAll('[data-testid="bid-opening-row"]')
        .map((tr) => tr.find('td:nth-child(2)').text().replace(/\s+/g, ' ')),
    ).toEqual(['동우바이오(주)', '주식회사 삼미환경 우리 회사', '주식회사 그린웨이'])
  })

  it('표 값: 금액은 쉼표와 「원」, 투찰률은 서버 숫자 그대로 + 「%」, null은 「-」', async () => {
    await mountCard({
      ...RESULT,
      rows: [
        ...RESULT.rows,
        {
          rank: null,
          companyName: '(주)빈값',
          bidAmount: null,
          bidRate: null,
          remark: null,
          mine: false,
        },
      ],
    })
    await wrapper.get('[data-testid="bid-opening-toggle"]').trigger('click')
    const cells = wrapper
      .findAll('[data-testid="bid-opening-row"]')
      .map((tr) => tr.findAll('td').map((td) => td.text().replace(/\s*우리 회사$/, '')))
    expect(cells[0]).toEqual(['1', '동우바이오(주)', '154,100원', '88.201%', '정상'])
    expect(cells[1]).toEqual(['3', '주식회사 삼미환경', '154,500원', '88.43%', '정상'])
    expect(cells[2][0]).toBe('-')
    expect(cells[3]).toEqual(['-', '(주)빈값', '-', '-', '-'])
  })

  it('「우리 회사」 칩은 mine 줄에만, 1순위가 mine이면 요약 줄에도 붙는다', async () => {
    await mountCard(RESULT)
    expect(wrapper.find('[data-testid="bid-opening-first-mine"]').exists()).toBe(false)
    await wrapper.get('[data-testid="bid-opening-toggle"]').trigger('click')
    const mine = wrapper
      .findAll('[data-testid="bid-opening-row"]')
      .map((tr) => tr.text().includes('우리 회사'))
    expect(mine).toEqual([false, true, false])
    wrapper.unmount()

    await mountCard({ ...RESULT, firstPlace: { ...RESULT.firstPlace, mine: true } })
    expect(wrapper.get('[data-testid="bid-opening-first-mine"]').text()).toContain('우리 회사')
  })

  it('EMPTY면 목록 한 줄 안내와 기준 시각·출처를 보이고 「전체 보기」·카드는 없다', async () => {
    await mountCard(EMPTY_RESULT)
    expect(wrapper.get('.ui-list > li').text()).toBe('아직 개찰 결과가 없습니다')
    expect(wrapper.find('.ui-card').exists()).toBe(false)
    expect(text(wrapper, '[data-testid="bid-opening-source"]')).toBe(
      '조달청 나라장터 개찰결과 · 12월 14일 11:20 기준',
    )
    expect(wrapper.find('[data-testid="bid-opening-toggle"]').exists()).toBe(false)
  })

  it('503이면 안내를 보이고 「다시 시도」로 다시 불러 결과로 바뀐다', async () => {
    let resolveLast
    vi.mocked(getBidOpeningResult)
      .mockRejectedValueOnce(new Error('503'))
      .mockRejectedValueOnce(new Error('503'))
      .mockReturnValueOnce(new Promise((resolve) => (resolveLast = resolve)))
    wrapper = mount(BidOpeningResult, { props: { bidNo: 'R26BK01743600' } })
    await flushPromises()
    expect(wrapper.get('.ui-list > li').text()).toContain('개찰 결과를 불러오지 못했습니다')

    // FR-BID-07.7: RetryNotice 대신 같은 줄 오른쪽의 작은 「다시 시도」. 다시 실패하면 안내를 그대로 둔다
    const retry = () => wrapper.get('[data-testid="bid-opening-retry"]')
    await retry().trigger('click')
    await flushPromises()
    expect(wrapper.get('.ui-list > li').text()).toContain('개찰 결과를 불러오지 못했습니다')

    // 부르는 동안에는 누를 수 없다
    await retry().trigger('click')
    expect(retry().attributes('disabled')).toBeDefined()
    resolveLast(RESULT)
    await flushPromises()

    expect(getBidOpeningResult).toHaveBeenCalledTimes(3)
    expect(wrapper.text()).not.toContain('불러오지 못했습니다')
    expect(text(wrapper, '[data-testid="bid-opening-summary"]')).toContain('참가 6개사')
  })

  it('공고번호가 바뀌면 다시 부르고 늦게 온 앞 응답은 버린다', async () => {
    let resolveFirst
    vi.mocked(getBidOpeningResult)
      .mockReturnValueOnce(new Promise((resolve) => (resolveFirst = resolve)))
      .mockResolvedValueOnce({ ...RESULT, totalCount: 2 })
    wrapper = mount(BidOpeningResult, { props: { bidNo: 'A' } })
    await wrapper.setProps({ bidNo: 'B' })
    await flushPromises()
    resolveFirst(RESULT)
    await flushPromises()

    expect(getBidOpeningResult).toHaveBeenLastCalledWith('B')
    expect(text(wrapper, '[data-testid="bid-opening-summary"]')).toContain('참가 2개사')
  })
})

// FR-BID-07.8 펼친 표가 옆으로 넘칠 때만 오른쪽 끝 흐림 (BID.md 「07.8」 표 2~4번). jsdom은 배치를 재지 않아 폭을 정해 준다
describe('FR-BID-07.8 펼친 표 넘침 흐림', () => {
  let spies = []
  function stubWidths({ scrollWidth, clientWidth }) {
    spies = [
      vi.spyOn(Element.prototype, 'scrollWidth', 'get').mockReturnValue(scrollWidth),
      vi.spyOn(Element.prototype, 'clientWidth', 'get').mockReturnValue(clientWidth),
    ]
  }
  const box = () => wrapper.get('[data-testid="bid-opening-table-box"]')
  const fading = () => box().classes().includes('bid-opening__table--more')

  async function openTable() {
    await mountCard(RESULT)
    await wrapper.get('[data-testid="bid-opening-toggle"]').trigger('click')
    await flushPromises()
  }

  beforeEach(() => {
    vi.mocked(getBidOpeningResult).mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    spies.forEach((spy) => spy.mockRestore())
    spies = []
  })

  it('표가 보이는 폭보다 넓으면 펼치자마자 흐림이 켜진다', async () => {
    stubWidths({ scrollWidth: 560, clientWidth: 308 })
    await openTable()
    expect(fading()).toBe(true)
  })

  it('끝까지 넘기면 흐림이 꺼지고, 다시 왼쪽으로 넘기면 켜진다', async () => {
    stubWidths({ scrollWidth: 560, clientWidth: 308 })
    await openTable()
    const scroller = wrapper.get('#bid-opening-table')

    scroller.element.scrollLeft = 252
    await scroller.trigger('scroll')
    expect(fading()).toBe(false)

    scroller.element.scrollLeft = 100
    await scroller.trigger('scroll')
    expect(fading()).toBe(true)
  })

  it('표가 넘치지 않으면 흐림이 없다', async () => {
    stubWidths({ scrollWidth: 960, clientWidth: 960 })
    await openTable()
    expect(fading()).toBe(false)
  })
})
