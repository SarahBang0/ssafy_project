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

  // 12/22 바뀜(예진): 제목 위 배지 대신 왼쪽 칸에 상태 하나만 둔다
  it('[4] 상태는 왼쪽 칸에 하나뿐이다: 취소됨 > 마감(서버 closed) > D-day. 제목 위 배지와 보드 단계 칩은 없다', async () => {
    await mountWith({
      recentBids: recentBidsBody([
        recentBidItem(1, { closed: true, canceled: true }),
        recentBidItem(2, { closed: true }), // closeAt은 아직 미래(12/05)
        recentBidItem(3),
      ]),
    })
    const rows = recent().findAll('article')

    expect(rows.map((row) => row.find('.watch-row__left').text())).toEqual([
      '취소됨',
      '마감',
      'D-2',
    ])
    expect(rows.map((row) => row.findAll('.v-chip').length)).toEqual([1, 1, 1])
    expect(recent().find('[data-testid="watch-chip"]').exists()).toBe(false)
    expect(recent().find('[data-testid="watch-stage"]').exists()).toBe(false)

    // 취소만 된 공고(마감 전)도 D-day 대신 「취소됨」
    wrapper.unmount()
    await mountWith({ recentBids: recentBidsBody([recentBidItem(4, { canceled: true })]) })
    expect(recent().find('.watch-row__left').text()).toBe('취소됨')
  })

  it('[5] 본 공고가 없으면 빈 문구를 보인다', async () => {
    await mountWith({ recentBids: recentBidsBody() })

    expect(recent().text()).toContain(EMPTY_TEXT)
    expect(recent().find('.summary-recent-bids__body').classes()).toContain('text-center')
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
    expect(recent().find('.summary-recent-bids__body').exists()).toBe(true) // 목록과 같은 윗선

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
