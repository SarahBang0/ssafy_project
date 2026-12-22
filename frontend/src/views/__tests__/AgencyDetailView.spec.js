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
const review = {
  reviewId: 1,
  ratingChange: 4,
  ratingPayment: 5,
  ratingCommunication: 3,
  content: '내용',
  createdAt: '2026-12-01T10:00:00+09:00',
  updatedAt: '2026-12-01T10:00:00+09:00',
  mine: false,
  author: { companyId: 7, companyName: '○○건설', withdrawn: false },
}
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
let testRouter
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
  testRouter = router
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
    expect(wrapper.text()).toContain('참가가 확인된 회사') // FR-REVIEW-04.10 (D-106): 라벨 변경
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

// FR-REVIEW-01.11 배포 검수 2차: 숫자 카드 · 기관 코드 자리 · 탭 이름 · 공고 줄 · 탭 주소 · 요약
describe('FR-REVIEW-01.11 기관 상세 배포 검수 2차', () => {
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => wrapper?.unmount())

  const withOverall = () =>
    agency({
      reviewSummary: {
        reviewCount: 18,
        companyCount: 12,
        averages: { change: 4.0, payment: 4.6, communication: 4.2, overall: 4.3 },
        distributions: { change: dist, payment: dist, communication: dist },
      },
      collectedAt: '2026-12-08T10:00:00+09:00',
    })

  it('숫자 칸은 4개이고 평균 별점 칸에 「리뷰 n」이 붙는다. 세부 별점 · 기관 코드 칸은 없다', async () => {
    get.mockResolvedValue(withOverall())
    await mountAt()

    const cells = wrapper.findAll('.agency-stats__cell')
    expect(cells.map((cell) => cell.find('dt').text())).toEqual([
      '진행 중 공고',
      '전체 공고',
      '평균 별점',
      '참가가 확인된 회사', // FR-REVIEW-04.10 (D-106): 라벨 변경
    ])
    expect(cells.map((cell) => cell.find('.ui-num').text())).toEqual(['2건', '12건', '4.3', '12곳'])
    expect(cells[2].find('.agency-stats__note').text()).toBe('리뷰 18')
    expect(wrapper.find('.agency-stats').text()).not.toContain('기관 코드')
  })

  it('기관 코드는 기관명 아래 작은 글이다', async () => {
    get.mockResolvedValue(agency())
    await mountAt()

    const code = wrapper.find('[data-testid="agency-code"]')
    expect(code.text()).toBe('기관 코드 7010000')
    expect(code.element.previousElementSibling).toBe(wrapper.find('.agency-head').element)
    expect(wrapper.find('.agency-head h1').text()).toBe('서울특별시교육청')
  })

  it('탭 이름에는 숫자가 없다', async () => {
    get.mockResolvedValue(withOverall())
    await mountAt()

    expect(wrapper.findAll('[role="tab"]').map((tab) => tab.text())).toEqual([
      '진행 중 공고',
      '최근 공고',
      '리뷰',
    ])
  })

  it('마감된 공고는 공통 공고 줄에서 「마감」 칩으로 보이고, 「전체 공고에서 보기 →」는 UiMoreLink다', async () => {
    get.mockResolvedValue(
      agency({
        openBids: { items: [bid(1, { closeAt: '2020-01-01T18:00:00+09:00' })], totalCount: 1 },
        recentBids: { items: [bid(2, { closeAt: '2020-01-01T18:00:00+09:00' })], totalCount: 1 },
      }),
    )
    await mountAt()

    expect(wrapper.find('li .bid-row .ui-chip').text()).toBe('마감')
    await wrapper.find('[data-tab="recent"]').trigger('click')
    expect(wrapper.find('li .bid-row .ui-chip').text()).toBe('마감')
    expect(wrapper.find('a.ui-more-link').text()).toContain('전체 공고에서 보기')
  })

  it('탭은 주소 ?tab=에 담기고(replace, 다른 쿼리 보존) 주소가 바뀌면 탭이 따라간다', async () => {
    get.mockResolvedValue(withOverall())
    await mountAt('/agencies/7010000?tab=recent&x=1')
    const selected = () => wrapper.find('[role="tab"][aria-selected="true"]').attributes('data-tab')
    expect(selected()).toBe('recent')

    // 탭을 바꾸면 주소 쿼리가 바뀌고 기록은 쌓이지 않는다
    const position = testRouter.options.history.state.position
    get.mockImplementation((url) =>
      url === '/agencies/7010000'
        ? Promise.resolve(withOverall())
        : Promise.resolve({ items: [], page: 1, size: 8, totalCount: 0 }),
    )
    await wrapper.find('[data-tab="review"]').trigger('click')
    await flushPromises()
    expect(testRouter.currentRoute.value.query).toEqual({ tab: 'reviews', x: '1' })
    expect(testRouter.options.history.state.position).toBe(position)
    expect(selected()).toBe('review')

    // 주소가 바뀌면(뒤로 가기) 탭이 따라간다. 없거나 틀린 값은 진행 중
    await testRouter.push({ query: { tab: 'recent' } })
    await flushPromises()
    expect(selected()).toBe('recent')
    await testRouter.push({ query: { tab: 'nope' } })
    await flushPromises()
    expect(selected()).toBe('open')
  })

  it('요약에는 「리뷰 쓰기」가 없고(머리줄에만 있다) 기준 시각은 탭 줄 오른쪽 끝에 있다', async () => {
    get.mockResolvedValue(withOverall())
    await mountAt()

    expect(wrapper.find('.review-summary').text()).not.toContain('리뷰 쓰기')
    expect(wrapper.find('.agency-head__actions').text()).toContain('리뷰 쓰기')
    const collected = wrapper.find('[data-testid="agency-collected"]')
    expect(collected.element.closest('.ui-tabs')).not.toBeNull()
    expect(collected.text()).toBe('12월 8일 10:00 기준 · 실시간이 아닙니다')
  })
})

// FR-MYPAGE-01.34 수용 기준 1: 리뷰 탭의 정렬 칸은 탭 줄에 있고, 바꾸면 1쪽부터 그 정렬로 다시 부른다
describe('FR-MYPAGE-01.34 기관 상세 리뷰 정렬 칸', () => {
  beforeEach(() => {
    get.mockReset()
    get.mockImplementation((url, config) =>
      url === '/agencies/7010000'
        ? Promise.resolve(agency())
        : Promise.resolve({ items: [], page: config.params.page, size: 8, totalCount: 0 }),
    )
  })
  afterEach(() => wrapper?.unmount())

  const sortField = () => wrapper.find('.ui-tabs [aria-haspopup="listbox"]')

  it('정렬 칸은 리뷰 탭일 때만 탭 줄(.ui-tabs) 안에 있다', async () => {
    await mountAt()
    expect(wrapper.find('[aria-haspopup="listbox"]').exists()).toBe(false)

    await wrapper.find('[data-tab="review"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('.ui-tabs').classes()).toContain('ui-tabs--sort-row')
    expect(sortField().text()).toBe('최신순')
    expect(wrapper.findAll('[aria-haspopup="listbox"]')).toHaveLength(1)
  })

  it('2쪽에서 「별점 높은순」을 고르면 sort=rating, page=1로 한 번 다시 부른다', async () => {
    get.mockImplementation((url, config) =>
      url === '/agencies/7010000'
        ? Promise.resolve(agency())
        : Promise.resolve({ items: [review], page: config.params.page, size: 8, totalCount: 9 }),
    )
    await mountAt('/agencies/7010000?tab=reviews')
    wrapper.findComponent({ name: 'ListPagination' }).vm.$emit('update:page', 2)
    await flushPromises()
    expect(get.mock.calls.at(-1)[1].params).toMatchObject({ sort: 'latest', page: 2 })
    get.mockClear()

    await sortField().trigger('click')
    await wrapper.findAll('[role="option"]')[1].trigger('click')
    await flushPromises()

    expect(get).toHaveBeenCalledTimes(1)
    expect(get.mock.calls[0][1].params).toMatchObject({ sort: 'rating', page: 1 })
    expect(sortField().text()).toBe('별점 높은순')
  })

  it('고른 정렬은 탭을 오가도 남고, 다른 기관으로 가면 최신순으로 돌아간다', async () => {
    get.mockImplementation((url, config) =>
      url.endsWith('/reviews')
        ? Promise.resolve({ items: [], page: config.params.page, size: 8, totalCount: 0 })
        : Promise.resolve(agency({ agencyCode: url.split('/').at(-1) })),
    )
    const reviewSorts = () =>
      get.mock.calls.filter(([url]) => url.endsWith('/reviews')).map(([, c]) => c.params.sort)
    await mountAt('/agencies/7010000?tab=reviews')
    await sortField().trigger('click')
    await wrapper.findAll('[role="option"]')[1].trigger('click')
    await flushPromises()
    get.mockClear()

    await wrapper.find('[data-tab="recent"]').trigger('click')
    await flushPromises()
    await wrapper.find('[data-tab="review"]').trigger('click')
    await flushPromises()
    expect(reviewSorts()).toEqual(['rating'])
    get.mockClear()

    await testRouter.push('/agencies/7020000?tab=reviews')
    await flushPromises()
    expect(reviewSorts()).toEqual(['latest'])
    expect(sortField().text()).toBe('최신순')
  })
})
