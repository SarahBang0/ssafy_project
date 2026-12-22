import { flushPromises } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { getBoard } from '@/api/plans'
import { getWatches } from '@/api/watches'

import {
  deferred,
  freezeNow,
  mockSummaryApis,
  mountSummary,
  recentBidItem,
  recentBidsBody,
  recentBidsMock,
  section,
  statusTexts,
  watchItem,
  watchesBody,
} from './mypageSummaryTestHelpers'

// FR-BID-08.4 입찰 현황 맨 아래 「최근 본 공고」 칸
vi.mock('@/api/plans', () => ({ getBoard: vi.fn() }))
vi.mock('@/api/companies', () => ({ getConditions: vi.fn() }))
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const EMPTY_TEXT = '최근 본 공고가 없습니다'
const ERROR_TEXT = '최근 본 공고를 불러오지 못했습니다'

let wrapper

beforeEach(() => {
  freezeNow()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.useRealTimers()
})

const recent = () => section(wrapper, 'recent-bids')
const titles = (box = recent()) => box.findAll('h3').map((h) => h.text())

async function mountWith(apis) {
  mockSummaryApis(apis)
  wrapper = await mountSummary()
}

describe('FR-BID-08.4 최근 본 공고 칸', () => {
  it('[1][2] 들어오면 목록을 한 번 부르고, 4개가 와도 응답 순서 그대로 3줄이다', async () => {
    await mountWith({
      recentBids: recentBidsBody([
        recentBidItem(3),
        recentBidItem(1),
        recentBidItem(4),
        recentBidItem(2),
      ]),
    })

    expect(recentBidsMock).toHaveBeenCalledTimes(1)
    expect(titles()).toEqual(['최근 본 공고 3', '최근 본 공고 1', '최근 본 공고 4'])
  })

  it('[3] 칸 안의 링크는 공고 제목뿐이고 공고 상세로 간다 (「전체 보기」 없음)', async () => {
    await mountWith({ recentBids: recentBidsBody([recentBidItem(1), recentBidItem(2)]) })

    expect(
      recent()
        .findAll('a')
        .map((a) => [a.text(), a.attributes('href')]),
    ).toEqual([
      ['최근 본 공고 1', '/bids/R26BK00000001'],
      ['최근 본 공고 2', '/bids/R26BK00000002'],
    ])
    expect(recent().text()).not.toContain('전체 보기')
  })

  it('[4] 마감·취소 공고도 보이고 칩이 붙는다. 취소는 D-day 칩이 없고, 보드 단계 칩은 없다', async () => {
    await mountWith({
      recentBids: recentBidsBody([
        recentBidItem(1, { closed: true }),
        recentBidItem(2, { canceled: true }),
      ]),
    })
    const rows = recent().findAll('article')
    const chips = (row) => row.findAll('[data-testid="watch-chip"]').map((c) => c.text())

    expect(rows.map(chips)).toEqual([['마감 지남'], ['취소됨']])
    expect(rows.map((row) => row.find('[data-testid="dday-chip"]').exists())).toEqual([true, false])
    expect(recent().find('[data-testid="watch-stage"]').exists()).toBe(false)
  })

  it('[5] 본 공고가 없으면 빈 문구를 보인다', async () => {
    await mountWith({ recentBids: recentBidsBody() })

    expect(recent().text()).toContain(EMPTY_TEXT)
    expect(titles()).toEqual([])
  })

  it('[6] 불러오는 중에는 안내 문구와 뼈대를 보이고 빈 문구는 없다', async () => {
    await mountWith({ recentBids: deferred().promise })

    expect(statusTexts(recent())).toEqual(['최근 본 공고를 불러오는 중입니다'])
    expect(recent().find('[aria-hidden="true"]').exists()).toBe(true)
    expect(recent().text()).not.toContain(EMPTY_TEXT)
  })

  it('[6] 실패하면 안내를 보이고, 「다시 시도」는 이 API만 다시 부른다', async () => {
    const failed = deferred()
    failed.reject(new Error('fail'))
    await mountWith({ recentBids: failed.promise })
    expect(recent().text()).toContain(ERROR_TEXT)

    recentBidsMock.mockResolvedValue(recentBidsBody([recentBidItem(1)]))
    await recent().find('button').trigger('click')
    await flushPromises()

    expect(titles()).toEqual(['최근 본 공고 1'])
    expect(recentBidsMock).toHaveBeenCalledTimes(2)
    expect(getWatches).toHaveBeenCalledTimes(1)
    expect(getBoard).toHaveBeenCalledTimes(1)
  })

  it.each([
    ['recentBids', 'watches', '찜한 공고 1'],
    ['watches', 'recent-bids', '최근 본 공고 1'],
  ])('[7] %s만 실패해도 %s 칸은 그대로 보인다', async (failing, name, title) => {
    const failed = deferred()
    failed.reject(new Error('fail'))
    await mountWith({
      watches: watchesBody([watchItem(1)]),
      recentBids: recentBidsBody([recentBidItem(1)]),
      [failing]: failed.promise,
    })

    expect(titles(section(wrapper, name))).toEqual([title])
  })

  it('[8] 화면의 마지막 구역이고 찜한 공고 바로 다음이다', async () => {
    await mountWith({})

    expect(wrapper.element.lastElementChild).toBe(recent().element)
    expect(recent().element.previousElementSibling).toBe(section(wrapper, 'watches').element)
    expect(recent().find('h2').text()).toBe('최근 본 공고')
  })
})
