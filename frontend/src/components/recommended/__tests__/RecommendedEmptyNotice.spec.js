// FR-USER-02.11 (디자인 시안 v2): 빈 · 오류 안내 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getConditions } from '@/api/companies'
import RecommendedEmptyNotice from '@/components/recommended/RecommendedEmptyNotice.vue'

// FR-MATCH-01.15 빈 목록 안내 컴포넌트 (체크리스트 2~7·9). 탭에 붙인 동작(1·8)은 RecommendedBidsTab.empty.spec.js.
vi.mock('@/api/companies')

// 저장한 적 없는 응답 모양 (MATCH 프론트 정한 것 25번·01.11 6번)
const EMPTY = {
  includeKeywords: [],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

let router
let wrapper

beforeEach(async () => {
  vi.resetAllMocks()
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/company/conditions', component: { template: '<div />' } },
    ],
  })
  router.push('/')
  await router.isReady()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

async function mountWith(conditions, props = {}) {
  vi.mocked(getConditions).mockResolvedValue(conditions)
  wrapper = mount(RecommendedEmptyNotice, { props, global: { plugins: [router] } })
  await flushPromises()
  return wrapper
}

const conditionsButton = () => wrapper.findAll('a, button').find((b) => b.text() === '맞춤 조건')
const lines = () => wrapper.findAll('p').map((p) => p.text())

describe('RecommendedEmptyNotice (FR-MATCH-01.15)', () => {
  it('[2] 조건을 불러오는 동안 role=status 「확인하는 중입니다」만 보인다', async () => {
    const pending = deferred()
    vi.mocked(getConditions).mockReturnValue(pending.promise)
    wrapper = mount(RecommendedEmptyNotice, { global: { plugins: [router] } })
    await flushPromises()

    expect(getConditions).toHaveBeenCalledTimes(1)
    expect(wrapper.find('[role="status"]').text()).toBe('확인하는 중입니다')
    expect(conditionsButton()).toBeUndefined()

    pending.resolve(EMPTY)
    await flushPromises()

    expect(wrapper.find('[role="status"]').exists()).toBe(false)
  })

  it('[3] 조건이 모두 비었으면 「조건을 저장하면 맞춤 공고가 보입니다」와 「맞춤 조건」 버튼(/company/conditions)이 보인다', async () => {
    await mountWith(EMPTY)

    expect(lines()).toEqual(['조건을 저장하면 맞춤 공고가 보입니다'])
    expect(conditionsButton().attributes('href')).toBe('/company/conditions')
  })

  it('[3] 「맞춤 조건」 버튼을 누르면 /company/conditions로 간다', async () => {
    await mountWith(EMPTY)

    await conditionsButton().trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.fullPath).toBe('/company/conditions')
  })

  it.each([
    ['제외 키워드만', { excludeKeywords: ['공사'] }],
    ['협상만', { negotiationOnly: true }],
  ])(
    '[4] 조건이 하나라도 있으면(%s) 「조건에 맞는 공고가 없습니다」만 있고 버튼이 없다',
    async (_l, part) => {
      await mountWith({ ...EMPTY, ...part })

      expect(lines()).toEqual(['조건에 맞는 공고가 없습니다'])
      expect(conditionsButton()).toBeUndefined()
    },
  )

  it.each([
    ['하한 0', { budgetMin: 0 }],
    ['상한만', { budgetMax: 300000000 }],
  ])('[5] 예산 칸이 있으면(%s) 예산 안내 한 줄이 더 보인다', async (_l, part) => {
    await mountWith({ ...EMPTY, excludeKeywords: ['공사'], ...part })

    expect(lines()).toEqual([
      '조건에 맞는 공고가 없습니다',
      '예산을 넣으면 금액이 공개되지 않은 공고는 나오지 않습니다',
    ])
  })

  it.each([
    ['500', new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 })],
    ['네트워크', new ApiError({ code: 'NETWORK_ERROR', message: 'x', status: 0 })],
    ['남은 401', new ApiError({ code: 'UNAUTHORIZED', message: 'x', status: 401 })],
  ])(
    '[6] 조건을 못 불러오면(%s) 「표시할 공고가 없습니다」와 「맞춤 조건」 버튼이다',
    async (_l, error) => {
      vi.mocked(getConditions).mockRejectedValue(error)
      wrapper = mount(RecommendedEmptyNotice, { global: { plugins: [router] } })
      await flushPromises()

      expect(lines()).toEqual(['표시할 공고가 없습니다'])
      expect(conditionsButton().attributes('href')).toBe('/company/conditions')
    },
  )

  describe('[7] 사전규격 탭 문구 (kind="preSpec")', () => {
    it('조건 없음 → 「조건을 저장하면 맞춤 사전규격이 보입니다」', async () => {
      await mountWith(EMPTY, { kind: 'preSpec' })

      expect(lines()).toEqual(['조건을 저장하면 맞춤 사전규격이 보입니다'])
      expect(conditionsButton()).toBeDefined()
    })

    it('맞는 것 없음 + 예산 → 「조건에 맞는 사전규격이 없습니다」·「…사전규격은 나오지 않아요」', async () => {
      await mountWith({ ...EMPTY, budgetMin: 10000000 }, { kind: 'preSpec' })

      expect(lines()).toEqual([
        '조건에 맞는 사전규격이 없습니다',
        '예산을 넣으면 금액이 공개되지 않은 사전규격은 나오지 않습니다',
      ])
    })

    it('조건을 못 불러오면 「표시할 사전규격이 없습니다」', async () => {
      vi.mocked(getConditions).mockRejectedValue(
        new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }),
      )
      wrapper = mount(RecommendedEmptyNotice, {
        props: { kind: 'preSpec' },
        global: { plugins: [router] },
      })
      await flushPromises()

      expect(lines()).toEqual(['표시할 사전규격이 없습니다'])
    })
  })

  describe('[9] 넓혀 보기 안내 (D-74)', () => {
    it.each([
      ['관심 키워드', { includeKeywords: ['클라우드'] }],
      ['관심 분류', { categories: ['SW 및 시스템 개발'] }],
    ])('공고 탭: %s가 있으면 「관심 키워드나 분류를 넓혀 보십시오」가 보인다', async (_l, part) => {
      await mountWith({ ...EMPTY, ...part })

      expect(lines()).toEqual(['조건에 맞는 공고가 없습니다', '관심 키워드나 분류를 넓혀 보십시오'])
    })

    it('공고 탭: 관심 키워드·예산이 다 있으면 넓혀 보기 → 예산 안내 순서다', async () => {
      await mountWith({ ...EMPTY, includeKeywords: ['클라우드'], budgetMax: 300000000 })

      expect(lines()).toEqual([
        '조건에 맞는 공고가 없습니다',
        '관심 키워드나 분류를 넓혀 보십시오',
        '예산을 넣으면 금액이 공개되지 않은 공고는 나오지 않습니다',
      ])
    })

    it('사전규격 탭: 관심 키워드가 있으면 「관심 키워드를 넓혀 보십시오」', async () => {
      await mountWith({ ...EMPTY, includeKeywords: ['클라우드'] }, { kind: 'preSpec' })

      expect(lines()).toEqual(['조건에 맞는 사전규격이 없습니다', '관심 키워드를 넓혀 보십시오'])
    })

    it('사전규격 탭: 분류만 있으면 넓혀 보기가 없다 (사전규격은 분류로 거르지 않는다)', async () => {
      await mountWith({ ...EMPTY, categories: ['SW 및 시스템 개발'] }, { kind: 'preSpec' })

      expect(lines()).toEqual(['조건에 맞는 사전규격이 없습니다'])
    })

    it('공고 탭: 제외 키워드·협상만 있으면 넓혀 보기가 없다', async () => {
      await mountWith({ ...EMPTY, excludeKeywords: ['공사'], negotiationOnly: true })

      expect(lines()).toEqual(['조건에 맞는 공고가 없습니다'])
    })
  })
})
