// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
import { getBoard } from '@/api/plans'
import { getConditions } from '@/api/companies'
import { getWatches } from '@/api/watches'
import { useAuthStore } from '@/stores/auth'

import {
  boardBody,
  deferred,
  freezeNow,
  mockSummaryApis,
  mountSummary,
  reportedCollectedAt,
  preSpecItem,
  preSpecsBody,
  recommendedMocks,
  recommendedBidItem,
  recommendedBidsBody,
  section,
  watchesBody,
} from './mypageSummaryTestHelpers'

// FR-MYPAGE-01.3 수용 기준 2·3·9번: 두 박스의 요청·배치·실패. (줄·문구는 .preSpecs·.deadlines·.boxEmpty, 알약은 .collectedAt·.preSpecsCollectedAt)
vi.mock('@/api/plans', () => ({ getBoard: vi.fn() }))
vi.mock('@/api/companies', () => ({ getConditions: vi.fn() }))
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const apiError = (status = 500, code = 'INTERNAL_ERROR') =>
  new ApiError({ code, message: 'x', status })
const failure = (status, code) => {
  const rejected = Promise.reject(apiError(status, code))
  rejected.catch(() => {})
  return rejected
}

let wrapper

beforeEach(() => {
  freezeNow()
  mockSummaryApis()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.useRealTimers()
})

const preSpecs = () => section(wrapper, 'pre-specs')
const deadlines = () => section(wrapper, 'deadlines')

describe('FR-MYPAGE-01.3 요청 [2]', () => {
  it('[2] 들어오면 사전규격·마감 박스 요청을 각각 한 번, 01.2 세 요청과 함께 응답을 기다리지 않고 부른다', async () => {
    const never = () => new Promise(() => {})
    mockSummaryApis({
      board: never(),
      watches: never(),
      conditions: never(),
      preSpecs: never(),
      deadlines: never(),
    })

    wrapper = await mountSummary()

    expect(getBoard).toHaveBeenCalledTimes(1)
    expect(getWatches).toHaveBeenCalledTimes(1)
    expect(getConditions).toHaveBeenCalledTimes(1)
    expect(recommendedMocks.preSpecs).toHaveBeenCalledTimes(1)
    expect(recommendedMocks.bids).toHaveBeenCalledTimes(1)
  })

  it('[2] 인자: 사전규격은 { page: 1, size: 3 }, 마감 박스는 { sort: closeAt, page: 1, size: 3 }', async () => {
    wrapper = await mountSummary()

    expect(recommendedMocks.preSpecs).toHaveBeenCalledWith({ page: 1, size: 3 })
    expect(recommendedMocks.bids).toHaveBeenCalledWith({ sort: 'closeAt', page: 1, size: 3 })
  })

  it('[2] 응답 전에는 두 박스 모두 읽기용 「…불러오는 중이에요」 role=status가 있고 줄은 없다', async () => {
    const never = () => new Promise(() => {})
    mockSummaryApis({ preSpecs: never(), deadlines: never() })

    wrapper = await mountSummary()

    expect(preSpecs().find('[role="status"]').text()).toBe('사전규격을 불러오는 중입니다')
    expect(deadlines().find('[role="status"]').text()).toBe(
      '마감이 가까운 맞춤 공고를 불러오는 중입니다',
    )
    expect(wrapper.find('[data-testid="pre-spec-row"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="deadline-row"]').exists()).toBe(false)
  })

  it('[2] 401이고 로그인이 비었으면 오류 없이 그 박스는 로딩을 유지한다', async () => {
    expect(useAuthStore().isLoggedIn).toBe(false)
    mockSummaryApis({
      preSpecs: failure(401, 'UNAUTHORIZED'),
      deadlines: failure(401, 'UNAUTHORIZED'),
    })

    wrapper = await mountSummary()

    expect(wrapper.find('.retry-notice').exists()).toBe(false)
    expect(preSpecs().find('[role="status"]').text()).toBe('사전규격을 불러오는 중입니다')
    expect(deadlines().find('[role="status"]').exists()).toBe(true)
  })

  it('[2] 401이어도 로그인 상태가 남아 있으면 일반 실패처럼 보인다', async () => {
    useAuthStore().setLogin({ accessToken: 'token', member: { id: 1 } })
    mockSummaryApis({ deadlines: failure(401, 'UNAUTHORIZED') })

    wrapper = await mountSummary()

    expect(deadlines().text()).toContain('공고를 불러오지 못했습니다')
  })

  it('[2] 겹친 요청은 마지막 요청의 응답만 반영한다 (다시 시도 중 앞 요청의 늦은 응답은 버린다)', async () => {
    // 첫 요청: 실패 → 「다시 시도」로 두 번째 요청 시작. 두 번째가 먼저 성공한 뒤 늦게 오는 값은 없다 (실패는 이미 반영됨).
    const second = deferred()
    recommendedMocks.preSpecs
      .mockReset()
      .mockImplementationOnce(() => failure())
      .mockImplementationOnce(() => second.promise)
    wrapper = await mountSummary()

    await preSpecs().find('.retry-notice__button').trigger('click')
    expect(preSpecs().find('.retry-notice__button').element.disabled).toBe(true)
    second.resolve(preSpecsBody([preSpecItem(5)]))
    await flushPromises()

    expect(preSpecs().text()).toContain('사전규격 5')
    expect(recommendedMocks.preSpecs).toHaveBeenCalledTimes(2)
  })
})

describe('FR-MYPAGE-01.3 배치 [3]', () => {
  // FR-MYPAGE-01.8(12/08): 확정 시안 C1은 두 박스가 찜 구역 앞이라 순서 기대값만 고쳤다
  it('[3] 맞춤 조건 줄 → 진행 → 사전규격 박스 → 마감 박스 → 찜 구역 순서로 나온다 (C1, 정한 것 51번을 바꿈)', async () => {
    wrapper = await mountSummary()

    const order = ['conditions', 'plan', 'pre-specs', 'deadlines', 'watches'].map(
      (name) => section(wrapper, name).element,
    )
    for (let i = 1; i < order.length; i += 1) {
      expect(
        order[i - 1].compareDocumentPosition(order[i]) & Node.DOCUMENT_POSITION_FOLLOWING,
      ).toBeTruthy()
    }
  })

  it('[3] 두 박스는 한 행에서 cols=12 md=6 칸이다 (md 이상 나란히, 360은 한 열)', async () => {
    wrapper = await mountSummary()

    for (const box of [preSpecs(), deadlines()]) {
      const col = box.element.parentElement
      expect(col.classList.contains('v-col-12')).toBe(true)
      expect(col.classList.contains('v-col-md-6')).toBe(true)
    }
    expect(preSpecs().element.parentElement.parentElement).toBe(
      deadlines().element.parentElement.parentElement,
    )
  })

  it('[3] 마감 박스 제목 옆에 「D-3 이내」가 있고 건수는 어디에도 없다', async () => {
    mockSummaryApis({
      preSpecs: preSpecsBody([preSpecItem(1), preSpecItem(2)]),
      deadlines: recommendedBidsBody([recommendedBidItem(1), recommendedBidItem(2)]),
    })

    wrapper = await mountSummary()

    expect(deadlines().find('h2').text()).toBe('마감이 가까운 맞춤 공고')
    expect(deadlines().text()).toContain('D-3 이내')
    expect(preSpecs().find('h2').text()).toBe('곧 나올 사전규격')
    expect(preSpecs().text()).not.toMatch(/\d+건/)
    expect(deadlines().text()).not.toMatch(/\d+건/)
  })
})

describe('FR-MYPAGE-01.3 박스 실패·다시 시도 [9]', () => {
  it.each([
    ['pre-specs', '사전규격을 불러오지 못했습니다'],
    ['deadlines', '공고를 불러오지 못했습니다'],
  ])(
    '[9] %s 박스만 실패하면 그 박스에 「%s」 + 「다시 시도」, 다른 박스·01.2 구역은 정상이다',
    async (name, message) => {
      mockSummaryApis({
        board: boardBody([]),
        watches: watchesBody([]),
        preSpecs: name === 'pre-specs' ? failure() : preSpecsBody([preSpecItem(1)]),
        deadlines: name === 'deadlines' ? failure() : recommendedBidsBody([recommendedBidItem(1)]),
      })

      wrapper = await mountSummary()

      const failing = section(wrapper, name)
      expect(failing.text()).toContain(message)
      expect(failing.find('.retry-notice__button').text()).toBe('다시 시도')
      expect(wrapper.findAll('.retry-notice')).toHaveLength(1)
      const other = section(wrapper, name === 'pre-specs' ? 'deadlines' : 'pre-specs')
      expect(other.find('.retry-notice').exists()).toBe(false)
      expect(other.text()).toContain(name === 'pre-specs' ? '맞춤 공고 1' : '사전규격 1')
      for (const s of ['plan', 'watches', 'conditions']) {
        expect(section(wrapper, s).find('.retry-notice').exists()).toBe(false)
      }
    },
  )

  it('[9] 「다시 시도」는 그 박스 요청만 다시 부르고, 성공하면 줄이 보인다', async () => {
    recommendedMocks.bids.mockReset()
    recommendedMocks.bids
      .mockImplementationOnce(() => failure())
      .mockImplementationOnce(() => Promise.resolve(recommendedBidsBody([recommendedBidItem(7)])))
    wrapper = await mountSummary()
    recommendedMocks.preSpecs.mockClear()
    vi.mocked(getBoard).mockClear()

    await deadlines().find('.retry-notice__button').trigger('click')
    await flushPromises()

    expect(recommendedMocks.bids).toHaveBeenCalledTimes(2)
    expect(recommendedMocks.preSpecs).not.toHaveBeenCalled()
    expect(getBoard).not.toHaveBeenCalled()
    expect(deadlines().text()).toContain('맞춤 공고 7')
    expect(deadlines().find('.retry-notice').exists()).toBe(false)
  })

  it('[9] 다시 시도해도 now는 그대로다 (같은 now로 D-3를 다시 판정한다)', async () => {
    recommendedMocks.bids.mockReset()
    recommendedMocks.bids
      .mockImplementationOnce(() => failure())
      .mockImplementationOnce(() =>
        Promise.resolve(
          recommendedBidsBody([recommendedBidItem(1, { closeAt: '2026-12-06T23:59:00+09:00' })]),
        ),
      )
    wrapper = await mountSummary()
    vi.setSystemTime(new Date('2026-12-04T10:00:00+09:00')) // 시계가 하루 가도 화면의 now는 처음 값

    await deadlines().find('.retry-notice__button').trigger('click')
    await flushPromises()

    expect(deadlines().find('[data-testid="dday-chip"]').text()).toBe('D-3')
  })

  it('[9] 조건 응답이 실패해도 박스 응답은 그대로 보인다 (조건 구역만 실패)', async () => {
    mockSummaryApis({ conditions: failure() })

    wrapper = await mountSummary()

    expect(preSpecs().text()).toContain('사전규격 1')
    expect(deadlines().text()).toContain('맞춤 공고 1')
    expect(section(wrapper, 'conditions').find('.retry-notice').exists()).toBe(true)
  })
})

// FR-MYPAGE-01.11 (디자이너 검수 12/08): 「입찰 관리」 옆 알약을 없애고 같은 값을 묶음 틀(LNB 상자)로 넘긴다
describe('FR-MYPAGE-01.3 collectedAt 세 번째 후보 [10]', () => {
  const pill = () => wrapper.find('[data-testid="collected-at"]')
  const lastReported = () => reportedCollectedAt().at(-1)

  it('[10] 보드·찜이 모두 실패하면 마감 박스 응답 시각을 넘긴다', async () => {
    mockSummaryApis({
      board: failure(),
      watches: failure(),
      deadlines: recommendedBidsBody([recommendedBidItem(1)], '2026-12-03T08:30:00+09:00'),
    })

    wrapper = await mountSummary()

    expect(lastReported()).toBe('2026-12-03T08:30:00+09:00')
    expect(pill().exists()).toBe(false)
  })

  it('[10] 보드·찜이 모두 null이어도 마감 박스 응답 시각이다', async () => {
    mockSummaryApis({
      board: boardBody([], null),
      watches: watchesBody([], null),
      deadlines: recommendedBidsBody([], '2026-12-03T08:30:00+09:00'),
    })

    wrapper = await mountSummary()

    expect(lastReported()).toBe('2026-12-03T08:30:00+09:00')
    expect(pill().exists()).toBe(false)
  })

  it('[10] 보드나 찜에 값이 있으면 마감 박스 값은 쓰지 않는다', async () => {
    mockSummaryApis({
      board: boardBody([], null),
      watches: watchesBody([], '2026-12-03T09:00:00+09:00'),
      deadlines: recommendedBidsBody([], '2026-12-03T08:30:00+09:00'),
    })

    wrapper = await mountSummary()

    expect(lastReported()).toBe('2026-12-03T09:00:00+09:00')
  })

  it('[10] 마감 박스도 실패하면 알약이 없다', async () => {
    mockSummaryApis({ board: failure(), watches: failure(), deadlines: failure() })

    wrapper = await mountSummary()

    expect(reportedCollectedAt()).toEqual([])
    expect(pill().exists()).toBe(false)
  })

  it('[10] 사전규격 박스 응답 시각은 기준 시각 후보가 아니다', async () => {
    mockSummaryApis({
      board: failure(),
      watches: failure(),
      preSpecs: preSpecsBody([], '2026-12-03T07:00:00+09:00'),
      deadlines: recommendedBidsBody([], null),
    })

    wrapper = await mountSummary()

    expect(reportedCollectedAt()).toEqual([])
    expect(pill().exists()).toBe(false)
  })
})
