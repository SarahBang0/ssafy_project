import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import http from '@/api/http'
import BidChanges from '@/components/biddetail/BidChanges.vue'

// FR-BID-05 변경 내역 구역
// FR-BID-03.20 (배포 검수 47): 첨부 변경을 「n개 추가」 한 줄로 묶고(「파일 보기」 버튼), 아래 「나라장터 차수 기준 · 시각」 줄을 없애
//   첫 검사의 첨부 줄 기대 글자와 기준 시각 검사만 새 모양으로 고쳤다.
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
      '12/02첨부 변경1개 추가파일 보기',
    ])
    expect(wrapper.emitted('loaded')).toEqual([[{ latestChangedAt: '2026-12-03T10:00:00+09:00' }]])
    expect(wrapper.text()).not.toContain('나라장터 차수 기준')
    expect(wrapper.text()).not.toContain('12월 4일 09:00 기준')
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

// FR-BID-03.20 3번(배포 검수 47)
describe('FR-BID-03.20 변경 내역 정리', () => {
  beforeEach(() => get.mockReset())
  afterEach(() => wrapper?.unmount())

  const file = (type, name) =>
    type === 'ATTACHMENT_ADDED'
      ? { type, oldValue: null, newValue: name }
      : { type, oldValue: name, newValue: null }

  it('한 차수 안에서 날짜 · 시간 변경이 앞, 그다음 다른 값, 첨부는 맨 뒤 한 줄 「3개 삭제 · 1개 추가」다', async () => {
    await mountChanges([
      {
        bidNoticeOrd: '002',
        changedAt: '2026-12-03T10:00:00+09:00',
        changes: [
          file('ATTACHMENT_ADDED', '새.hwp'),
          { type: 'ESTIMATED_PRICE', oldValue: '100000000', newValue: '120000000' },
          file('ATTACHMENT_REMOVED', '가.hwp'),
          {
            type: 'OPEN_AT',
            oldValue: '2026-12-04T11:00:00+09:00',
            newValue: '2026-12-06T11:00:00+09:00',
          },
          file('ATTACHMENT_REMOVED', '나.hwp'),
          file('ATTACHMENT_REMOVED', '다.hwp'),
        ],
      },
    ])

    expect(wrapper.findAll('.bid-changes__row strong').map((el) => el.text())).toEqual([
      '개찰 일시',
      '추정가격',
      '첨부 변경',
    ])
    const group = wrapper.get('.bid-changes__row--files')
    expect(group.get('.bid-changes__text').text()).toBe('3개 삭제 · 1개 추가')
    // 머리 건수는 묶기 전 변경 수 그대로
    expect(wrapper.text()).toContain('변경 내역')
    expect(wrapper.get('.ui-section-head').text()).toContain('6')
  })

  it('「파일 보기」를 누르면 삭제 · 추가 파일 이름이 펼쳐지고, 다시 누르면 접힌다', async () => {
    await mountChanges([
      {
        bidNoticeOrd: '002',
        changedAt: '2026-12-03T10:00:00+09:00',
        changes: [file('ATTACHMENT_REMOVED', '가.hwp'), file('ATTACHMENT_ADDED', '새.hwp')],
      },
    ])
    const toggle = wrapper.get('[data-testid="bid-change-files-toggle"]')
    expect(toggle.attributes('aria-expanded')).toBe('false')
    expect(wrapper.find('[data-testid="bid-change-files"]').exists()).toBe(false)

    await toggle.trigger('click')
    const list = wrapper.get('[data-testid="bid-change-files"]')
    expect(toggle.attributes('aria-expanded')).toBe('true')
    expect(toggle.attributes('aria-controls')).toBe(list.attributes('id'))
    expect(list.findAll('li').map((li) => li.text())).toEqual(['삭제 가.hwp', '추가 새.hwp'])
    expect(toggle.text()).toBe('접기')

    await toggle.trigger('click')
    expect(wrapper.find('[data-testid="bid-change-files"]').exists()).toBe(false)
  })

  it('날짜 · 시간 변경이 여럿이면 받은 순서 그대로 앞에 둔다', async () => {
    await mountChanges([
      {
        bidNoticeOrd: '002',
        changedAt: '2026-12-03T10:00:00+09:00',
        changes: [
          { type: 'TITLE', oldValue: '가', newValue: '나' },
          {
            type: 'OPEN_AT',
            oldValue: '2026-12-04T11:00:00+09:00',
            newValue: '2026-12-06T11:00:00+09:00',
          },
          {
            type: 'CLOSE_AT',
            oldValue: '2026-12-03T18:00:00+09:00',
            newValue: '2026-12-05T18:00:00+09:00',
          },
        ],
      },
    ])
    expect(wrapper.findAll('.bid-changes__row strong').map((el) => el.text())).toEqual([
      '개찰 일시',
      '입찰 마감',
      '공고명',
    ])
  })

  it('바뀐 뒤 값은 청록 강조 글자(bid-changes__new)로 따로 감싼다', async () => {
    await mountChanges([
      {
        bidNoticeOrd: '002',
        changedAt: '2026-12-03T10:00:00+09:00',
        changes: [
          {
            type: 'CLOSE_AT',
            oldValue: '2026-12-03T18:00:00+09:00',
            newValue: '2026-12-05T18:00:00+09:00',
          },
        ],
      },
    ])
    expect(wrapper.get('.bid-changes__new').text()).toBe('12/05 18:00')
  })
})
