import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import http from '@/api/http'
import AgencyDetailView from '@/views/AgencyDetailView.vue'

// FR-REVIEW-01 기관 상세 화면
vi.mock('@/api/http', () => ({
  default: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
}))

const get = vi.mocked(http.get)

const bid = (n, over = {}) => ({
  bidNoticeNo: `R26BK${n}`,
  bidNoticeOrd: '000',
  title: `공고 ${n}`,
  demandAgencyName: '서울특별시교육청',
  estimatedPrice: 120000000,
  budgetAmount: null,
  closeAt: '2099-12-05T18:00:00+09:00',
  noticeKind: '등록공고',
  isNegotiation: false,
  watched: false,
  ...over,
})

const dist = { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 }
const agency = (over = {}) => ({
  agencyCode: '7010000',
  agencyName: '서울특별시교육청',
  reviewSummary: {
    reviewCount: 18,
    companyCount: 12,
    averages: { change: 4.0, payment: 4.6, communication: 4.2 },
    distributions: { change: dist, payment: dist, communication: dist },
  },
  openBids: { items: [bid(1)], totalCount: 2 },
  recentBids: { items: [bid(2)], totalCount: 12 },
  ...over,
})

let wrapper
async function mountAt(path = '/agencies/7010000') {
  const stub = { template: '<div />' }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/agencies/:agencyCode', name: 'agency-detail', component: AgencyDetailView },
      { path: '/bids', component: stub },
      { path: '/bids/:bidNo', component: stub },
      { path: '/posts', component: stub },
    ],
  })
  await router.push(path)
  wrapper = mount(RouterView, { global: { plugins: [router] } })
  await flushPromises()
}

describe('FR-REVIEW-01 기관 상세', () => {
  // 중괄호가 없으면 목 함수가 반환돼 Vitest가 정리 함수로 다시 부른다
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => wrapper?.unmount())

  it('기관 이름·정보 요약·진행 중 공고를 보인다', async () => {
    get.mockResolvedValue(agency())
    await mountAt()

    expect(get).toHaveBeenCalledWith('/agencies/7010000')
    expect(wrapper.find('h1').text()).toBe('서울특별시교육청')
    expect(wrapper.text()).toContain('리뷰를 남긴 회사')
    expect(wrapper.text()).toContain('4.6')
    expect(wrapper.text()).toContain('공고 1')
  })

  it('「최근 공고」 탭을 누르면 최근 공고와 기관명 검색 링크를 보인다', async () => {
    get.mockResolvedValue(agency())
    await mountAt()
    await wrapper.find('[data-tab="recent"]').trigger('click')

    expect(wrapper.text()).toContain('공고 2')
    const link = wrapper.findAll('a').find((a) => a.text().includes('전체 공고에서 보기'))
    expect(link.attributes('href')).toContain('/bids?agency=')
  })

  it('[BUG-1395] 「전체 공고에서 보기」 링크에 기관 이름 · 수요기관 코드 · 마감 지난 공고 포함이 담긴다', async () => {
    get.mockResolvedValue(agency())
    await mountAt()
    await wrapper.find('[data-tab="recent"]').trigger('click')

    const link = wrapper.findAll('a').find((a) => a.text().includes('전체 공고에서 보기'))
    const href = new URL(link.attributes('href'), 'http://x')
    expect(href.pathname).toBe('/bids')
    expect(href.searchParams.get('agency')).toBe('서울특별시교육청')
    expect(href.searchParams.get('agencyCode')).toBe('7010000')
    expect(href.searchParams.get('includeClosed')).toBe('true')
  })

  it('공고가 없으면 빈 안내를 보인다', async () => {
    get.mockResolvedValue(agency({ openBids: { items: [], totalCount: 0 } }))
    await mountAt()

    expect(wrapper.text()).toContain('진행 중인 공고가 없습니다')
  })

  it.each([
    ['AGENCY_NOT_FOUND', 404, '기관을 찾을 수 없습니다'],
    ['NETWORK_ERROR', undefined, '기관 정보를 불러오지 못했습니다'],
  ])('%s(%s) 오류면 「%s」', async (code, status, text) => {
    get.mockRejectedValue(new ApiError({ code, status, message: 'x' }))
    await mountAt()

    expect(wrapper.text()).toContain(text)
  })
})

// FR-FOLLOW-03.9: 기관 상세 머리줄의 팔로우 버튼
describe('FR-FOLLOW-03.9 기관 상세 팔로우 버튼', () => {
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => wrapper?.unmount())

  it('머리줄 순서는 아바타·이름·[팔로우 · 리뷰 쓰기] 묶음이다', async () => {
    get.mockResolvedValue(agency())
    await mountAt()

    const head = wrapper.find('.agency-head')
    const children = Array.from(head.element.children)
    expect(children[1].tagName).toBe('H1')
    const actions = children[2]
    expect(children).toHaveLength(3)
    const buttons = Array.from(actions.querySelectorAll('button'))
    expect(buttons[0].textContent.trim()).toBe('팔로우')
    expect(buttons[1].textContent.trim()).toBe('리뷰 쓰기')
    expect(buttons).toHaveLength(2)
  })

  it.each([
    [{ following: true }, '팔로잉'],
    [{ following: false }, '팔로우'],
    [{}, '팔로우'],
  ])('상세 응답 %j면 버튼이 「%s」이고 기관 이름이 접근 이름에 든다', async (over, text) => {
    get.mockResolvedValue(agency(over))
    await mountAt()

    const button = wrapper.find('.agency-follow__button')
    expect(button.text()).toBe(text)
    expect(button.attributes('aria-label')).toBe(`서울특별시교육청 ${text}`)
  })
})

// FR-REVIEW-01.8: 기관 상세 공고 목록 기준 시각 = 서버 collectedAt (FR-REVIEW-01.9, 07 기관 상세)
describe('FR-REVIEW-01.8 기관 상세 기준 시각', () => {
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => wrapper?.unmount())

  const collected = () => wrapper.find('[data-testid="agency-collected"]')

  it('collectedAt이 있으면 공고 탭 위에 「M월 D일 HH:mm 기준 · 실시간이 아닙니다」를 KST로 보인다', async () => {
    get.mockResolvedValue(agency({ collectedAt: '2026-12-08T10:00:00+09:00' }))
    await mountAt()

    expect(collected().text()).toBe('12월 8일 10:00 기준 · 실시간이 아닙니다')

    await wrapper.find('[data-tab="recent"]').trigger('click')
    expect(collected().text()).toBe('12월 8일 10:00 기준 · 실시간이 아닙니다')
  })

  it('다른 시간대로 와도 KST로 바꿔 보인다', async () => {
    get.mockResolvedValue(agency({ collectedAt: '2026-12-08T01:30:00Z' }))
    await mountAt()

    expect(collected().text()).toBe('12월 8일 10:30 기준 · 실시간이 아닙니다')
  })

  it.each([
    ['null', null],
    ['없음', undefined],
    ['읽을 수 없는 값', 'not-a-date'],
  ])('collectedAt이 %s이면 기준 시각 줄을 숨기고 나머지는 그대로 보인다', async (_, value) => {
    get.mockResolvedValue(agency({ collectedAt: value }))
    await mountAt()

    expect(collected().exists()).toBe(false)
    expect(wrapper.find('h1').text()).toBe('서울특별시교육청')
    expect(wrapper.text()).toContain('공고 1')
  })

  it('리뷰 탭에서는 기준 시각 줄이 없다 (공공데이터가 아니다)', async () => {
    get.mockImplementation((url) =>
      url === '/agencies/7010000'
        ? Promise.resolve(agency({ collectedAt: '2026-12-08T10:00:00+09:00' }))
        : Promise.resolve({ items: [], page: 1, size: 20, totalCount: 0 }),
    )
    await mountAt()
    await wrapper.find('[data-tab="review"]').trigger('click')
    await flushPromises()

    expect(collected().exists()).toBe(false)
  })
})

// BUG-1309: 응답이 빨리 오면 뼈대 화면이 번쩍이지 않게, 뼈대 조각은 처음 잠깐 투명했다가 나타나는 공통 클래스를 단다
describe('기관 상세 뼈대 화면 늦게 보이기 (BUG-1309)', () => {
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => wrapper?.unmount())

  it('불러오는 동안 뼈대 조각에 ui-skeleton-delay가 있고, 「불러오는 중」 알림은 바로 있다', async () => {
    get.mockReturnValue(new Promise(() => {}))
    await mountAt()

    expect(wrapper.find('.v-skeleton-loader').classes()).toContain('ui-skeleton-delay')
    expect(wrapper.find('[role="status"]').text()).toContain('기관 정보를 불러오는 중입니다')
  })
})
