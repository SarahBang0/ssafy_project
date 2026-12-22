import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getProfile } from '@/api/companies'
import http from '@/api/http'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import MyActivityView from '@/views/posts/MyActivityView.vue'

// FR-MYPAGE-02.6: 「내 활동」 리뷰 탭에서 내 리뷰 수정 · 삭제 (방식은 기관 리뷰 탭 FR-REVIEW-06.6과 같다)
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), put: vi.fn(), delete: vi.fn() } }))
vi.mock('@/api/companies', () => ({ getProfile: vi.fn() }))

const get = vi.mocked(http.get)
const put = vi.mocked(http.put)
const del = vi.mocked(http.delete)

const LONG = '대금 지급이 늦지 않았고 담당자 회신이 빨랐습니다. '.repeat(5).trim()
const LOAD_FAILED = '리뷰 원문을 불러오지 못했습니다. 잠시 후 다시 시도하십시오'

const row = (id) => ({
  reviewId: id,
  agencyCode: `A${id}`,
  agencyName: `기관${id}`,
  ratingChange: 4,
  ratingPayment: 4,
  ratingCommunication: 4,
  summaryLine: `${LONG.slice(0, 60)}…`,
  author: { companyId: 3, companyName: '다온시스템', withdrawn: false },
  mine: true,
  createdAt: '2026-12-03T10:00:00+09:00',
  updatedAt: '2026-12-03T10:00:00+09:00',
})
const full = (id) => ({
  reviewId: id,
  ratingChange: 5,
  ratingPayment: 4,
  ratingCommunication: 3,
  content: LONG,
  mine: true,
})
const pageBody = (items, totalCount = items.length, size = 8) => ({
  items,
  page: 1,
  size,
  totalCount,
})
const rowsOf = (...ids) => ids.map(row)

let reviews // GET /members/me/reviews 응답: (page) => Promise
let agency // GET /agencies/{code}/reviews 응답: () => Promise
let wrapper
let router

async function mountAt(path = '/posts/mine?tab=reviews') {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts/mine', name: 'my-activity', component: MyActivityView },
      { path: '/posts/:postId(\\d+)', component: { template: '<p />' } },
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
const confirm = () => body().find('.confirm-dialog')
const reviewCount = () => wrapper.find('[data-tab="reviews"]').text()
const reviewCalls = () => get.mock.calls.filter(([url]) => url === '/members/me/reviews')
const serve = (items, totalCount) => () => Promise.resolve(pageBody(items, totalCount))

async function askAndConfirm(i = 0) {
  rows()[i].find('.review-tab__delete').element.focus()
  await rows()[i].find('.review-tab__delete').trigger('click')
  await flushPromises()
  await confirm().findAll('.v-btn')[1].trigger('click')
  await flushPromises()
}
// 지운 뒤부터 목록이 바뀐다
function afterDelete(next) {
  del.mockImplementation(async () => {
    reviews = next
    return null
  })
}

beforeEach(() => {
  get.mockReset().mockImplementation((url, config) => {
    if (url === '/members/me/reviews') return reviews(config.params.page)
    if (url === '/members/me/posts') {
      const post = {
        postId: 7,
        category: 'QUESTION',
        title: '글',
        author: { companyId: 3, companyName: '다온시스템', withdrawn: false },
        bid: null,
        createdAt: '2026-12-03T10:00:00+09:00',
        commentCount: 0,
      }
      return Promise.resolve(pageBody([post]))
    }
    if (url === '/members/me/comments') {
      const comment = {
        commentId: 9,
        postId: 7,
        postTitle: '글',
        summaryLine: '댓글',
        createdAt: '2026-12-03T10:00:00+09:00',
      }
      return Promise.resolve(pageBody([comment]))
    }
    return agency()
  })
  put.mockReset().mockResolvedValue({ reviewId: 1 })
  del.mockReset().mockResolvedValue(null)
  vi.mocked(getProfile).mockReset().mockResolvedValue({ businessNo: '1234567890' })
  reviews = serve(rowsOf(1))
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

describe('FR-MYPAGE-02.6 내 활동에서 내 리뷰 수정', () => {
  it('[1] 글 · 댓글 탭에는 수정 · 삭제 단추가 없다', async () => {
    await mountAt('/posts/mine')
    for (const tab of ['posts', 'comments']) {
      await wrapper.find(`[data-tab="${tab}"]`).trigger('click')
      await flushPromises()
      expect(rows()).toHaveLength(1)
      expect(wrapper.find('.review-tab__edit, .review-tab__delete').exists()).toBe(false)
    }
  })

  it('[2] 60자 넘는 원문이 창과 저장 요청에 그대로 들어가고, 저장하면 줄을 둔 채 목록을 다시 받는다', async () => {
    await mountAt()
    await editButton().trigger('click')
    await flushPromises()

    expect(LONG.length).toBeGreaterThan(60)
    expect(get).toHaveBeenCalledWith('/agencies/A1/reviews', {
      params: { sort: 'latest', page: 1, size: 100 },
    })
    expect(editDialog().find('textarea').element.value).toBe(LONG)

    reviews = () => new Promise(() => {})
    await editDialog().find('.review-dialog__submit').trigger('click')
    await flushPromises()
    expect(put).toHaveBeenCalledWith('/reviews/1', {
      ratingChange: 5,
      ratingPayment: 4,
      ratingCommunication: 3,
      content: LONG,
    })
    expect(reviewCalls()).toHaveLength(2)
    expect(rows()).toHaveLength(1)
  })

  it('[3] 원문을 못 받으면 창을 열지 않고 그 줄에 알린다', async () => {
    reviews = serve(rowsOf(1, 2))
    agency = () => Promise.reject(new Error('500'))
    await mountAt()
    await editButton().trigger('click')
    await flushPromises()

    expect(editDialog().exists()).toBe(false)
    expect(rows()[0].find('[role="alert"]').text()).toBe(LOAD_FAILED)
    expect(rows()[1].find('[role="alert"]').exists()).toBe(false)
  })

  it.each([
    ['탭', '/posts/mine'],
    ['쪽', '/posts/mine?tab=reviews&page=2'],
  ])('[4] 원문을 받는 중에 %s을 옮기면 늦은 응답으로 창이 열리지 않는다', async (_, to) => {
    let resolve
    agency = () => new Promise((done) => (resolve = done))
    reviews = serve(rowsOf(1), 9)
    await mountAt()
    await editButton().trigger('click')

    await router.push(to)
    await flushPromises()
    resolve(pageBody([full(1)], 1, 100))
    await flushPromises()

    expect(editDialog().exists()).toBe(false)
  })
})

describe('FR-MYPAGE-02.6 내 활동에서 내 리뷰 삭제', () => {
  it('[5] 지우면 목록과 탭 숫자를 다시 받고, 초점은 그 자리에 온 줄의 기관 이름으로 간다', async () => {
    reviews = serve(rowsOf(1, 2, 3))
    await mountAt()
    afterDelete(serve(rowsOf(2, 3)))
    await askAndConfirm()

    expect(del).toHaveBeenCalledWith('/reviews/1')
    expect(rows()).toHaveLength(2)
    expect(reviewCount()).toBe('리뷰 2')
    expect(document.activeElement.textContent.trim()).toBe('기관2')
  })

  it('[5] 실패하면 창에 알리고 열어 둔다', async () => {
    del.mockRejectedValue(new ApiError({ code: 'SERVER_ERROR', message: 'x', status: 500 }))
    await mountAt()
    await askAndConfirm()

    expect(confirm().find('[role="alert"]').text()).toBe('리뷰를 지우지 못했습니다')
    expect(wrapper.findComponent(ConfirmDialog).props('modelValue')).toBe(true)
    expect(reviewCalls()).toHaveLength(1)
  })

  it('[6] 마지막 쪽이 비면 앞 쪽으로 가고, 초점은 앞 쪽의 맨 끝 줄로 간다', async () => {
    reviews = serve(rowsOf(9), 9)
    await mountAt('/posts/mine?tab=reviews&page=2')
    afterDelete((page) =>
      Promise.resolve(pageBody(page === 1 ? rowsOf(1, 2, 3, 4, 5, 6, 7, 8) : [], 8)),
    )
    await askAndConfirm()
    // Vuetify 창이 붙어 있으면 라우터 이동이 setTimeout 뒤에 끝난다
    await new Promise((resolve) => setTimeout(resolve))
    await flushPromises()

    expect(router.currentRoute.value.fullPath).toBe('/posts/mine?tab=reviews')
    expect(rows()).toHaveLength(8)
    expect(document.activeElement.textContent.trim()).toBe('기관8')
  })

  it('[6][7] 하나도 안 남으면 「아직 쓴 리뷰가 없습니다」, 탭 숫자 0, 초점은 제목', async () => {
    await mountAt()
    afterDelete(serve([]))
    await askAndConfirm()

    expect(wrapper.text()).toContain('아직 쓴 리뷰가 없습니다')
    expect(reviewCount()).toBe('리뷰 0')
    expect(document.activeElement).toBe(wrapper.find('h1').element)
  })

  it('[6] 지운 뒤 목록을 못 받으면 오류를 알리고 옛 탭 숫자를 남기지 않는다', async () => {
    await mountAt()
    afterDelete(() => Promise.reject(new Error('500')))
    await askAndConfirm()

    expect(wrapper.text()).toContain('내가 쓴 리뷰를 불러오지 못했습니다')
    expect(reviewCount()).toBe('리뷰')
  })

  it('[6] 지운 뒤 목록을 받는 중에 탭을 옮겨도 늦게 온 응답으로 리뷰 탭 숫자가 바뀐다', async () => {
    reviews = serve(rowsOf(1, 2, 3))
    await mountAt()
    let resolve
    afterDelete(() => new Promise((done) => (resolve = done)))
    await askAndConfirm()

    await router.push('/posts/mine')
    await flushPromises()
    resolve(pageBody(rowsOf(2, 3)))
    await flushPromises()

    expect(reviewCount()).toBe('리뷰 2')
    expect(wrapper.find('.review-tab__row').exists()).toBe(false)
  })

  it('[6] 지운 뒤 탭을 오가다 새 목록이 실패해도 먼저 보낸 응답의 숫자로 맞춘다', async () => {
    reviews = serve(rowsOf(1, 2, 3))
    await mountAt()
    let resolve
    afterDelete(() => new Promise((done) => (resolve = done)))
    await askAndConfirm()

    let reject
    reviews = () => new Promise((_, fail) => (reject = fail))
    await router.push('/posts/mine')
    await router.push('/posts/mine?tab=reviews')
    await flushPromises()
    resolve(pageBody(rowsOf(2, 3)))
    await flushPromises()
    reject(new Error('500'))
    await flushPromises()

    expect(wrapper.text()).toContain('내가 쓴 리뷰를 불러오지 못했습니다')
    expect(reviewCount()).toBe('리뷰 2')
  })

  it('[2] 저장은 개수를 바꾸지 않으므로, 저장 뒤 목록을 못 받아도 탭 숫자는 그대로다', async () => {
    await mountAt()
    await editButton().trigger('click')
    await flushPromises()
    reviews = () => Promise.reject(new Error('500'))
    await editDialog().find('.review-dialog__submit').trigger('click')
    await flushPromises()

    expect(wrapper.text()).toContain('내가 쓴 리뷰를 불러오지 못했습니다')
    expect(reviewCount()).toBe('리뷰 1')
  })

  it('[FR-MYPAGE-01.32] 960px 미만에서 눈에만 숨긴 제목도 마지막 리뷰를 지운 뒤 초점을 받는다', async () => {
    const originalWidth = window.innerWidth
    const setWidth = async (width) => {
      window.innerWidth = width
      window.dispatchEvent(new Event('resize'))
      await flushPromises()
    }
    await setWidth(360)
    try {
      await mountAt()
      afterDelete(serve([]))
      await askAndConfirm()

      const title = wrapper.find('h1')
      expect(title.element.closest('.d-sr-only')).not.toBeNull()
      expect(document.activeElement).toBe(title.element)
    } finally {
      await setWidth(originalWidth)
    }
  })
})
