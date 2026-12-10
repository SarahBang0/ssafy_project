import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import http from '@/api/http'
import { useChatStore } from '@/stores/chat'
import PreSpecDetailView from '@/views/PreSpecDetailView.vue'

// FR-PRESPEC-01 사전규격 상세
vi.mock('@/api/http', () => ({
  default: { get: vi.fn(), post: vi.fn(), delete: vi.fn(), patch: vi.fn() },
}))

const get = vi.mocked(http.get)

const detail = (over = {}) => ({
  preSpecNo: 'R26BD00271675',
  title: '2027 스마트 민원 안내 시스템 구축',
  orderAgencyName: '서울특별시교육청',
  demandAgencyName: '서울특별시교육청',
  budgetAmount: 132000000,
  opinionCloseAt: '2099-12-06T18:00:00+09:00',
  registeredAt: '2026-12-01T09:00:00+09:00',
  bidNoticeNos: [],
  attachments: [{ fileName: null, url: 'https://example.com/a.hwp' }],
  deliveryDays: 180,
  deliveryDeadline: null,
  collectedAt: '2026-12-04T09:00:00+09:00',
  watched: false,
  memo: null,
  ...over,
})

let wrapper
async function mountAt() {
  const stub = { template: '<div />' }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/pre-specs/:preSpecNo', name: 'pre-spec-detail', component: PreSpecDetailView },
      { path: '/bids/:bidNo', component: stub },
      { path: '/recommended/pre-specs', component: stub },
    ],
  })
  await router.push('/pre-specs/R26BD00271675')
  wrapper = mount(RouterView, { global: { plugins: [router] } })
  await flushPromises()
}

describe('FR-PRESPEC-01 사전규격 상세', () => {
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => wrapper?.unmount())

  it('제목·정보 요약·첨부(순번 이름)를 보이고, 본공고가 없으면 알림 안내를 보인다', async () => {
    get.mockImplementation((url) =>
      Promise.resolve(url.endsWith('/checklist') ? { checklist: null } : detail()),
    )
    await mountAt()

    expect(get).toHaveBeenCalledWith('/pre-specs/R26BD00271675')
    expect(wrapper.find('h1').text()).toBe('2027 스마트 민원 안내 시스템 구축')
    expect(wrapper.text()).toContain('1억 3,200만원')
    expect(wrapper.text()).toContain('계약일부터 180일')
    // FR-BID-03.14: 이름 없는 첨부는 「사전규격서 n」
    expect(wrapper.text()).toContain('사전규격서 1')
    expect(wrapper.text()).not.toContain('첨부 파일 1')
    expect(wrapper.text()).toContain('본공고가 올라오면')
  })

  it('본공고가 있으면 공고 상세 링크를 보인다', async () => {
    get.mockImplementation((url) =>
      Promise.resolve(
        url.endsWith('/checklist') ? { checklist: null } : detail({ bidNoticeNos: ['R26BK01'] }),
      ),
    )
    await mountAt()

    expect(wrapper.find('a[href="/bids/R26BK01"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('본공고가 올라왔습니다')
  })

  it('없는 사전규격이면 안내를 보인다', async () => {
    get.mockRejectedValue(new ApiError({ code: 'PRE_SPEC_NOT_FOUND', status: 404, message: 'x' }))
    await mountAt()

    expect(wrapper.text()).toContain('사전규격을 찾을 수 없습니다')
  })
})

// FR-BID-03.15 (디자이너 검수): 사전규격 상세도 공고 상세와 같은 공용 「AI 분석」 버튼. 누르면 챗봇 창이 열린다
describe('AI 분석 버튼 (FR-BID-03.15)', () => {
  beforeEach(() => get.mockReset())
  afterEach(() => wrapper?.unmount())

  it('「AI 분석」 공용 버튼이 하나 있고, 누르면 챗봇 창이 열린다', async () => {
    get.mockImplementation((url) =>
      Promise.resolve(String(url).endsWith('/checklist') ? { checklist: null } : detail()),
    )
    await mountAt()

    const buttons = wrapper.findAll('.ui-ai-btn')
    expect(buttons).toHaveLength(1)
    expect(buttons[0].text()).toBe('AI 분석')

    await buttons[0].trigger('click')
    expect(useChatStore().open).toBe(true)
  })
})
