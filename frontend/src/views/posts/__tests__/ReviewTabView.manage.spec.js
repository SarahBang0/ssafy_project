import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getProfile } from '@/api/companies'
import http from '@/api/http'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import MyActivityView from '@/views/posts/MyActivityView.vue'
import ReviewTabView from '@/views/posts/ReviewTabView.vue'

// FR-REVIEW-06.6 2~5번: 기관 리뷰 탭에서 내 리뷰 수정 · 삭제
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), put: vi.fn(), delete: vi.fn() } }))
vi.mock('@/api/companies', () => ({ getProfile: vi.fn() }))

const get = vi.mocked(http.get)
const put = vi.mocked(http.put)
const del = vi.mocked(http.delete)

const LONG = '대금 지급이 늦지 않았고 담당자 회신이 빨랐습니다. '.repeat(5).trim()
const LOAD_FAILED = '리뷰 원문을 불러오지 못했습니다. 잠시 후 다시 시도하십시오'

const row = (id, over = {}) => ({
  reviewId: id,
  agencyCode: `A${id}`,
  agencyName: `기관${id}`,
  ratingChange: 4,
  ratingPayment: 4,
  ratingCommunication: 4,
  summaryLine: LONG.slice(0, 60),
  author: { companyId: 3, companyName: '다온시스템', withdrawn: false },
  mine: true,
  createdAt: '2026-12-03T10:00:00+09:00',
  updatedAt: '2026-12-03T10:00:00+09:00',
  ...over,
})
const full = (id, over = {}) => ({
  reviewId: id,
  ratingChange: 5,
  ratingPayment: 4,
  ratingCommunication: 3,
  content: LONG,
  mine: true,
  ...over,
})
const pageBody = (items, totalCount = items.length, size = 8) => ({
  items,
  page: 1,
  size,
  totalCount,
})

let listBody // GET /reviews 응답
let agency // GET /agencies/{code}/reviews 응답: (page) => Promise
let wrapper
let router

async function mountAt(path = '/posts?tab=reviews') {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', name: 'posts', component: ReviewTabView },
      { path: '/posts/mine', name: 'my-activity', component: MyActivityView },
      { path: '/agencies/:agencyCode', component: { template: '<p />' } },
      { path: '/companies/:companyId', component: { template: '<p />' } },
    ],
  })
  await router.push(path)
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const body = () => new DOMWrapper(document.body)
const rows = () => wrapper.findAll('li')
const editButton = (i = 0) => rows()[i].find('.review-tab__edit')
const editDialog = () => body().find('.ui-dialog')
const listCalls = () => get.mock.calls.filter(([url]) => url === '/reviews')
const agencyCalls = () => get.mock.calls.filter(([url]) => url !== '/reviews')

beforeEach(() => {
  get.mockReset().mockImplementation((url, config) => {
    if (url === '/reviews' || url.startsWith('/members/')) return Promise.resolve(listBody)
    return agency(config.params.page)
  })
  put.mockReset().mockResolvedValue({ reviewId: 1 })
  del.mockReset().mockResolvedValue(null)
  vi.mocked(getProfile).mockReset().mockResolvedValue({ businessNo: '1234567890' })
  listBody = pageBody([row(1)])
  agency = () => Promise.resolve(pageBody([full(1)], 1, 100))
  vi.stubGlobal('visualViewport', {
    width: window.innerWidth,
    height: window.innerHeight,
    offsetLeft: 0,
    offsetTop: 0,
    scale: 1,
    addEventListener: () => {},
    removeEventListener: () => {},
  })
})
afterEach(() => {
  wrapper?.unmount()
  document.body.innerHTML = ''
  vi.unstubAllGlobals()
})

describe('FR-REVIEW-06.6 2번: 내 리뷰에만 수정 · 삭제', () => {
  it('mine 줄에만 있고, 눌러도 줄이 펼쳐지지 않는다', async () => {
    listBody = pageBody([row(1), row(2, { mine: false })])
    await mountAt()

    expect(rows()[0].findAll('.review-tab__edit, .review-tab__delete')).toHaveLength(2)
    expect(rows()[1].findAll('.review-tab__edit, .review-tab__delete')).toHaveLength(0)

    const toggle = rows()[0].find('.review-tab__toggle')
    await editButton().trigger('click')
    await rows()[0].find('.review-tab__delete').trigger('click')
    await flushPromises()
    expect(toggle.attributes('aria-expanded')).toBe('false')
  })

  it('읽기 이름에는 기관 이름이 들어가고 화면 글자는 「수정」 · 「삭제」다', async () => {
    await mountAt()

    const buttons = rows()[0].findAll('.review-tab__edit, .review-tab__delete')
    expect(buttons.map((b) => [b.attributes('aria-label'), b.text()])).toEqual([
      ['기관1 리뷰 수정', '수정'],
      ['기관1 리뷰 삭제', '삭제'],
    ])
  })

  // FR-MYPAGE-02.6으로 바뀜: 전에는 「내 활동」에 없었다
  it('같은 줄 부품을 쓰는 「내 활동」 리뷰 탭에도 있다', async () => {
    await mountAt('/posts/mine?tab=reviews')

    expect(wrapper.find('.review-tab__row').exists()).toBe(true)
    expect(wrapper.find('.review-tab__edit').exists()).toBe(true)
    expect(wrapper.find('.review-tab__delete').exists()).toBe(true)
  })
})

describe('FR-REVIEW-06.6 3 · 4번: 수정 창은 원문 전체로 연다', () => {
  it('60자 넘는 원문이 창과 저장 요청에 그대로 들어가고, 저장하면 목록을 다시 받는다', async () => {
    await mountAt()
    await editButton().trigger('click')
    await flushPromises()

    expect(get).toHaveBeenCalledWith('/agencies/A1/reviews', {
      params: { sort: 'latest', page: 1, size: 100 },
    })
    expect(LONG.length).toBeGreaterThan(60)
    expect(editDialog().find('textarea').element.value).toBe(LONG)

    await editDialog().find('.review-dialog__submit').trigger('click')
    await flushPromises()
    expect(put).toHaveBeenCalledWith('/reviews/1', {
      ratingChange: 5,
      ratingPayment: 4,
      ratingCommunication: 3,
      content: LONG,
    })
    expect(listCalls()).toHaveLength(2)
  })

  it('첫 쪽에 없으면 다음 쪽에서 찾는다', async () => {
    agency = (page) =>
      Promise.resolve(pageBody([page === 1 ? full(9, { content: '남' }) : full(1)], 101, 100))
    await mountAt()
    await editButton().trigger('click')
    await flushPromises()

    expect(agencyCalls().map(([, config]) => config.params.page)).toEqual([1, 2])
    expect(editDialog().find('textarea').element.value).toBe(LONG)
  })

  it.each([
    ['요청이 실패하면', () => Promise.reject(new Error('500')), 1],
    ['끝 쪽까지 없으면', () => Promise.resolve(pageBody([full(9)], 101, 100)), 2],
    ['빈 쪽이 오면', () => Promise.resolve(pageBody([], 101, 100)), 1],
    [
      'content가 글이 아니면',
      () => Promise.resolve(pageBody([full(1, { content: null })], 1, 100)),
      1,
    ],
  ])('%s 창을 열지 않고 그 줄에 알린다', async (_, response, calls) => {
    listBody = pageBody([row(1), row(2)])
    agency = response
    await mountAt()
    await editButton().trigger('click')
    await flushPromises()

    expect(agencyCalls()).toHaveLength(calls)
    expect(editDialog().exists()).toBe(false)
    expect(rows()[0].find('[role="alert"]').text()).toBe(LOAD_FAILED)
    expect(rows()[1].find('[role="alert"]').exists()).toBe(false)
  })

  it('받는 동안 다시 눌러도 한 번만 받고, 그 사이 목록이 바뀌면 창을 열지 않는다', async () => {
    let resolve
    agency = () => new Promise((done) => (resolve = done))
    await mountAt()
    await editButton().trigger('click')
    expect(editButton().attributes('aria-busy')).toBe('true')
    await editButton().trigger('click')
    expect(agencyCalls()).toHaveLength(1)
    // 불러오는 중 표시. loading 단추는 마우스를 받지 않아 뒤의 칸이 눌리지만 줄은 펼쳐지지 않는다
    expect(editButton().find('[role="progressbar"]').exists()).toBe(true)
    await rows()[0].find('.review-tab__actions').trigger('click')
    expect(rows()[0].find('.review-tab__toggle').attributes('aria-expanded')).toBe('false')

    await router.push('/posts?tab=reviews&sort=rating')
    await flushPromises()
    resolve(pageBody([full(1)], 1, 100))
    await flushPromises()

    expect(editDialog().exists()).toBe(false)
    expect(editButton().attributes('aria-busy')).toBeUndefined()
  })

  it('받는 사이 화면을 떠나면 다음 쪽을 받지 않고 창도 열지 않는다', async () => {
    let resolve
    agency = () => new Promise((done) => (resolve = done))
    await mountAt()
    await editButton().trigger('click')

    await router.push('/agencies/A1')
    await flushPromises()
    resolve(pageBody([full(9)], 101, 100))
    await flushPromises()

    expect(agencyCalls()).toHaveLength(1)
    expect(editDialog().exists()).toBe(false)
  })
})

describe('FR-REVIEW-06.6 5번: 삭제', () => {
  const confirm = () => body().find('.confirm-dialog')
  async function askAndConfirm() {
    await rows()[0].find('.review-tab__delete').trigger('click')
    await flushPromises()
    await confirm().findAll('.v-btn')[1].trigger('click')
    await flushPromises()
  }
  const isOpen = () => wrapper.findComponent(ConfirmDialog).props('modelValue')

  it('확인 창에서 지우면 창을 닫고 지금 조건으로 다시 받는다', async () => {
    await mountAt('/posts?tab=reviews&sort=rating')
    await rows()[0].find('.review-tab__delete').trigger('click')
    await flushPromises()
    expect(confirm().text()).toContain('리뷰를 지우시겠습니까? 지우면 되돌릴 수 없습니다.')
    expect(del).not.toHaveBeenCalled()

    await confirm().findAll('.v-btn')[1].trigger('click')
    await flushPromises()
    expect(del).toHaveBeenCalledWith('/reviews/1')
    expect(isOpen()).toBe(false)
    expect(listCalls()).toHaveLength(2)
    expect(listCalls()[1][1].params.sort).toBe('rating')
  })

  it('실패하면 창에 알리고 열어 둔다', async () => {
    del.mockRejectedValue(new ApiError({ code: 'SERVER_ERROR', message: 'x', status: 500 }))
    await mountAt()
    await askAndConfirm()

    expect(confirm().find('[role="alert"]').text()).toBe('리뷰를 지우지 못했습니다')
    expect(isOpen()).toBe(true)
    expect(listCalls()).toHaveLength(1)
  })

  it('이미 지워진 리뷰(REVIEW_NOT_FOUND)는 지운 것과 같다', async () => {
    del.mockRejectedValue(new ApiError({ code: 'REVIEW_NOT_FOUND', message: 'x', status: 404 }))
    await mountAt()
    await askAndConfirm()

    expect(isOpen()).toBe(false)
    expect(listCalls()).toHaveLength(2)
  })

  it.each([
    ['다음 줄이 있으면 그 줄', [1, 2, 3], [2, 3], '기관2'],
    ['남은 줄이 없으면 제목', [1], [], '기관 리뷰'],
  ])('지운 뒤 초점: %s로 간다', async (_, before, after, focused) => {
    listBody = pageBody(before.map((id) => row(id)))
    await mountAt()
    rows()[0].find('.review-tab__delete').element.focus()
    del.mockImplementation(async () => {
      listBody = pageBody(after.map((id) => row(id)))
      return null
    })
    await askAndConfirm()

    expect(document.activeElement.textContent.trim()).toBe(focused)
  })

  it('마지막 쪽의 하나뿐인 리뷰를 지우면 앞 쪽으로 간다', async () => {
    listBody = pageBody([row(1)], 9)
    await mountAt('/posts?tab=reviews&page=2')
    del.mockImplementation(async () => {
      listBody = pageBody([], 8)
      return null
    })
    rows()[0].find('.review-tab__delete').element.focus()
    get.mockImplementation((url, config) =>
      Promise.resolve(
        config.params.page === 1
          ? pageBody(
              [1, 2, 3, 4, 5, 6, 7, 8].map((id) => row(id)),
              8,
            )
          : listBody,
      ),
    )
    await askAndConfirm()
    // Vuetify 창이 붙어 있으면 라우터 이동이 setTimeout 뒤에 끝난다
    await new Promise((resolve) => setTimeout(resolve))
    await flushPromises()

    expect(router.currentRoute.value.query.page).toBeUndefined()
    expect(listCalls().at(-1)[1].params.page).toBe(1)
    // 초점은 지운 줄의 앞 줄 = 앞 쪽의 맨 끝 줄 (2차 10번)
    expect(document.activeElement.textContent.trim()).toBe('기관8')
  })
})
