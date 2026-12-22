// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-MYPAGE-01.8(12/08): 확정 시안 C1에 맞춰 제목 · 문구 · 순서만 고쳤다 (「입찰 관리」→「입찰 현황」, 「찜한 공고 진행 · N건」→「찜한 공고 진행 N건」,
// 「입찰 보드 열기 →」→「입찰 진행 보드 열기 ›」, 「찜한 공고 · 마감순」→「· 마감 임박순」, 「전체 보기 →」→「전체 보기 ›」, 찜한 공고 구역은 두 박스 뒤로). 부르는 값 · 링크 주소는 그대로.
import { flushPromises } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
import { getBoard } from '@/api/plans'
import { getConditions, saveConditions } from '@/api/companies'
import { getWatches } from '@/api/watches'
import { getCategories } from '@/api/categories'
import ConditionBadges from '@/components/conditions/ConditionBadges.vue'
import ConditionsBar from '@/components/conditions/ConditionsBar.vue'
import { useToastStore } from '@/stores/toast'

import {
  conditionsBody,
  deferred,
  freezeNow,
  mockSummaryApis,
  NOW,
  mountSummary,
  preSpecItem,
  preSpecsBody,
  recommendedBidItem,
  recommendedBidsBody,
  recommendedMocks,
  section,
  setOwner,
} from './mypageSummaryTestHelpers'

// FR-MATCH-01.25 입찰 관리 요약의 맞춤 조건 줄 (화면 체크리스트 1·2·4~8, 3은 MyPageSummaryView.conditions.spec.js [9], 9는 사람이 본다).
// 줄·박스·폼은 실제로 그린다. 저장은 [4]·[6]에서 박스 폼으로 하고, 나머지는 줄의 saved를 일으킨다.
vi.mock('@/api/plans', () => ({ getBoard: vi.fn() }))
vi.mock('@/api/companies', () => ({ getConditions: vi.fn(), saveConditions: vi.fn() }))
vi.mock('@/api/categories', () => ({ getCategories: vi.fn() }))
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const SAVED = conditionsBody({ includeKeywords: ['클라우드'] })
const NEXT = conditionsBody({ includeKeywords: ['챗봇'], budgetMin: 50000000 })

// 시각은 다른 요약 spec처럼 2026-12-03 10:00 KST로 고정한다 (BUG-661).
// 도우미 공고의 마감 12/04 17:00이 D-3 안에 들어야 해서, 실제 시각이 마감을 지나도 통과한다.
// Date를 얼리면 Vue가 같은 시각에 붙은 상위 요소의 이벤트 핸들러를 건너뛰므로, Enter만 시계를 1초 옮겨 보낸다 (saveThroughBox).
let wrapper

beforeEach(() => {
  freezeNow()
  setOwner()
  vi.mocked(saveConditions).mockReset()
  vi.mocked(saveConditions).mockResolvedValue(undefined)
  vi.mocked(getCategories).mockReset()
  vi.mocked(getCategories).mockResolvedValue({ groups: [], collectedAt: null })
  mockSummaryApis({ conditions: SAVED })
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.useRealTimers()
})

const bar = () => wrapper.findComponent(ConditionsBar)
const line = () => section(wrapper, 'conditions')
const preSpecs = () => section(wrapper, 'pre-specs')
const deadlines = () => section(wrapper, 'deadlines')
const toggle = () => wrapper.find('[data-testid="conditions-toggle"]')
const buttonByText = (text) => wrapper.findAll('button').find((b) => b.text() === text)
const badgeTexts = () =>
  line()
    .findAll('[data-testid="condition-badge"]')
    .map((b) => b.text())
const preSpecCalls = () => recommendedMocks.preSpecs.mock.calls.map(([params]) => params)
const bidCalls = () => recommendedMocks.bids.mock.calls.map(([params]) => params)
const statusLines = (box) => box.findAll('[role="status"]').map((e) => e.text())
const emptyLine = (box) => box.findAll('p').map((p) => p.text())

// 저장이 끝난 것처럼 줄의 saved를 일으킨다
async function emitSaved(payload) {
  bar().vm.$emit('saved', payload)
  await flushPromises()
}

// 박스를 열고 관심 키워드를 하나 더해 「저장하고 다시 보기」를 누른다
async function saveThroughBox(keyword) {
  await toggle().trigger('click')
  await flushPromises()
  const input = wrapper.find('#conditions-include-keyword')
  await input.setValue(keyword)
  // Vue는 이벤트의 timeStamp가 핸들러가 붙은 시각보다 앞서면 건너뛴다. 얼린 시계에서는 1초 옮겨야 Enter가 닿는다.
  vi.setSystemTime(new Date(NOW.getTime() + 1000))
  input.element.dispatchEvent(
    new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true }),
  )
  await flushPromises()
  await buttonByText('저장하고 다시 보기').trigger('click')
  await flushPromises()
}

describe('입찰 관리 요약의 맞춤 조건 줄 (FR-MATCH-01.25)', () => {
  it('[1] 순서는 h1 「입찰 현황」 → 맞춤 조건 줄 → 찜한 공고 진행 → 두 박스 → 찜한 공고다', async () => {
    wrapper = await mountSummary()

    const order = [
      wrapper.find('h1'),
      bar(),
      section(wrapper, 'plan'),
      preSpecs(),
      deadlines(),
      section(wrapper, 'watches'),
    ].map((w) => w.element)
    for (let i = 1; i < order.length; i += 1) {
      expect(
        order[i - 1].compareDocumentPosition(order[i]) & Node.DOCUMENT_POSITION_FOLLOWING,
      ).toBeTruthy()
    }
    expect(bar().element).toBe(line().element)
  })

  it('[2] 줄은 heading이 always인 ConditionsBar이고 h2 「맞춤 조건」이 있으며 흐리게 하는 배지가 없다', async () => {
    mockSummaryApis({
      conditions: conditionsBody({
        includeKeywords: ['챗봇'],
        categories: ['A'],
        negotiationOnly: true,
      }),
    })
    wrapper = await mountSummary()

    expect(bar().props('heading')).toBe('always')
    expect(bar().props('dimmedKinds')).toEqual([])
    expect(bar().find('h2').text()).toBe('맞춤 조건')
    expect(bar().find('h2').classes()).not.toContain('d-md-none')
    expect(wrapper.findComponent(ConditionBadges).props('dimmedKinds')).toEqual([])
    expect(line().find('.condition-badge--dimmed').exists()).toBe(false)
  })

  it('[4] 박스로 저장하면 배지는 보낸 값이고 두 박스만 한 번씩 더 부른다 (보드·찜·조건은 그대로)', async () => {
    wrapper = await mountSummary({ attach: true })
    expect(preSpecCalls()).toEqual([{ page: 1, size: 3 }])
    expect(bidCalls()).toEqual([{ sort: 'closeAt', page: 1, size: 3 }])

    await saveThroughBox('챗봇')

    const sent = vi.mocked(saveConditions).mock.calls[0][0]
    expect(sent.includeKeywords).toEqual(['클라우드', '챗봇'])
    expect(preSpecCalls()).toEqual([
      { page: 1, size: 3 },
      { page: 1, size: 3 },
    ])
    expect(bidCalls()).toEqual([
      { sort: 'closeAt', page: 1, size: 3 },
      { sort: 'closeAt', page: 1, size: 3 },
    ])
    expect(getBoard).toHaveBeenCalledTimes(1)
    expect(getWatches).toHaveBeenCalledTimes(1)
    expect(getConditions).toHaveBeenCalledTimes(1)
    expect(wrapper.findComponent(ConditionBadges).props('conditions')).toEqual(sent)
    expect(badgeTexts()).toEqual(['클라우드', '챗봇'])
    // FR-BID-01.64 4-1(12/21): 글자 안내 「조건을 저장했습니다」 → 토스트 「맞춤 조건이 저장되었습니다」로 기대만 고쳤다
    expect(line().find('[data-testid="conditions-saved"]').exists()).toBe(false)
    expect(useToastStore().message).toBe('맞춤 조건이 저장되었습니다')
  })

  it('[5] 저장한 조건이 비면 두 박스는 응답이 있어도 「조건을 저장하면 보입니다」 한 줄이다', async () => {
    mockSummaryApis({ conditions: SAVED })
    wrapper = await mountSummary()
    expect(preSpecs().text()).toContain('사전규격 1')
    recommendedMocks.preSpecs.mockResolvedValue(preSpecsBody([]))
    recommendedMocks.bids.mockResolvedValue(recommendedBidsBody([]))

    await emitSaved(conditionsBody())

    expect(line().text()).toContain('아직 맞춤 조건이 없습니다')
    expect(emptyLine(preSpecs())).toEqual(['조건을 저장하면 보입니다'])
    expect(emptyLine(deadlines())).toEqual(['조건을 저장하면 보입니다'])
    expect(preSpecs().text()).not.toContain('사전규격 1')
  })

  it('[6] 다시 부르는 동안 두 박스는 로딩 모양이고, 응답이 오면 새 내용이 된다', async () => {
    wrapper = await mountSummary()
    expect(preSpecs().text()).toContain('사전규격 1')
    expect(deadlines().text()).toContain('맞춤 공고 1')
    const nextPreSpecs = deferred()
    const nextBids = deferred()
    recommendedMocks.preSpecs.mockReturnValue(nextPreSpecs.promise)
    recommendedMocks.bids.mockReturnValue(nextBids.promise)

    await emitSaved(NEXT)

    expect(statusLines(preSpecs())).toEqual(['사전규격을 불러오는 중입니다'])
    expect(statusLines(deadlines())).toEqual(['마감이 가까운 맞춤 공고를 불러오는 중입니다'])
    expect(preSpecs().text()).not.toContain('사전규격 1')
    expect(badgeTexts()).toEqual(['챗봇', '5,000만원 이상'])

    nextPreSpecs.resolve(preSpecsBody([preSpecItem(7)]))
    nextBids.resolve(recommendedBidsBody([recommendedBidItem(8)]))
    await flushPromises()

    expect(preSpecs().text()).toContain('사전규격 7')
    expect(deadlines().text()).toContain('맞춤 공고 8')
    expect(statusLines(preSpecs())).toEqual([])
    expect(statusLines(deadlines())).toEqual([])
  })

  it('[6] 다시 부르기가 실패하면 그 박스에 「다시 시도」가 나오고, 누르면 그 박스만 다시 부른다', async () => {
    wrapper = await mountSummary()
    const failing = Promise.reject(new ApiError({ code: 'X', message: 'x', status: 500 }))
    failing.catch(() => {})
    recommendedMocks.preSpecs.mockReturnValueOnce(failing)

    await emitSaved(NEXT)

    expect(preSpecs().find('.retry-notice').exists()).toBe(true)
    expect(deadlines().find('.retry-notice').exists()).toBe(false)
    recommendedMocks.preSpecs.mockResolvedValue(preSpecsBody([preSpecItem(9)]))

    await preSpecs().find('.retry-notice__button').trigger('click')
    await flushPromises()

    expect(preSpecs().text()).toContain('사전규격 9')
    expect(preSpecCalls()).toHaveLength(3)
    expect(bidCalls()).toHaveLength(2)
  })

  it('[7] 저장 요청 중 화면을 떠나면 저장이 끝나도 두 박스를 다시 부르지 않는다', async () => {
    const pending = deferred()
    vi.mocked(saveConditions).mockReturnValue(pending.promise)
    wrapper = await mountSummary()
    await toggle().trigger('click')
    await flushPromises()
    await buttonByText('저장하고 다시 보기').trigger('click')
    await flushPromises()
    expect(saveConditions).toHaveBeenCalledTimes(1)

    wrapper.unmount()
    wrapper = undefined
    pending.resolve()
    await flushPromises()

    expect(preSpecCalls()).toHaveLength(1)
    expect(bidCalls()).toHaveLength(1)
    expect(getConditions).toHaveBeenCalledTimes(1)
  })

  it('[8] 조건을 못 받으면 「조건 바꾸기」 없이 「다시 시도」만 있고, 성공하면 버튼이 생기며 저장은 그때부터 된다', async () => {
    const failing = Promise.reject(new ApiError({ code: 'X', message: 'x', status: 500 }))
    failing.catch(() => {})
    mockSummaryApis({ conditions: failing })
    wrapper = await mountSummary()

    expect(line().find('.retry-notice__button').text()).toBe('다시 시도')
    expect(toggle().exists()).toBe(false)
    expect(line().text()).not.toContain('조건 바꾸기')
    vi.mocked(getConditions).mockResolvedValue(SAVED)

    await line().find('.retry-notice__button').trigger('click')
    await flushPromises()

    expect(getConditions).toHaveBeenCalledTimes(2)
    expect(toggle().text()).toBe('조건 바꾸기')
    expect(badgeTexts()).toEqual(['클라우드'])
    expect(preSpecCalls()).toHaveLength(1)
  })
})
