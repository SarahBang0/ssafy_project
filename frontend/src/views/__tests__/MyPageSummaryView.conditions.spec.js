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
} from './mypageSummaryTestHelpers'

// FR-MYPAGE-01.2 수용 기준 8~10번 ③ 맞춤 조건 한 줄
vi.mock('@/api/plans', () => ({ getBoard: vi.fn() }))
vi.mock('@/api/companies', () => ({ getConditions: vi.fn() }))
vi.mock('@/api/watches', () => ({
  getWatches: vi.fn(),
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const EMPTY_TEXT = '저장한 맞춤 조건이 없어요'

let wrapper

beforeEach(() => {
  freezeNow()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.useRealTimers()
})

const line = () => section(wrapper, 'conditions')
const chips = () =>
  line()
    .findAll('[data-testid="condition-chip"]')
    .map((c) => c.text())

async function mountWith(overrides) {
  mockSummaryApis({ conditions: conditionsBody(overrides) })
  wrapper = await mountSummary()
}

describe('FR-MYPAGE-01.2 ③ 맞춤 조건 칩 [9]', () => {
  it('[9] 키워드 4·예산 5천만~3억·분류 2·협상이면 키워드 3 + 「+1」·예산·「분류 2개」·「협상 계약만」 칩이다', async () => {
    await mountWith({
      includeKeywords: ['시스템 구축', '챗봇', '유지관리', '빅데이터'],
      budgetMin: 50000000,
      budgetMax: 300000000,
      categories: ['A', 'B'],
      negotiationOnly: true,
    })

    expect(chips()).toEqual([
      '시스템 구축',
      '챗봇',
      '유지관리',
      '+1',
      '5,000만원 ~ 3억원',
      '분류 2개',
      '협상 계약만',
    ])
  })

  it('[9] 키워드가 3개 이하이면 「+N」이 없다', async () => {
    await mountWith({ includeKeywords: ['a', 'b', 'c'] })

    expect(chips()).toEqual(['a', 'b', 'c'])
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
  ])('[9] 예산 $name이면 「$text」 칩 하나다', async ({ budget, text }) => {
    await mountWith(budget)

    expect(chips()).toEqual([text])
  })

  it('[9] 분류가 1개 이상일 때만 「분류 N개」, negotiationOnly가 true일 때만 「협상 계약만」이다', async () => {
    await mountWith({ categories: ['A'] })
    expect(chips()).toEqual(['분류 1개'])
    wrapper.unmount()

    await mountWith({ negotiationOnly: true })
    expect(chips()).toEqual(['협상 계약만'])
  })

  it('[9] 제외 키워드는 다른 칩이 있으면 칩이 없다', async () => {
    await mountWith({ includeKeywords: ['챗봇'], excludeKeywords: ['유지보수', '임대'] })

    expect(chips()).toEqual(['챗봇'])
    expect(line().text()).not.toContain('제외')
  })

  it('[9] 위 칩이 하나도 없고 제외 키워드만 2개이면 「제외 키워드 2개」 칩 하나이고 「없어요」는 없다', async () => {
    await mountWith({ excludeKeywords: ['유지보수', '임대'] })

    expect(chips()).toEqual(['제외 키워드 2개'])
    expect(line().text()).not.toContain(EMPTY_TEXT)
  })

  it('[9] 제외 키워드만 있어도 예산 같은 다른 칩이 있으면 제외 칩은 없다', async () => {
    await mountWith({ excludeKeywords: ['임대'], budgetMax: 0 })

    expect(chips()).toEqual(['0원 이하'])
  })

  it('[9] 조건이 비었으면 칩 대신 「저장한 맞춤 조건이 없어요」가 보인다', async () => {
    await mountWith({})

    expect(chips()).toEqual([])
    expect(line().text()).toContain(EMPTY_TEXT)
  })

  it('[9] 조건이 있으면 「저장한 맞춤 조건이 없어요」는 없다', async () => {
    await mountWith({ negotiationOnly: true })

    expect(line().text()).not.toContain(EMPTY_TEXT)
  })

  it.each([
    ['조건이 있을 때', { includeKeywords: ['챗봇'] }],
    ['조건이 비었을 때', {}],
  ])(
    '[9] 제목 줄 오른쪽 「조건 바꾸기 →」는 %s도 /company/conditions로 간다',
    async (_n, overrides) => {
      await mountWith(overrides)

      const link = line()
        .findAll('a')
        .find((a) => a.text() === '조건 바꾸기 →')
      expect(link.attributes('href')).toBe('/company/conditions')
    },
  )

  it('[9] getConditions는 이 화면에서 한 번만 부른다', async () => {
    await mountWith({ includeKeywords: ['챗봇'] })

    expect(getConditions).toHaveBeenCalledTimes(1)
  })
})

describe('FR-MYPAGE-01.2 ③ 맞춤 조건 실패 [10]', () => {
  it('[10] 실패하면 「맞춤 조건을 불러오지 못했어요」 + 「다시 시도」, 제목과 「조건 바꾸기 →」는 둔다', async () => {
    const failing = Promise.reject(
      new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }),
    )
    failing.catch(() => {})
    mockSummaryApis({ conditions: failing })

    wrapper = await mountSummary()

    expect(line().text()).toContain('맞춤 조건을 불러오지 못했어요')
    expect(line().find('.retry-notice__button').text()).toBe('다시 시도')
    expect(line().find('h2').text()).toBe('맞춤 조건')
    expect(
      line()
        .findAll('a')
        .some((a) => a.text() === '조건 바꾸기 →'),
    ).toBe(true)
    expect(line().text()).not.toContain(EMPTY_TEXT)
  })

  it('[10] 다시 시도가 성공하면 칩이 새 값으로 바뀌고 실패 안내가 사라진다', async () => {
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
    expect(chips()).toEqual(['새 키워드', '협상 계약만'])
    expect(line().find('.retry-notice').exists()).toBe(false)
  })
})
