import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import PreSpecDetailView from '@/views/PreSpecDetailView.vue'

// FR-PLAN-06.6 사전규격 상세: 하트로 찜하면 준비할 것 미리보기에 바로 체크 칸이 생기고, 담다가 찜이 풀렸으면(404) 상세를 다시 부른다.
vi.mock('@/api/http', () => ({
  default: { get: vi.fn(), post: vi.fn(), delete: vi.fn(), patch: vi.fn() },
}))

const get = vi.mocked(http.get)
const post = vi.mocked(http.post)

const NO = 'R26BD00271675'
const detail = (over = {}) => ({
  preSpecNo: NO,
  title: '2027 스마트 민원 안내 시스템 구축',
  orderAgencyName: '서울특별시교육청',
  demandAgencyName: '서울특별시교육청',
  budgetAmount: 132000000,
  opinionCloseAt: '2099-12-06T18:00:00+09:00',
  registeredAt: '2026-12-01T09:00:00+09:00',
  bidNoticeNos: [],
  attachments: [],
  deliveryDays: 180,
  deliveryDeadline: null,
  collectedAt: '2026-12-04T09:00:00+09:00',
  watched: false,
  memo: null,
  ...over,
})
const checklist = {
  preSpecNo: NO,
  checklist: {
    sections: [{ name: '제출 서류', items: ['제안서', '정보보호 서약서'] }],
    citations: [],
    notice: null,
    madeAt: '2026-12-07T10:00:00+09:00',
  },
}

let wrapper
async function mountAt() {
  window.innerWidth = 1280
  window.dispatchEvent(new Event('resize'))
  useAuthStore().setLogin({ accessToken: 'a', member: { companyId: 1 } })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/pre-specs/:preSpecNo', name: 'pre-spec-detail', component: PreSpecDetailView },
      { path: '/:pathMatch(.*)*', component: { template: '<div />' } },
    ],
  })
  await router.push(`/pre-specs/${NO}`)
  wrapper = mount(RouterView, { global: { plugins: [router] } })
  await flushPromises()
}

const checks = () => wrapper.findAll('.prep tbody input[type="checkbox"]')
const note = () => wrapper.find('[data-testid="checklist-watch-note"]')

describe('FR-PLAN-06.6 사전규격 상세의 담기', () => {
  beforeEach(() => {
    get.mockReset()
    post.mockReset()
  })
  afterEach(() => wrapper?.unmount())

  it('찜하지 않았으면 안내, 하트를 누르면 바로 체크 칸과 담기 버튼이 생긴다', async () => {
    get.mockImplementation((url) =>
      Promise.resolve(url.endsWith('/checklist') ? checklist : detail()),
    )
    post.mockResolvedValue(null)
    await mountAt()
    expect(note().exists()).toBe(true)
    expect(checks()).toHaveLength(0)

    await wrapper.get('[aria-label="찜하기"]').trigger('click')
    await flushPromises()
    expect(post).toHaveBeenCalledWith(`/watches/pre-specs/${NO}`)
    expect(note().exists()).toBe(false)
    expect(checks()).toHaveLength(2)
    expect(wrapper.find('[data-testid="checklist-pick-button"]').exists()).toBe(true)
  })

  it('담다가 404 WATCH_NOT_FOUND면 상세를 다시 불러 찜 안내로 바뀐다', async () => {
    let watched = true
    get.mockImplementation((url) =>
      Promise.resolve(url.endsWith('/checklist') ? checklist : detail({ watched })),
    )
    post.mockRejectedValue(new ApiError({ code: 'WATCH_NOT_FOUND', message: 'x', status: 404 }))
    await mountAt()
    const detailCalls = () => get.mock.calls.filter(([url]) => url === `/pre-specs/${NO}`).length
    expect(detailCalls()).toBe(1)

    watched = false
    await checks()[0].setValue(true)
    await wrapper.get('[data-testid="checklist-pick-button"]').trigger('click')
    await flushPromises()
    expect(detailCalls()).toBe(2)
    expect(note().exists()).toBe(true)
    expect(checks()).toHaveLength(0)
  })
})
