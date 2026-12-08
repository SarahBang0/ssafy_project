// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'

import {
  conditionsBody,
  deferred,
  freezeNow,
  mockSummaryApis,
  mountSummary,
  preSpecItem,
  preSpecsBody,
  recommendedBidItem,
  recommendedBidsBody,
  section,
  setOwner,
} from './mypageSummaryTestHelpers'

// FR-MYPAGE-01.3 수용 기준 8번: 두 박스의 빈 문구 (조건 상태로 가른다)
vi.mock('@/api/plans', () => ({ getBoard: vi.fn() }))
vi.mock('@/api/companies', () => ({ getConditions: vi.fn() }))
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

let wrapper

beforeEach(() => {
  freezeNow()
  setOwner()
  mockSummaryApis()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.useRealTimers()
})

const preSpecs = () => section(wrapper, 'pre-specs')
const deadlines = () => section(wrapper, 'deadlines')
// 박스의 빈 문구 한 줄 (제목·링크·줄을 뺀 p)
const emptyLine = (box) => box.findAll('p').map((p) => p.text())

const SAVED = conditionsBody({ includeKeywords: ['챗봇'] })
const failure = () => {
  const rejected = Promise.reject(
    new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }),
  )
  rejected.catch(() => {})
  return rejected
}

describe('FR-MYPAGE-01.3 빈 문구 [8]', () => {
  it('[8] 조건이 비었으면 두 박스 모두 「조건을 저장하면 보입니다」 한 줄이다 (응답이 0건이어도)', async () => {
    mockSummaryApis({
      conditions: conditionsBody(),
      preSpecs: preSpecsBody([]),
      deadlines: recommendedBidsBody([]),
    })

    wrapper = await mountSummary()

    expect(emptyLine(preSpecs())).toEqual(['조건을 저장하면 보입니다'])
    expect(emptyLine(deadlines())).toEqual(['조건을 저장하면 보입니다'])
  })

  it('[8] 조건이 있고 응답이 0건이면 사전규격 「조건에 맞는 사전규격이 없습니다」', async () => {
    mockSummaryApis({ conditions: SAVED, preSpecs: preSpecsBody([]) })

    wrapper = await mountSummary()

    expect(emptyLine(preSpecs())).toEqual(['조건에 맞는 사전규격이 없습니다'])
  })

  it('[8] 조건이 있고 응답이 0건이면 마감 「3일 안에 마감되는 공고가 없습니다」', async () => {
    mockSummaryApis({ conditions: SAVED, deadlines: recommendedBidsBody([]) })

    wrapper = await mountSummary()

    expect(emptyLine(deadlines())).toEqual(['3일 안에 마감되는 공고가 없습니다'])
  })

  it('[8] 조건이 있고 응답은 있지만 거른 뒤 0줄이어도 마감은 「3일 안에 마감되는 공고가 없습니다」', async () => {
    mockSummaryApis({
      conditions: SAVED,
      deadlines: recommendedBidsBody([
        recommendedBidItem(1, { closeAt: '2026-12-09T12:00:00+09:00' }),
        recommendedBidItem(2, { closeAt: null }),
      ]),
    })

    wrapper = await mountSummary()

    expect(emptyLine(deadlines())).toEqual(['3일 안에 마감되는 공고가 없습니다'])
    expect(deadlines().find('[data-testid="deadline-row"]').exists()).toBe(false)
  })

  it('[8] 조건 응답이 아직 안 왔으면 0건 박스는 「확인하는 중입니다」(role=status)이고 조건이 오면 바뀐다', async () => {
    const pending = deferred()
    mockSummaryApis({
      conditions: pending.promise,
      preSpecs: preSpecsBody([]),
      deadlines: recommendedBidsBody([]),
    })

    wrapper = await mountSummary()

    for (const box of [preSpecs(), deadlines()]) {
      const status = box.find('p[role="status"]')
      expect(status.text()).toBe('확인하는 중입니다')
    }

    pending.resolve(SAVED)
    await mountSummaryFlush()

    expect(emptyLine(preSpecs())).toEqual(['조건에 맞는 사전규격이 없습니다'])
    expect(emptyLine(deadlines())).toEqual(['3일 안에 마감되는 공고가 없습니다'])
    expect(wrapper.find('p[role="status"]').exists()).toBe(false)
  })

  it('[8] 조건 응답이 실패했으면 「표시할 사전규격이 없습니다」·「표시할 공고가 없습니다」 (조건 없음이라고 단정하지 않는다)', async () => {
    mockSummaryApis({
      conditions: failure(),
      preSpecs: preSpecsBody([]),
      deadlines: recommendedBidsBody([]),
    })

    wrapper = await mountSummary()

    expect(emptyLine(preSpecs())).toEqual(['표시할 사전규격이 없습니다'])
    expect(emptyLine(deadlines())).toEqual(['표시할 공고가 없습니다'])
  })

  it('[8] 보일 줄이 있으면 빈 문구가 없다 (조건 상태와 상관없이)', async () => {
    for (const conditions of [conditionsBody(), SAVED, failure()]) {
      mockSummaryApis({ conditions })
      wrapper = await mountSummary()

      expect(preSpecs().find('p').exists()).toBe(false)
      expect(deadlines().find('p').exists()).toBe(false)
      wrapper.unmount()
    }
    wrapper = undefined
  })

  it('[8] 조건 응답이 오기 전이어도 보일 줄이 있으면 「확인하는 중입니다」는 없다', async () => {
    mockSummaryApis({
      conditions: new Promise(() => {}),
      preSpecs: preSpecsBody([preSpecItem(1)]),
      deadlines: recommendedBidsBody([recommendedBidItem(1)]),
    })

    wrapper = await mountSummary()

    expect(wrapper.text()).not.toContain('확인하는 중입니다')
  })

  it('[8] 「맞춤 조건」 버튼이 박스 안에 없다 (「조건 바꾸기 ▾」는 맞춤 조건 줄에만 있다)', async () => {
    mockSummaryApis({
      conditions: conditionsBody(),
      preSpecs: preSpecsBody([]),
      deadlines: recommendedBidsBody([]),
    })

    wrapper = await mountSummary()

    for (const box of [preSpecs(), deadlines()]) {
      expect(box.findAll('a').some((a) => a.attributes('href') === '/company/conditions')).toBe(
        false,
      )
      expect(box.text()).not.toContain('조건 바꾸기')
    }
    // 버튼은 맞춤 조건 줄에만 있다 (조건이 비었으면 「조건 정하기」, 있으면 「조건 바꾸기 ▾」)
    expect(section(wrapper, 'conditions').find('[data-testid="conditions-toggle"]').text()).toBe(
      '조건 정하기',
    )
    wrapper.unmount()

    mockSummaryApis({
      conditions: conditionsBody({ includeKeywords: ['챗봇'] }),
      preSpecs: preSpecsBody([]),
      deadlines: recommendedBidsBody([]),
    })
    wrapper = await mountSummary()
    expect(section(wrapper, 'conditions').find('[data-testid="conditions-toggle"]').text()).toBe(
      '조건 바꾸기',
    )
    for (const box of [preSpecs(), deadlines()]) {
      expect(box.text()).not.toContain('조건 바꾸기')
      expect(box.find('button').exists()).toBe(false)
    }
  })
})

// 조건 응답을 늦게 풀어 준 뒤 화면을 한 번 더 그리게 한다
async function mountSummaryFlush() {
  const { flushPromises } = await import('@vue/test-utils')
  await flushPromises()
}
