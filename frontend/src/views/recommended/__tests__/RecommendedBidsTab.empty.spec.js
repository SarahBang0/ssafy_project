// FR-USER-02.11 (디자인 시안 v2): 빈 · 오류 안내 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-MATCH-01.26(12/08): 맞춤 공고가 카드에서 줄로 바뀌어 .bid-card → .bid-row (선택자만 고침)
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView } from 'vue-router'

import { refresh } from '@/api/auth'
import { getConditions } from '@/api/companies'
import { getRecommendedBids } from '@/api/recommended'
import router from '@/router'

// FR-MATCH-01.15 맞춤 공고 탭에 붙인 빈 목록 안내 (체크리스트 1·8). 문구별 판정은 RecommendedEmptyNotice.spec.js.
// 실제 라우터로 /recommended를 열고, 맞춤 공고 API는 주소별로 정해 둔 응답을 돌려주는 목이다.
vi.mock('@/api/auth')
vi.mock('@/api/companies')
vi.mock('@/api/recommended')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}
const EMPTY_CONDITIONS = {
  includeKeywords: [],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}
const SAVED_CONDITIONS = { ...EMPTY_CONDITIONS, includeKeywords: ['클라우드'] }

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

function bid(n) {
  return {
    bidNoticeNo: `R26BK0000000${n}`,
    bidNoticeOrd: '000',
    title: `공고 ${n}`,
    demandAgencyName: '○○시',
    estimatedPrice: 120000000,
    budgetAmount: null,
    closeAt: '2099-12-05T17:00:00+09:00',
    noticeKind: '등록공고',
    isNegotiation: false,
    watched: false,
    score: 1,
  }
}

function list({ items = [], totalCount = items.length, page = 1 } = {}) {
  return { items, page, size: 20, totalCount, collectedAt: null }
}

// 다음 호출들이 돌려줄 응답 (앞에서부터 하나씩)
let responses
let wrapper

async function mountAt(path) {
  await router.push('/')
  await router.push(path)
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

async function goTo(path) {
  await router.push(path)
  await flushPromises()
}

beforeEach(() => {
  vi.resetAllMocks()
  responses = []
  vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })
  vi.mocked(getRecommendedBids).mockImplementation(() => Promise.resolve(responses.shift()))
})

afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  await router.replace('/')
})

describe('RecommendedBidsTab 빈 목록 안내 (FR-MATCH-01.15)', () => {
  it('[1] totalCount 0이면 getConditions를 한 번 부르고 판정한 안내가 보인다', async () => {
    vi.mocked(getConditions).mockResolvedValue(EMPTY_CONDITIONS)
    responses = [list()]

    await mountAt('/recommended')

    expect(getConditions).toHaveBeenCalledTimes(1)
    expect(wrapper.text()).toContain('조건을 저장하면 맞춤 공고가 보입니다')
    expect(wrapper.find('.list-pagination').exists()).toBe(false)
  })

  it.each([
    ['목록이 있으면', list({ items: [bid(1)] })],
    ['쪽 초과면', list({ items: [], totalCount: 5, page: 9 })],
  ])('[1] %s 안내가 getConditions를 따로 부르지 않는다 (틀의 한 번뿐)', async (_l, response) => {
    responses = [response]

    await mountAt('/recommended?page=9')

    expect(getConditions).toHaveBeenCalledTimes(1)
  })

  // 01.24: 조건은 틀이 한 번 받아 안내가 따라간다. 정렬을 바꿔 또 빈 목록이 와도 다시 부르지 않는다.
  it('[8] 정렬을 바꿔 또 빈 목록을 받아도 getConditions는 한 번이고 같은 판정이다', async () => {
    vi.mocked(getConditions).mockResolvedValue(EMPTY_CONDITIONS)
    responses = [list(), list()]
    await mountAt('/recommended')
    expect(wrapper.text()).toContain('조건을 저장하면 맞춤 공고가 보입니다')

    await goTo('/recommended?sort=closeAt')

    expect(getConditions).toHaveBeenCalledTimes(1)
    expect(wrapper.text()).toContain('조건을 저장하면 맞춤 공고가 보입니다')
  })

  it('[8] 틀의 조건 응답이 늦으면 목록이 바뀌어도 「확인하는 중입니다」이고, 응답이 오면 판정한다', async () => {
    const late = deferred()
    vi.mocked(getConditions).mockReturnValueOnce(late.promise)
    responses = [list(), list()]
    await mountAt('/recommended')
    expect(wrapper.text()).toContain('확인하는 중입니다')

    await goTo('/recommended?sort=price')
    expect(wrapper.text()).toContain('확인하는 중입니다')

    late.resolve(SAVED_CONDITIONS)
    await flushPromises()

    expect(getConditions).toHaveBeenCalledTimes(1)
    expect(wrapper.text()).toContain('조건에 맞는 공고가 없습니다')
    expect(wrapper.text()).not.toContain('확인하는 중입니다')
  })

  it('[8] 빈 목록에서 목록이 있는 쪽으로 바뀌면 안내가 사라지고 늦게 온 조건 응답도 보이지 않는다', async () => {
    const late = deferred()
    vi.mocked(getConditions).mockReturnValueOnce(late.promise)
    responses = [list(), list({ items: [bid(1)] })]
    await mountAt('/recommended')

    await goTo('/recommended?sort=closeAt')
    late.resolve(EMPTY_CONDITIONS)
    await flushPromises()

    expect(getConditions).toHaveBeenCalledTimes(1)
    expect(wrapper.findAll('.bid-row')).toHaveLength(1)
    expect(wrapper.text()).not.toContain('조건을 저장하면 맞춤 공고가 보입니다')
    expect(wrapper.text()).not.toContain('확인하는 중입니다')
  })
})
