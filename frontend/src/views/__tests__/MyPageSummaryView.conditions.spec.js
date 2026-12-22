// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
import { getConditions } from '@/api/companies'

import {
  conditionsBody,
  freezeNow,
  mockSummaryApis,
  mountSummary,
  section,
  setOwner,
} from './mypageSummaryTestHelpers'

// FR-MYPAGE-01.2 수용 기준 8~10번 맞춤 조건 한 줄. 줄은 FR-MATCH-01.25에서 ConditionsBar(종류별 배지)로 바뀌었다 (정한 것 36·37·39·41·47번).
vi.mock('@/api/plans', () => ({ getBoard: vi.fn() }))
vi.mock('@/api/companies', () => ({ getConditions: vi.fn() }))
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const EMPTY_TEXT = '아직 맞춤 조건이 없습니다'

let wrapper

beforeEach(() => {
  freezeNow()
  setOwner()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.useRealTimers()
})

const line = () => section(wrapper, 'conditions')
const badges = () =>
  line()
    .findAll('[data-testid="condition-badge"]')
    .map((c) => c.text())
// 종류별 묶음: 머리글(있으면)과 배지 글자
const groups = () =>
  line()
    .findAll('[data-testid^="condition-group-"]')
    .map((g) => ({
      kind: g.attributes('data-testid').replace('condition-group-', ''),
      title: g.find('span.text-caption')?.exists() ? g.find('span.text-caption').text() : null,
      values: g.findAll('[data-testid="condition-badge"]').map((b) => b.text()),
    }))

async function mountWith(overrides) {
  mockSummaryApis({ conditions: conditionsBody(overrides) })
  wrapper = await mountSummary()
}

describe('FR-MYPAGE-01.2 맞춤 조건 배지 [9] (FR-MATCH-01.25: 종류별 배지)', () => {
  it('[9] 키워드 2·제외 1·예산 5천만~3억·분류 2·협상이면 머리글 「관심」·「제외」·「예산」·「분류」 뒤에 값마다 배지 하나, 협상은 머리글 없이 「제안서 평가만」이다', async () => {
    await mountWith({
      includeKeywords: ['시스템 구축', '챗봇'],
      excludeKeywords: ['임대'],
      budgetMin: 50000000,
      budgetMax: 300000000,
      categories: ['A', 'B'],
      negotiationOnly: true,
    })

    expect(groups()).toEqual([
      { kind: 'include', title: '관심', values: ['시스템 구축', '챗봇'] },
      { kind: 'exclude', title: '제외', values: ['임대'] },
      { kind: 'budget', title: '예산', values: ['5,000만원 ~ 3억원'] },
      { kind: 'category', title: '분류', values: ['A', 'B'] },
      { kind: 'negotiation', title: null, values: ['제안서 평가만'] },
    ])
  })

  it('[9] 키워드가 5개 이하이면 모두 보이고 「+N」이 없다', async () => {
    await mountWith({ includeKeywords: ['a', 'b', 'c', 'd', 'e'] })

    expect(badges()).toEqual(['a', 'b', 'c', 'd', 'e'])
    expect(line().find('[data-testid="condition-more"]').exists()).toBe(false)
  })

  it('[9] 관심 키워드 7개는 앞 5개와 「+2」이고, 「+2」를 누르면 나머지가 펼쳐지고 「접기」가 생긴다 (종류마다 5개)', async () => {
    await mountWith({
      includeKeywords: ['a', 'b', 'c', 'd', 'e', 'f', 'g'],
      categories: ['A', 'B', 'C', 'D', 'E', 'F'],
    })

    expect(badges()).toEqual(['a', 'b', 'c', 'd', 'e', 'A', 'B', 'C', 'D', 'E'])
    expect(
      line()
        .findAll('[data-testid="condition-more"]')
        .map((b) => b.text()),
    ).toEqual(['+2', '+1'])

    await line().find('[data-testid="condition-more"]').trigger('click')

    expect(badges()).toHaveLength(13)
    expect(line().find('[data-testid="condition-collapse"]').exists()).toBe(true)
  })

  it.each([
    { name: '하한만', budget: { budgetMin: 50000000 }, text: '5,000만원 이상' },
    { name: '상한만', budget: { budgetMax: 300000000 }, text: '3억원 이하' },
    { name: '하한 0', budget: { budgetMin: 0 }, text: '0원 이상' },
    {
      name: '둘 다',
      budget: { budgetMin: 50000000, budgetMax: 300000000 },
      text: '5,000만원 ~ 3억원',
    },
  ])('[9] 예산 $name이면 「$text」 배지 하나다', async ({ budget, text }) => {
    await mountWith(budget)

    expect(badges()).toEqual([text])
  })

  it('[9] 분류가 1개 이상일 때만 분류 묶음, negotiationOnly가 true일 때만 「제안서 평가만」이다', async () => {
    await mountWith({ categories: ['A'] })
    expect(groups()).toEqual([{ kind: 'category', title: '분류', values: ['A'] }])
    wrapper.unmount()

    await mountWith({ negotiationOnly: true })
    expect(groups()).toEqual([{ kind: 'negotiation', title: null, values: ['제안서 평가만'] }])
  })

  it('[9] 제외 키워드만 있어도 비지 않은 조건이라 「제외」 배지가 보이고 「없어요」는 없다', async () => {
    await mountWith({ excludeKeywords: ['유지보수', '임대'] })

    expect(groups()).toEqual([{ kind: 'exclude', title: '제외', values: ['유지보수', '임대'] }])
    expect(line().text()).not.toContain(EMPTY_TEXT)
  })

  it('[9] 조건이 비었으면 배지 대신 「아직 맞춤 조건이 없습니다」와 「조건 정하기」 버튼이 보인다', async () => {
    await mountWith({})

    expect(badges()).toEqual([])
    expect(line().text()).toContain(EMPTY_TEXT)
    expect(line().find('[data-testid="conditions-toggle"]').text()).toBe('조건 정하기')
  })

  it('[9] 조건이 있으면 「아직 맞춤 조건이 없습니다」는 없고 「조건 바꾸기」 버튼이 있다', async () => {
    await mountWith({ negotiationOnly: true })

    expect(line().text()).not.toContain(EMPTY_TEXT)
    expect(line().find('[data-testid="conditions-toggle"]').text()).toBe('조건 바꾸기')
  })

  it('[9] 「조건 바꾸기」는 링크가 아니다: /company/conditions 링크가 줄에도 화면에도 없다', async () => {
    await mountWith({ includeKeywords: ['챗봇'] })

    expect(wrapper.find('a[href="/company/conditions"]').exists()).toBe(false)
    expect(line().find('a').exists()).toBe(false)
  })

  it('[9] getConditions는 이 화면에서 한 번만 부른다', async () => {
    await mountWith({ includeKeywords: ['챗봇'] })

    expect(getConditions).toHaveBeenCalledTimes(1)
  })
})

describe('FR-MYPAGE-01.2 맞춤 조건 실패 [10]', () => {
  it('[10] 실패하면 「맞춤 조건을 불러오지 못했습니다」 + 「다시 시도」, 제목은 두고 「조건 바꾸기」 버튼은 없다 (정한 것 47번)', async () => {
    const failing = Promise.reject(
      new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }),
    )
    failing.catch(() => {})
    mockSummaryApis({ conditions: failing })

    wrapper = await mountSummary()

    expect(line().text()).toContain('맞춤 조건을 불러오지 못했습니다')
    expect(line().find('.retry-notice__button').text()).toBe('다시 시도')
    expect(line().find('h2').text()).toBe('맞춤 조건')
    expect(line().find('[data-testid="conditions-toggle"]').exists()).toBe(false)
    expect(line().text()).not.toContain('조건 바꾸기')
    expect(line().text()).not.toContain('조건 정하기')
    expect(line().text()).not.toContain(EMPTY_TEXT)
  })

  it('[10] 다시 시도가 성공하면 배지가 새 값으로 바뀌고 실패 안내가 사라진다', async () => {
    const failing = Promise.reject(
      new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }),
    )
    failing.catch(() => {})
    mockSummaryApis({ conditions: failing })
    wrapper = await mountSummary()
    vi.mocked(getConditions).mockResolvedValue(
      conditionsBody({ includeKeywords: ['새 키워드'], negotiationOnly: true }),
    )

    await line().find('.retry-notice__button').trigger('click')
    await flushPromises()

    expect(getConditions).toHaveBeenCalledTimes(2)
    expect(badges()).toEqual(['새 키워드', '제안서 평가만'])
    expect(line().find('.retry-notice').exists()).toBe(false)
  })
})
