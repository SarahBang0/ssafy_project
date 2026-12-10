import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import http from '@/api/http'
import BidChanges from '@/components/biddetail/BidChanges.vue'

// FR-BID-05 변경 내역 구역
vi.mock('@/api/http', () => ({ default: { get: vi.fn() } }))

const get = vi.mocked(http.get)

let wrapper
async function mountChanges(steps) {
  get.mockResolvedValue({
    bidNoticeNo: 'R1',
    steps,
    collectedAt: '2026-12-04T09:00:00+09:00',
  })
  wrapper = mount(BidChanges, { props: { bidNo: 'R1' } })
  await flushPromises()
}
const rows = () => wrapper.findAll('.bid-changes__row').map((li) => li.text().replace(/\s+/g, ' '))

describe('FR-BID-05 변경 내역', () => {
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => wrapper?.unmount())

  it('최근 차수가 위이고 일시·금액·첨부를 읽는 글자로 바꾼다', async () => {
    await mountChanges([
      {
        bidNoticeOrd: '001',
        changedAt: '2026-12-02T10:00:00+09:00',
        changes: [{ type: 'ATTACHMENT_ADDED', oldValue: null, newValue: '과업지시서(2차).hwp' }],
      },
      {
        bidNoticeOrd: '002',
        changedAt: '2026-12-03T10:00:00+09:00',
        changes: [
          {
            type: 'CLOSE_AT',
            oldValue: '2026-12-03T18:00:00+09:00',
            newValue: '2026-12-05T18:00:00+09:00',
          },
          { type: 'ESTIMATED_PRICE', oldValue: null, newValue: '120000000' },
        ],
      },
    ])

    expect(get).toHaveBeenCalledWith('/bids/R1/changes')
    expect(rows()).toEqual([
      '12/03입찰 마감12/03 18:00 → 12/05 18:00',
      '12/03추정가격없음 → 1억 2,000만원',
      '12/02첨부 추가과업지시서(2차).hwp',
    ])
    expect(wrapper.emitted('loaded')).toEqual([[{ latestChangedAt: '2026-12-03T10:00:00+09:00' }]])
    expect(wrapper.text()).toContain('12월 4일 09:00 기준')
  })

  it('비교 항목이 그대로인 차수(changes: [])는 「변경됨」 시각에 넣지 않는다 (정한 것 1번)', async () => {
    await mountChanges([
      {
        bidNoticeOrd: '001',
        changedAt: '2026-12-02T10:00:00+09:00',
        changes: [{ type: 'ATTACHMENT_ADDED', oldValue: null, newValue: '과업지시서.hwp' }],
      },
      { bidNoticeOrd: '002', changedAt: '2026-12-03T10:00:00+09:00', changes: [] },
    ])

    expect(wrapper.emitted('loaded')).toEqual([[{ latestChangedAt: '2026-12-02T10:00:00+09:00' }]])
  })

  it('모든 차수가 changes: []이면 latestChangedAt은 null이다', async () => {
    await mountChanges([
      { bidNoticeOrd: '001', changedAt: '2026-12-02T10:00:00+09:00', changes: [] },
    ])

    expect(wrapper.emitted('loaded')).toEqual([[{ latestChangedAt: null }]])
  })

  it('변경이 없으면 안내 한 줄이다', async () => {
    await mountChanges([])

    expect(rows()).toEqual(['변경된 내용이 없습니다'])
  })

  it('취소된 공고(canceled)면 맨 위에 「취소된 공고입니다」 한 줄이 있고, 아니면 없다', async () => {
    get.mockResolvedValue({ bidNoticeNo: 'R1', steps: [], collectedAt: null })
    wrapper = mount(BidChanges, { props: { bidNo: 'R1', canceled: true } })
    await flushPromises()

    const line = wrapper.find('[data-testid="bid-changes-canceled"]')
    expect(line.text()).toBe('취소된 공고입니다')
    expect(wrapper.find('section').element.children[1]).toBe(line.element)
    expect(rows()).toEqual(['변경된 내용이 없습니다'])

    await wrapper.setProps({ canceled: false })
    expect(wrapper.find('[data-testid="bid-changes-canceled"]').exists()).toBe(false)
  })
})
