// FR-USER-02.11 (디자인 시안 v2): 빈 · 오류 안내 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getConditions } from '@/api/companies'
import RecommendedEmptyNotice from '@/components/recommended/RecommendedEmptyNotice.vue'

// FR-MATCH-01.24 틀이 조건을 속성으로 내려 줄 때의 빈 목록 안내. 속성이 없을 때(스스로 부름)는 RecommendedEmptyNotice.spec.js.
vi.mock('@/api/companies')

const EMPTY = {
  includeKeywords: [],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}
const SAVED = { ...EMPTY, includeKeywords: ['클라우드'] }

let router
let wrapper

beforeEach(async () => {
  vi.resetAllMocks()
  router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/', component: { template: '<div />' } }],
  })
  router.push('/')
  await router.isReady()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

function mountWith(props) {
  wrapper = mount(RecommendedEmptyNotice, {
    props,
    global: { plugins: [router] },
  })
  return flushPromises()
}

describe('RecommendedEmptyNotice 속성으로 받은 조건 (FR-MATCH-01.24)', () => {
  it('conditionsStatus가 있으면 getConditions를 부르지 않는다: loading은 「확인하는 중입니다」, error는 「표시할 공고가 없습니다」', async () => {
    await mountWith({ conditionsStatus: 'loading' })
    expect(wrapper.text()).toContain('확인하는 중입니다')

    await wrapper.setProps({ conditionsStatus: 'error' })
    expect(wrapper.text()).toContain('표시할 공고가 없습니다')
    expect(getConditions).not.toHaveBeenCalled()
  })

  it('ready면 받은 조건으로 판정하고, 조건이 바뀌면 다시 판정한다', async () => {
    await mountWith({ conditionsStatus: 'ready', conditions: EMPTY })
    expect(wrapper.text()).toContain('조건을 저장하면 맞춤 공고가 보입니다')

    await wrapper.setProps({ conditions: SAVED })

    expect(wrapper.text()).toContain('조건에 맞는 공고가 없습니다')
    expect(wrapper.text()).toContain('관심 키워드나 분류를 넓혀 보십시오')
    expect(getConditions).not.toHaveBeenCalled()
  })
})
