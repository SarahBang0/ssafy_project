import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter, RouterView } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getCompanyCard, getCompanyPosts, getCompanyReviews } from '@/api/companyCards'
import { unfollowCompany } from '@/api/follows'
import { useAuthStore } from '@/stores/auth'
import CompanyView from '@/views/CompanyView.vue'

vi.mock('@/api/companyCards')
vi.mock('@/api/follows')

// jsdom에는 visualViewport가 없다. 확인 창(v-dialog)이 열릴 때 쓰므로 빈 구현으로 채운다 (PlanCard.actions.spec.js와 같다).
vi.stubGlobal('visualViewport', {
  width: window.innerWidth,
  height: window.innerHeight,
  offsetLeft: 0,
  offsetTop: 0,
  scale: 1,
  addEventListener() {},
  removeEventListener() {},
})

const card = (extra = {}) => ({
  companyId: 7,
  companyName: '다온시스템',
  industry: 'SW 유지보수',
  regionName: '경기 성남시',
  scale: 'SME',
  directProduction: true,
  licenses: ['소프트웨어사업자', '정보통신공사업'],
  joinedAt: '2026-11-03T10:00:00+09:00',
  followerCount: 1234,
  followingCount: 2,
  following: false,
  ...extra,
})
const pageOf = (items, extra = {}) => ({
  items,
  page: 1,
  size: 20,
  totalCount: items.length,
  ...extra,
})
const post = (postId, extra = {}) => ({
  postId,
  category: 'QUESTION',
  title: `글 ${postId}`,
  createdAt: '2026-12-07T15:00:00+09:00',
  commentCount: 0,
  ...extra,
})
const review = (reviewId) => ({
  reviewId,
  agencyCode: 'B552',
  agencyName: '한국기관',
  ratingChange: 4,
  ratingPayment: 5,
  ratingCommunication: 3,
  summaryLine: '대금 지급이 빠릅니다',
  createdAt: '2026-12-06T09:00:00+09:00',
})
const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '우리(주)',
}
const apiError = (code, status) => new ApiError({ code, message: 'x', status })

let wrapper
async function mountAt(path) {
  const page = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/companies/:companyId(\\d+)', name: 'company-view', component: CompanyView },
      { path: '/:any(.*)*', component: page },
    ],
  })
  await router.push(path)
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
  return router
}
const stat = (label) =>
  wrapper
    .findAll('.ui-stats__cell')
    .find((cell) => cell.find('dt').text() === label)
    ?.find('dd')
    .text()

beforeEach(() => {
  vi.mocked(getCompanyCard).mockReset().mockResolvedValue(card())
  vi.mocked(getCompanyPosts)
    .mockReset()
    .mockResolvedValue(pageOf([post(1)]))
  vi.mocked(getCompanyReviews)
    .mockReset()
    .mockResolvedValue(pageOf([review(1)]))
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('CompanyView 회사 카드 (FR-FOLLOW-01.5)', () => {
  it('비로그인도 열고, 카드 · 글 1쪽 · 리뷰 1쪽을 회사 번호로 부른다', async () => {
    await mountAt('/companies/7')

    expect(getCompanyCard).toHaveBeenCalledWith(7)
    expect(getCompanyPosts).toHaveBeenCalledWith(7, { page: 1, size: 20 })
    expect(getCompanyReviews).toHaveBeenCalledWith(7, { page: 1, size: 20 })
  })

  it('회사명 · 규모 칩 · 업종 · 소재지 · 팔로워 · 팔로잉과 정보 칸 여섯을 서버 값으로 보인다', async () => {
    await mountAt('/companies/7')

    expect(wrapper.find('h1').text()).toContain('다온시스템')
    expect(wrapper.find('h1').text()).toContain('중소기업')
    expect(wrapper.text()).toContain('SW 유지보수 · 경기 성남시')
    expect(wrapper.find('.company-head__followers').text()).toBe('팔로워 1,234')
    expect(wrapper.text()).toContain('팔로잉 2')
    expect(stat('업종')).toBe('SW 유지보수')
    expect(stat('소재지')).toBe('경기 성남시')
    expect(stat('기업 규모')).toBe('중소기업')
    expect(stat('보유 면허')).toBe('소프트웨어사업자 · 정보통신공사업')
    expect(stat('직접생산확인')).toBe('있음')
    expect(stat('가입')).toBe('2026.11')
    expect(wrapper.find('[data-testid="mock-note"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="not-ready"]').exists()).toBe(false)
  })

  it('값이 없으면(null · []) 「없음」이고 규모 칩 · 업종 줄이 없다. directProduction false는 없음, null은 모름', async () => {
    vi.mocked(getCompanyCard).mockResolvedValue(
      card({ industry: null, regionName: null, scale: null, directProduction: null, licenses: [] }),
    )
    await mountAt('/companies/7')

    expect(wrapper.find('h1 .ui-chip').exists()).toBe(false)
    expect(wrapper.find('.company-head__text p.ui-sub').exists()).toBe(false)
    expect(stat('업종')).toBe('없음')
    expect(stat('소재지')).toBe('없음')
    expect(stat('기업 규모')).toBe('없음')
    expect(stat('보유 면허')).toBe('없음')
    expect(stat('직접생산확인')).toBe('모름')
    expect(wrapper.text()).not.toContain('null')
    wrapper.unmount()

    vi.mocked(getCompanyCard).mockResolvedValue(card({ directProduction: false }))
    await mountAt('/companies/7')
    expect(stat('직접생산확인')).toBe('없음')
  })

  it('팔로우 버튼은 카드의 following으로 시작한다', async () => {
    vi.mocked(getCompanyCard).mockResolvedValue(card({ following: true }))
    await mountAt('/companies/7')

    const button = wrapper.find('.company-head__follow button')
    expect(button.attributes('aria-pressed')).toBe('true')
    expect(button.text()).toContain('팔로잉')
  })

  it('「팔로잉」을 누르면 확인 창을 띄우고, 「팔로우 취소」를 눌러야 취소를 보낸다 (01.4-4)', async () => {
    useAuthStore().setLogin({ accessToken: 'a', member })
    vi.mocked(getCompanyCard).mockResolvedValue(card({ following: true, followerCount: 5 }))
    vi.mocked(unfollowCompany).mockReset().mockResolvedValue({ following: false, followerCount: 4 })
    await mountAt('/companies/7')

    await wrapper.find('.company-head__follow button').trigger('click')
    await flushPromises()
    expect(unfollowCompany).not.toHaveBeenCalled()
    const dialog = new DOMWrapper(document.body).find('[role="dialog"]')
    expect(dialog.text()).toContain('다온시스템 팔로우를 취소하시겠습니까?')

    await dialog
      .findAll('.v-btn')
      .find((b) => b.text() === '팔로우 취소')
      .trigger('click')
    await flushPromises()

    expect(unfollowCompany).toHaveBeenCalledWith(7)
    expect(wrapper.find('.company-head__follow button').text()).toContain('팔로우')
    expect(wrapper.find('.company-head__followers').text()).toBe('팔로워 4')
  })

  it('확인 창에서 「닫기」를 누르면 취소를 보내지 않고 「팔로잉」 그대로다', async () => {
    useAuthStore().setLogin({ accessToken: 'a', member })
    vi.mocked(getCompanyCard).mockResolvedValue(card({ following: true }))
    vi.mocked(unfollowCompany).mockReset()
    await mountAt('/companies/7')

    await wrapper.find('.company-head__follow button').trigger('click')
    await flushPromises()
    await new DOMWrapper(document.body)
      .find('[role="dialog"]')
      .findAll('.v-btn')
      .find((b) => b.text() === '닫기')
      .trigger('click')
    await flushPromises()

    expect(unfollowCompany).not.toHaveBeenCalled()
    expect(wrapper.find('.company-head__follow button').text()).toContain('팔로잉')
  })

  it('Long을 넘는 번호의 400 INVALID_INPUT도 「회사를 찾을 수 없습니다」다 (다시 시도 없음)', async () => {
    vi.mocked(getCompanyCard).mockRejectedValue(apiError('INVALID_INPUT', 400))
    await mountAt('/companies/99999999999999999999')

    expect(wrapper.text()).toContain('회사를 찾을 수 없습니다')
    expect(wrapper.find('.retry-notice__button').exists()).toBe(false)
  })

  it('404 COMPANY_NOT_FOUND(없는 회사 · 탈퇴한 회사) → 「회사를 찾을 수 없습니다」', async () => {
    vi.mocked(getCompanyCard).mockRejectedValue(apiError('COMPANY_NOT_FOUND', 404))
    await mountAt('/companies/9')

    expect(wrapper.text()).toContain('회사를 찾을 수 없습니다')
    expect(wrapper.find('h1').exists()).toBe(false)
  })

  it('그 밖의 실패 → 「회사 정보를 불러오지 못했습니다」, 다시 시도하면 다시 부른다', async () => {
    vi.mocked(getCompanyCard)
      .mockRejectedValueOnce(apiError('NETWORK_ERROR', undefined))
      .mockResolvedValueOnce(card())
    await mountAt('/companies/7')
    expect(wrapper.find('[role="alert"]').text()).toBe('회사 정보를 불러오지 못했습니다')

    await wrapper.find('.retry-notice__button').trigger('click')
    await flushPromises()

    expect(getCompanyCard).toHaveBeenCalledTimes(2)
    expect(wrapper.find('h1').text()).toContain('다온시스템')
  })

  it('불러오는 동안은 로딩 안내다', async () => {
    vi.mocked(getCompanyCard).mockReturnValue(new Promise(() => {}))
    await mountAt('/companies/7')

    expect(wrapper.find('[role="status"]').text()).toContain('회사 정보를 불러오는 중입니다')
  })

  it('내 회사 번호면 회사 프로필(/company)로 보낸다', async () => {
    useAuthStore().setLogin({ accessToken: 'a', member })
    const router = await mountAt('/companies/10')

    expect(router.currentRoute.value.path).toBe('/company')
  })
})

describe('CompanyView 작성 글 · 리뷰 (FR-FOLLOW-01.5)', () => {
  it('박스 제목과 건수는 서버 totalCount다', async () => {
    vi.mocked(getCompanyPosts).mockResolvedValue(pageOf([post(1)], { totalCount: 31 }))
    vi.mocked(getCompanyReviews).mockResolvedValue(pageOf([], { totalCount: 0 }))
    await mountAt('/companies/7')

    const titles = wrapper.findAll('h2').map((t) => t.text().replace(/\s+/g, ' '))
    expect(titles).toEqual(['[다온시스템] 작성 글 31건', '작성 리뷰 0건'])
  })

  it('글 줄은 분류 칩 · 글 상세 링크 · 댓글 수 · 시각이다', async () => {
    vi.mocked(getCompanyPosts).mockResolvedValue(pageOf([post(5, { commentCount: 3 })]))
    await mountAt('/companies/7')

    const list = wrapper.find('[data-testid="company-posts"]')
    const link = list.find('a')
    expect(link.text()).toBe('글 5')
    expect(link.attributes('href')).toBe('/posts/5')
    expect(list.text()).toContain('질문')
    expect(list.text()).toContain('[3]')
    expect(list.find('time').attributes('datetime')).toBe('2026-12-07T15:00:00+09:00')
  })

  it('글이 없으면 「작성한 글이 없습니다」, 리뷰가 없으면 「작성한 리뷰가 없습니다」', async () => {
    vi.mocked(getCompanyPosts).mockResolvedValue(pageOf([]))
    vi.mocked(getCompanyReviews).mockResolvedValue(pageOf([]))
    await mountAt('/companies/7')

    expect(wrapper.text()).toContain('작성한 글이 없습니다')
    expect(wrapper.text()).toContain('작성한 리뷰가 없습니다')
  })

  it('리뷰 줄은 기관 상세 링크 · 별점 · 한 줄 요약 · 날짜다', async () => {
    await mountAt('/companies/7')

    const list = wrapper.find('[data-testid="company-reviews"]')
    expect(list.find('a').attributes('href')).toBe('/agencies/B552')
    expect(list.text()).toContain('한국기관')
    expect(list.text()).toContain('대금 지급이 빠릅니다')
    expect(list.text()).toContain('2026.12.06')
  })

  it('글 목록만 실패하면 그 박스에 「작성 글을 불러오지 못했습니다」, 다시 시도하면 같은 쪽을 부른다 (카드는 그대로)', async () => {
    vi.mocked(getCompanyPosts)
      .mockRejectedValueOnce(apiError('INTERNAL_ERROR', 500))
      .mockResolvedValueOnce(pageOf([post(1)]))
    await mountAt('/companies/7')

    const list = () => wrapper.find('[data-testid="company-posts"]')
    expect(list().text()).toContain('작성 글을 불러오지 못했습니다')
    expect(wrapper.find('h1').text()).toContain('다온시스템')

    await list().find('.retry-notice__button').trigger('click')
    await flushPromises()

    expect(getCompanyPosts).toHaveBeenLastCalledWith(7, { page: 1, size: 20 })
    expect(list().find('a').text()).toBe('글 1')
  })

  it('쪽이 둘 이상이면 쪽 넘김으로 2쪽을 부른다', async () => {
    vi.mocked(getCompanyPosts).mockResolvedValue(pageOf([post(1)], { totalCount: 45 }))
    await mountAt('/companies/7')

    const two = wrapper
      .findAll('[data-testid="company-posts"] .list-pagination button')
      .find((b) => b.text() === '2')
    await two.trigger('click')
    await flushPromises()

    expect(getCompanyPosts).toHaveBeenLastCalledWith(7, { page: 2, size: 20 })
  })

  it('?tab=이 붙어 와도 탭 없이 두 박스가 함께 보인다 (FR-REVIEW-06.6 7)', async () => {
    await mountAt('/companies/7?tab=reviews')

    expect(wrapper.find('[role="tab"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="company-posts"] a').text()).toBe('글 1')
    expect(wrapper.find('[data-testid="company-reviews"] a').text()).toBe('한국기관')
  })

  it('리뷰가 실패해도 글 박스는 보이고 따로 쪽을 넘긴다. 실패한 박스에는 건수가 없다 (FR-REVIEW-06.6 7)', async () => {
    vi.mocked(getCompanyPosts).mockResolvedValue(pageOf([post(1)], { totalCount: 45 }))
    vi.mocked(getCompanyReviews).mockRejectedValue(apiError('INTERNAL_ERROR', 500))
    await mountAt('/companies/7')

    const reviews = wrapper.find('[data-testid="company-reviews"]')
    expect(reviews.text()).toContain('작성 리뷰를 불러오지 못했습니다')
    expect(reviews.find('h2').text()).toBe('작성 리뷰')

    await wrapper
      .findAll('[data-testid="company-posts"] .list-pagination button')
      .find((b) => b.text() === '2')
      .trigger('click')
    await flushPromises()

    expect(getCompanyPosts).toHaveBeenLastCalledWith(7, { page: 2, size: 20 })
    expect(getCompanyReviews).toHaveBeenCalledTimes(1)
  })
})
