// FR-BID-08.4(12/22, 요구사항 변경): 맨 아래 「최근 본 공고」 칸이 생겨 구역 제목(h2) 기대 목록 두 곳 끝에 더했다 (예진 승인). 앞 순서는 그대로.
// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-MYPAGE-01.8(12/08): 확정 시안 C1에 맞춰 제목 · 문구 · 순서만 고쳤다 (「입찰 관리」→「입찰 현황」, 「찜한 공고 진행 · N건」→「찜한 공고 진행 N건」,
// 「입찰 보드 열기 →」→「입찰 진행 보드 열기 ›」, 「찜한 공고 · 마감순」→「· 마감 임박순」, 「전체 보기 →」→「전체 보기 ›」, 찜한 공고 구역은 두 박스 뒤로). 부르는 값 · 링크 주소는 그대로.
import { flushPromises } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
import { getBoard } from '@/api/plans'
import { getConditions } from '@/api/companies'
import { getWatches } from '@/api/watches'
import { useAuthStore } from '@/stores/auth'

import {
  boardBody,
  conditionsBody,
  deferred,
  freezeNow,
  mockSummaryApis,
  mountSummary,
  planCard,
  section,
  statusTexts,
  watchItem,
  watchesBody,
} from './mypageSummaryTestHelpers'

// FR-MYPAGE-01.2 수용 기준 1·2번: 요청·구역별 상태·순서와 제목. (h2 순서는 FR-MYPAGE-01.3 수용 기준 3번으로 두 박스 제목이 뒤에 붙는다) (○시 기준은 .collectedAt, 구역 내용은 .plan·.watches·.conditions)
vi.mock('@/api/plans', () => ({ getBoard: vi.fn() }))
vi.mock('@/api/companies', () => ({ getConditions: vi.fn() }))
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const apiError = (status, code = 'INTERNAL_ERROR') => new ApiError({ code, message: 'x', status })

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

const retryButton = (name) => section(wrapper, name).find('.retry-notice__button')

describe('FR-MYPAGE-01.2 요약 화면 요청 [1]', () => {
  it('[1] 들어오면 getBoard·getWatches·getConditions를 각각 한 번, 응답을 기다리지 않고 함께 부른다', async () => {
    const never = () => new Promise(() => {})
    mockSummaryApis({ board: never(), watches: never(), conditions: never() })

    wrapper = await mountSummary()

    expect(getBoard).toHaveBeenCalledTimes(1)
    expect(getWatches).toHaveBeenCalledTimes(1)
    expect(getConditions).toHaveBeenCalledTimes(1)
  })

  it('[1] 인자: getBoard()는 인자 없이, getWatches는 { sort: closeAt, size: 20 }', async () => {
    wrapper = await mountSummary()

    expect(getBoard).toHaveBeenCalledWith()
    expect(getWatches).toHaveBeenCalledWith({ sort: 'closeAt', size: 20 })
  })
})

describe('FR-MYPAGE-01.2 구역별 로딩·실패 [2]', () => {
  it('[2] 응답 전에는 세 구역 모두 읽기용 「…불러오는 중이에요」 role=status 가 있다', async () => {
    const never = () => new Promise(() => {})
    mockSummaryApis({ board: never(), watches: never(), conditions: never() })

    wrapper = await mountSummary()

    expect(statusTexts(wrapper)).toEqual([
      '맞춤 조건을 불러오는 중입니다',
      '찜한 공고 진행을 불러오는 중입니다',
      '찜한 공고를 불러오는 중입니다',
    ])
    expect(wrapper.find('.retry-notice').exists()).toBe(false)
  })

  it('[2] 응답이 오면 불러오는 중 안내는 사라진다', async () => {
    wrapper = await mountSummary()

    expect(statusTexts(wrapper)).toEqual([])
  })

  it.each([
    ['plan', '찜한 공고 진행을 불러오지 못했습니다'],
    ['watches', '찜한 공고를 불러오지 못했습니다'],
    ['conditions', '맞춤 조건을 불러오지 못했습니다'],
  ])(
    '[2] %s 구역만 실패하면 그 구역에 「%s」 + 「다시 시도」, 나머지는 정상이다',
    async (name, message) => {
      const failing = Promise.reject(apiError(500))
      failing.catch(() => {})
      mockSummaryApis({
        board: name === 'plan' ? failing : boardBody([planCard(1, 'NOTICE')]),
        watches: name === 'watches' ? failing : watchesBody([watchItem(1)]),
        conditions: name === 'conditions' ? failing : conditionsBody({ includeKeywords: ['챗봇'] }),
      })

      wrapper = await mountSummary()

      expect(section(wrapper, name).text()).toContain(message)
      expect(retryButton(name).text()).toBe('다시 시도')
      expect(wrapper.findAll('.retry-notice')).toHaveLength(1)
      const others = ['plan', 'watches', 'conditions'].filter((n) => n !== name)
      for (const other of others) {
        expect(section(wrapper, other).find('.retry-notice').exists()).toBe(false)
      }
    },
  )

  it('[2] 「다시 시도」는 그 구역 요청만 다시 부르고, 성공하면 그 구역이 정상으로 바뀐다', async () => {
    const failing = Promise.reject(apiError(500))
    failing.catch(() => {})
    mockSummaryApis({ watches: failing })
    wrapper = await mountSummary()
    vi.mocked(getWatches).mockResolvedValue(watchesBody([watchItem(7)]))

    await retryButton('watches').trigger('click')
    await flushPromises()

    expect(getWatches).toHaveBeenCalledTimes(2)
    expect(getBoard).toHaveBeenCalledTimes(1)
    expect(getConditions).toHaveBeenCalledTimes(1)
    expect(section(wrapper, 'watches').text()).toContain('찜한 공고 7')
    expect(wrapper.find('.retry-notice').exists()).toBe(false)
  })

  it('[2] 다시 부르는 동안 「다시 시도」가 막히고, 연타해도 요청은 한 번이다', async () => {
    const failing = Promise.reject(apiError(500))
    failing.catch(() => {})
    mockSummaryApis({ board: failing })
    wrapper = await mountSummary()
    const second = deferred()
    vi.mocked(getBoard).mockReturnValue(second.promise)

    await retryButton('plan').trigger('click')
    await retryButton('plan').trigger('click')
    await retryButton('plan').trigger('click')

    expect(retryButton('plan').element.disabled).toBe(true)
    expect(getBoard).toHaveBeenCalledTimes(2)

    second.resolve(boardBody([planCard(1, 'PREP')]))
    await flushPromises()

    expect(section(wrapper, 'plan').text()).toContain('찜한 공고 진행 1건')
  })

  it('[2] 다시 시도가 또 실패하면 실패 안내가 그대로고 버튼은 다시 눌린다', async () => {
    const failing = Promise.reject(apiError(500))
    failing.catch(() => {})
    mockSummaryApis({ conditions: failing })
    wrapper = await mountSummary()
    vi.mocked(getConditions).mockRejectedValue(apiError(500))

    await retryButton('conditions').trigger('click')
    await flushPromises()

    expect(section(wrapper, 'conditions').text()).toContain('맞춤 조건을 불러오지 못했습니다')
    expect(retryButton('conditions').element.disabled).toBe(false)
  })

  it('[2] 401이고 로그인이 비었으면 오류 없이 그 구역은 로딩을 유지한다', async () => {
    const auth = useAuthStore()
    expect(auth.isLoggedIn).toBe(false)
    mockSummaryApis({ board: Promise.reject(apiError(401, 'UNAUTHORIZED')) })

    wrapper = await mountSummary()

    expect(wrapper.find('.retry-notice').exists()).toBe(false)
    expect(statusTexts(wrapper)).toEqual(['찜한 공고 진행을 불러오는 중입니다'])
  })

  it('[2] 401이어도 로그인 상태가 남아 있으면(재발급 뒤 또 401) 일반 실패처럼 보인다', async () => {
    useAuthStore().setLogin({ accessToken: 'token', member: { id: 1 } })
    mockSummaryApis({ watches: Promise.reject(apiError(401, 'UNAUTHORIZED')) })

    wrapper = await mountSummary()

    expect(section(wrapper, 'watches').text()).toContain('찜한 공고를 불러오지 못했습니다')
  })
})

describe('FR-MYPAGE-01.2 순서·제목 [3]', () => {
  it('[3] h1 「입찰 현황」 아래 h2가 「맞춤 조건」 → 「찜한 공고 진행 N건」 → 「곧 나올 사전규격」 → 「마감이 가까운 맞춤 공고」 → 「찜한 공고 · 마감 임박순」 → 「최근 본 공고」 순서다', async () => {
    mockSummaryApis({ board: boardBody([planCard(1, 'NOTICE'), planCard(2, 'NOTICE')]) })

    wrapper = await mountSummary()

    expect(wrapper.findAll('h1').map((h) => h.text())).toEqual(['입찰 현황'])
    expect(wrapper.findAll('h2').map((h) => h.text())).toEqual([
      '맞춤 조건',
      '찜한 공고 진행 2건',
      '곧 나올 사전규격',
      '마감이 가까운 맞춤 공고',
      '찜한 공고 · 마감 임박순',
      '최근 본 공고',
    ])
  })

  it('[3] 로딩·실패 중에도 구역 제목은 순서대로 있다 (건수 없이)', async () => {
    const never = () => new Promise(() => {})
    mockSummaryApis({ board: never(), watches: never(), conditions: never() })

    wrapper = await mountSummary()

    expect(wrapper.findAll('h2').map((h) => h.text())).toEqual([
      '맞춤 조건',
      '찜한 공고 진행',
      '곧 나올 사전규격',
      '마감이 가까운 맞춤 공고',
      '찜한 공고 · 마감 임박순',
      '최근 본 공고',
    ])
  })
})
