import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import ReviewTabView from '@/views/posts/ReviewTabView.vue'

// FR-REVIEW-06 기관 리뷰 탭
vi.mock('@/api/http', () => ({ default: { get: vi.fn() } }))

const get = vi.mocked(http.get)

const review = (id, agencyName, rating) => ({
  reviewId: id,
  agencyCode: `A${id}`,
  agencyName,
  ratingChange: rating,
  ratingPayment: rating,
  ratingCommunication: rating,
  summaryLine: `한 줄 ${id}`,
  author: { companyId: 3, companyName: '다온시스템', withdrawn: false },
  mine: false,
  createdAt: '2026-12-03T10:00:00+09:00',
  updatedAt: '2026-12-03T10:00:00+09:00',
})

const body = (items) => ({ items, page: 1, size: 20, totalCount: items.length })

let router
let wrapper
async function mountAt(path = '/posts?tab=reviews') {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', name: 'posts', component: ReviewTabView },
      { path: '/agencies/:agencyCode', component: { template: '<p />' } },
      { path: '/companies/:companyId', component: { template: '<p />' } },
    ],
  })
  await router.push(path)
  wrapper = mount(RouterView, { global: { plugins: [router] } })
  await flushPromises()
}
const names = () => wrapper.findAll('.review-tab__agency a').map((a) => a.text())

// FR-BID-02.25: 목록 한 쪽 8개로 고정해 요청에 size=8이 붙는다 (12/09 예진 지시 13-2)
describe('FR-REVIEW-06 기관 리뷰 탭', () => {
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => wrapper?.unmount())

  it('최신순 8개를 받아 기관명 링크·총점·한 줄·쓴 회사·날짜를 보인다', async () => {
    get.mockResolvedValue(body([review(1, '서울특별시교육청', 4)]))
    await mountAt()

    expect(get).toHaveBeenCalledWith('/reviews', {
      params: { sort: 'latest', page: 1, size: 8 },
    })
    expect(wrapper.find('.review-tab__agency a').attributes('href')).toBe('/agencies/A1')
    expect(wrapper.text()).toContain('4.0')
    expect(wrapper.text()).toContain('한 줄 1')
    expect(wrapper.text()).toContain('다온시스템')
    expect(wrapper.text()).toContain('2026.12.03')
  })

  // FR-REVIEW-06.4가 06.2 4·5번(받은 목록에서 거르고 정렬)을 대신한다 (REVIEW.md 06.4 머리글).
  // 그래서 아래 두 테스트는 「화면이 거른 결과」 대신 「서버에 q · rating_asc를 보내고 받은 순서 그대로 보인다」를 본다.
  it('기관명으로 검색하면 주소에 남고 q로 서버가 거른 목록을 그대로 보인다', async () => {
    get.mockResolvedValue(body([review(1, '서울특별시교육청', 4), review(2, '경기도청', 3)]))
    await mountAt()
    get.mockResolvedValue({ items: [review(2, '경기도청', 3)], page: 1, size: 20, totalCount: 1 })
    await wrapper.find('input').setValue('경기')
    await wrapper.find('.search-box__btn').trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.query.q).toBe('경기')
    expect(get).toHaveBeenLastCalledWith('/reviews', {
      params: { q: '경기', sort: 'latest', page: 1, size: 8 },
    })
    expect(names()).toEqual(['경기도청'])
    expect(wrapper.find('.review-tab__count').text()).toBe('검색 결과 1 건')
  })

  it('「별점 낮은순」은 sort=rating_asc로 한 번 부르고 서버 순서 그대로 보인다', async () => {
    get.mockResolvedValue(body([review(2, '나기관', 2), review(1, '가기관', 5)]))
    await mountAt('/posts?tab=reviews&sort=rating_low')

    expect(get).toHaveBeenCalledTimes(1)
    expect(get).toHaveBeenCalledWith('/reviews', {
      params: { q: undefined, sort: 'rating_asc', page: 1, size: 8 },
    })
    expect(names()).toEqual(['나기관', '가기관'])
  })

  it('리뷰가 없으면 빈 안내를 보인다', async () => {
    get.mockResolvedValue(body([]))
    await mountAt()

    expect(wrapper.text()).toContain('아직 리뷰가 없습니다')
  })
})

// FR-USER-03.17 (디자이너 검수): 기관명 뒤 「›」가 혼자 다음 줄로 가지 않게 마지막 글자와 한 덩어리
describe('기관 리뷰 기관명 줄바꿈 (FR-USER-03.17)', () => {
  beforeEach(() => get.mockReset())
  afterEach(() => wrapper?.unmount())

  it('링크 글자는 기관명 그대로이고, 마지막 글자와 화살표가 줄바꿈 없는 덩어리 안에 있다', async () => {
    get.mockResolvedValue(body([review(1, '한국지능정보사회진흥원', 4)]))
    await mountAt()

    expect(names()).toEqual(['한국지능정보사회진흥원'])
    const tail = wrapper.find('.review-tab__agency a .text-no-wrap')
    expect(tail.text()).toBe('원')
    expect(tail.find('.v-icon').exists()).toBe(true)
  })
})

// FR-REVIEW-06.4 서버 검색 · 낮은순 (REVIEW.md 06.4 1~4번)
// FR-BID-02.25: 목록 한 쪽 8개로 고정해 요청에 size=8이 붙는다 (12/09 예진 지시 13-2)
describe('FR-REVIEW-06.4 기관 리뷰 탭이 서버 검색 · 낮은순을 쓴다', () => {
  beforeEach(() => get.mockReset())
  afterEach(() => wrapper?.unmount())

  const lastParams = () => get.mock.calls.at(-1)[1].params

  it('[1] 검색어와 낮은순을 함께 주면 q · rating_asc · page · size=8로 한 번만 부른다', async () => {
    get.mockResolvedValue(body([review(1, '서울특별시교육청', 1)]))
    await mountAt('/posts?tab=reviews&q=교육청&sort=rating_low&page=2')

    expect(get).toHaveBeenCalledTimes(1)
    expect(lastParams()).toEqual({ q: '교육청', sort: 'rating_asc', page: 2, size: 8 })
  })

  it('[1] 100개씩 여러 번 받지 않는다 (size=100 요청 없음)', async () => {
    get.mockResolvedValue({ items: [review(1, '가기관', 3)], page: 1, size: 20, totalCount: 2500 })
    await mountAt('/posts?tab=reviews&q=기관&sort=rating_low')

    expect(get.mock.calls.every(([, config]) => config.params.size === 8)).toBe(true)
    expect(get).toHaveBeenCalledTimes(1)
  })

  it('[2] 머리 건수는 응답 totalCount이고 1,000개가 넘어도 그대로 보인다', async () => {
    get.mockResolvedValue({ items: [review(1, '가기관', 3)], page: 1, size: 20, totalCount: 2500 })
    await mountAt('/posts?tab=reviews&q=기관')

    expect(wrapper.find('.review-tab__count').text()).toBe('검색 결과 2,500 건')
  })

  it('[3] 정렬 셋은 latest · rating · rating_asc로 보낸다', async () => {
    get.mockResolvedValue(body([review(1, '가기관', 3)]))
    await mountAt('/posts?tab=reviews&sort=rating')
    expect(lastParams().sort).toBe('rating')
    wrapper.unmount()

    get.mockClear()
    await mountAt('/posts?tab=reviews')
    expect(lastParams().sort).toBe('latest')
  })

  it('[3] 2쪽에서 정렬을 바꾸면 1쪽부터, 검색어는 남는다', async () => {
    get.mockResolvedValue({ items: [review(1, '가기관', 3)], page: 2, size: 20, totalCount: 30 })
    await mountAt('/posts?tab=reviews&q=기관&page=2')
    wrapper.findComponent({ name: 'UiSelect' }).vm.$emit('update:modelValue', 'rating_low')
    await flushPromises()

    expect(router.currentRoute.value.query).toEqual({
      tab: 'reviews',
      q: '기관',
      sort: 'rating_low',
    })
    expect(lastParams()).toEqual({ q: '기관', sort: 'rating_asc', page: 1, size: 8 })
  })

  it('[3] 2쪽에서 검색어를 바꾸면 1쪽부터, 정렬은 남는다', async () => {
    get.mockResolvedValue({ items: [review(1, '가기관', 3)], page: 2, size: 20, totalCount: 30 })
    await mountAt('/posts?tab=reviews&sort=rating_low&page=2')
    await wrapper.find('input').setValue('조달청')
    await wrapper.find('.search-box__btn').trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.query).toEqual({
      tab: 'reviews',
      q: '조달청',
      sort: 'rating_low',
    })
    expect(lastParams()).toEqual({ q: '조달청', sort: 'rating_asc', page: 1, size: 8 })
  })

  it('[3] 쪽을 넘기면 그 쪽만 한 번 부르고, 뒤로 가기하면 앞 쪽을 다시 부른다', async () => {
    get.mockResolvedValue({ items: [review(1, '가기관', 3)], page: 1, size: 20, totalCount: 45 })
    await mountAt('/posts?tab=reviews&q=기관&sort=rating_low')
    get.mockClear()
    wrapper.findComponent({ name: 'ListPagination' }).vm.$emit('update:page', 2)
    await flushPromises()

    expect(router.currentRoute.value.query.page).toBe('2')
    expect(get).toHaveBeenCalledTimes(1)
    expect(lastParams()).toEqual({ q: '기관', sort: 'rating_asc', page: 2, size: 8 })

    router.back()
    await flushPromises()
    await new Promise((resolve) => setTimeout(resolve))
    await flushPromises()
    expect(router.currentRoute.value.query.page).toBeUndefined()
    expect(lastParams()).toEqual({ q: '기관', sort: 'rating_asc', page: 1, size: 8 })
    expect(wrapper.find('input').element.value).toBe('기관')
  })

  it('[4] 검색어가 앞뒤 공백뿐이면 q를 보내지 않고 주소에도 남기지 않는다', async () => {
    get.mockResolvedValue(body([review(1, '가기관', 3)]))
    await mountAt()
    await wrapper.find('input').setValue(' \u3000 ')
    await wrapper.find('.search-box__btn').trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.query.q).toBeUndefined()
    expect(get.mock.calls.every(([, config]) => config.params.q === undefined)).toBe(true)
  })

  it('[4] 검색어의 앞뒤 공백은 빼고 보낸다', async () => {
    get.mockResolvedValue(body([review(1, '가기관', 3)]))
    await mountAt('/posts?tab=reviews&q=%20%20교육청%E3%80%80')

    expect(lastParams().q).toBe('교육청')
  })

  it('[4] 입력칸은 100자까지만 받고, 주소로 더 길게 와도 앞 100자(코드포인트)만 보낸다', async () => {
    get.mockResolvedValue(body([]))
    const long = '😀'.repeat(3) + '가'.repeat(120)
    await mountAt(`/posts?tab=reviews&q=${encodeURIComponent(long)}`)

    expect(wrapper.find('input').attributes('maxlength')).toBe('100')
    expect([...lastParams().q]).toHaveLength(100)
    expect(lastParams().q.startsWith('😀😀😀가')).toBe(true)
  })

  it('검색 결과가 없으면 「조건에 맞는 리뷰가 없습니다」', async () => {
    get.mockResolvedValue(body([]))
    await mountAt('/posts?tab=reviews&q=없는기관&sort=rating_low')

    expect(wrapper.text()).toContain('조건에 맞는 리뷰가 없습니다')
    expect(wrapper.find('.review-tab__count').text()).toBe('검색 결과 0 건')
  })

  it('서버가 실패하면 「기관 리뷰를 불러오지 못했습니다」와 다시 시도', async () => {
    get.mockRejectedValueOnce(new Error('400'))
    await mountAt('/posts?tab=reviews&q=기관')

    expect(wrapper.text()).toContain('기관 리뷰를 불러오지 못했습니다')
  })
})

// FR-REVIEW-06.5 (배포 검수 2차 M7 · M9): 공통 SearchBox 검색창 · 줄 펼침으로 세부 점수 3개
describe('FR-REVIEW-06.5 기관 리뷰 탭 검색창 · 줄 펼침', () => {
  beforeEach(() => get.mockReset())
  afterEach(() => wrapper?.unmount())

  // v-show는 style의 display만 바꾼다 (VTU isVisible은 문서에 붙지 않으면 늘 false라 쓰지 않는다)
  const shown = () => detail().element.style.display !== 'none'
  const detail = (id = 1) => wrapper.find(`#review-detail-${id}`)
  const toggle = () => wrapper.find('.review-tab__toggle')
  const mountRows = async () => {
    get.mockResolvedValue(
      body([
        {
          ...review(1, '서울특별시교육청', 4),
          ratingChange: 5,
          ratingPayment: 4,
          ratingCommunication: 3,
        },
      ]),
    )
    await mountAt()
  }

  it('[1] 검색창은 공통 SearchBox(G2 칸 · 검정 검색 버튼)이고 자리 글자 · 읽기 이름 · 검색 상자 ~ 건수 줄 32px(mb-8)이다', async () => {
    await mountRows()

    expect(wrapper.findComponent({ name: 'SearchBox' }).props('hero')).toBe(false)
    const input = wrapper.find('input')
    expect(input.attributes('placeholder')).toBe('기관명으로 검색')
    expect(input.attributes('aria-label')).toBe('기관명 검색')
    expect(wrapper.find('form').exists()).toBe(false)
    expect(wrapper.find('.review-tab__search').classes()).toContain('mb-8')
    expect(wrapper.find('.search-box__btn').text()).toBe('검색')
  })

  it('[3] 줄을 누르면 그 줄 아래에 세부 점수 3개(별 + 숫자)가 보이고, 다시 누르면 접힌다', async () => {
    await mountRows()
    expect(shown()).toBe(false)

    await wrapper.find('.review-tab__text').trigger('click')
    expect(shown()).toBe(true)
    expect(wrapper.find('li').element.lastElementChild.id).toBe('review-detail-1')
    const items = detail().findAll('.review-tab__detail-item')
    expect(items.map((item) => item.find('dt').text())).toEqual([
      '과업 변경 빈도',
      '대금 지급',
      '소통',
    ])
    expect(items.map((item) => item.find('strong').text())).toEqual(['5.0', '4.0', '3.0'])
    expect(detail().text()).not.toContain('한 줄 1') // 전체 내용 자리는 없다

    await wrapper.find('.review-tab__text').trigger('click')
    expect(shown()).toBe(false)
  })

  it('[3] 기관명 링크 · 회사명 링크를 눌러도 펼치지 않고 원래대로 이동한다', async () => {
    await mountRows()
    // 이동을 막아(캡처 단계) 화면이 남은 채로 펼침 여부를 본다
    const stop = (event) => event.preventDefault()
    wrapper.element.addEventListener('click', stop, true)
    await wrapper.find('.review-tab__agency a').trigger('click')
    await wrapper.find('.review-tab__meta a').trigger('click')
    wrapper.element.removeEventListener('click', stop, true)
    expect(shown()).toBe(false)
    expect(toggle().attributes('aria-expanded')).toBe('false')

    await wrapper.find('.review-tab__agency a').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.path).toBe('/agencies/A1')
  })

  it('[3] 줄 끝 펼침 단추는 aria-expanded · aria-controls를 가지고, 단추를 누르면 한 번만 펼치고 접는다', async () => {
    await mountRows()

    expect(toggle().element.tagName).toBe('BUTTON')
    expect(toggle().attributes('aria-label')).toBe('세부 점수 펼치기')
    expect(toggle().attributes('aria-expanded')).toBe('false')
    expect(toggle().attributes('aria-controls')).toBe('review-detail-1')

    await toggle().trigger('click')
    expect(toggle().attributes('aria-expanded')).toBe('true')
    expect(toggle().attributes('aria-label')).toBe('세부 점수 접기')
    expect(shown()).toBe(true)

    await toggle().trigger('click')
    expect(toggle().attributes('aria-expanded')).toBe('false')
    expect(shown()).toBe(false)
  })
})
