import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import ApiError from '@/api/ApiError'
import { CURRENT_POST_CATEGORY_KEY } from '@/utils/communityLayout'
import PostDetailView from '@/views/posts/PostDetailView.vue'

// FR-BOARD-01.7 `/posts/:postId` 글 보기 화면 (체크리스트 1~11, 12는 사람 확인)
// http 모듈만 목이다: api/posts.js와 화면을 함께 거쳐 GET /posts/{postId} 요청을 본다.
// 라우터는 메모리 기록의 실제 vue-router이다. 목록에서 왔는지는 window.history.state.back으로 판단한다.
vi.mock('@/api/http', () => ({ default: { get: vi.fn() } }))

const get = vi.mocked(http.get)

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

function post(overrides = {}) {
  return {
    postId: 7,
    category: 'QUESTION',
    title: '적격심사 서류 중 실적증명은 어디서 떼나요?',
    content: '처음으로 적격심사 대상 공고에 들어가 보려고 합니다.\n<b>굵게</b>',
    author: { companyId: 3, companyName: '(주)한빛소프트', withdrawn: false },
    mine: false,
    createdAt: '2026-12-04T14:20:00+09:00',
    updatedAt: '2026-12-04T14:20:00+09:00',
    ...overrides,
  }
}

function apiError(status, code = 'X') {
  return new ApiError({ code, message: '개발자용', status })
}

let router
let wrapper

async function mountAt(path, provide = {}) {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', name: 'posts', component: { template: '<p>목록</p>' } },
      { path: '/posts/:postId(\\d+)', name: 'post-detail', component: PostDetailView },
      { path: '/posts/:postId(\\d+)/edit', name: 'post-edit', component: { template: '<p />' } },
    ],
  })
  await router.push(path)
  wrapper = mount(RouterView, { global: { plugins: [router], provide } })
  await flushPromises()
}

const norm = (text) => text.replace(/\s+/g, ' ').trim()
// 칸 사이 간격은 CSS 여백이라 글자에는 공백이 없다. 공백을 모두 빼고 비교한다.
const compact = (text) => text.replace(/\s+/g, '')
const button = (label) => wrapper.findAll('.v-btn').find((b) => b.text() === label)

describe('FR-BOARD-01.7 글 보기 화면', () => {
  beforeEach(() => {
    get.mockReset()
    get.mockResolvedValue(post())
    window.history.replaceState(null, '')
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  it('[1] GET /posts/7을 한 번 보내고(로그인 없이), 기다리는 동안 자리 표시가 보이며, 틀 밖(inject 없음)에서도 오류가 없다', async () => {
    const pending = deferred()
    get.mockReturnValue(pending.promise)

    await mountAt('/posts/7')

    expect(get).toHaveBeenCalledTimes(1)
    expect(get).toHaveBeenCalledWith('/posts/7')
    expect(wrapper.find('[role="status"]').text()).toBe('글을 불러오는 중이에요')
    expect(wrapper.find('article').exists()).toBe(false)

    pending.resolve(post())
    await flushPromises()
    expect(wrapper.find('article').exists()).toBe(true)
  })

  it('[2][10][11] 머리: h1 「게시판」, 「[질문] 제목」, 「작성 회사명 | 작성일 2026.12.04 14:20」, 본문은 글자, 분류를 틀에 알린다', async () => {
    const notify = vi.fn()

    await mountAt('/posts/7', { [CURRENT_POST_CATEGORY_KEY]: notify })

    expect(wrapper.findAll('h1').map((h) => h.text())).toEqual(['게시판'])
    expect(norm(wrapper.find('h2').text())).toBe(
      '[질문] 적격심사 서류 중 실적증명은 어디서 떼나요?',
    )
    expect(compact(wrapper.find('p.post-detail-view__meta').text())).toBe(
      '작성(주)한빛소프트|작성일2026.12.0414:20',
    )
    const time = wrapper.find('time')
    expect(time.attributes('datetime')).toBe('2026-12-04T14:20:00+09:00')
    expect(time.text()).toBe('2026.12.04 14:20')
    // 본문은 글자로만 보이고 새 태그가 생기지 않는다
    expect(wrapper.find('.post-detail-view__content').text()).toContain('<b>굵게</b>')
    expect(wrapper.find('.post-detail-view__content b').exists()).toBe(false)
    expect(notify).toHaveBeenCalledTimes(1)
    expect(notify).toHaveBeenCalledWith('QUESTION')
  })

  it('[3] 탈퇴한 회원이면 「탈퇴한 회원」, 수정 시각이 뒤일 때만 「수정됨」이 붙는다', async () => {
    get.mockResolvedValue(
      post({
        author: { companyId: null, companyName: null, withdrawn: true },
        updatedAt: '2026-12-04T14:21:00+09:00',
      }),
    )
    await mountAt('/posts/7')

    const meta = compact(wrapper.find('p.post-detail-view__meta').text())
    expect(meta).toBe('작성탈퇴한회원|작성일2026.12.0414:20|수정됨')
    wrapper.unmount()

    // 같은 시각이면 문자열 모양이 달라도 「수정됨」이 없다
    get.mockResolvedValue(post({ updatedAt: '2026-12-04T05:20:00Z' }))
    await mountAt('/posts/7')
    expect(wrapper.find('p.post-detail-view__meta').text()).not.toContain('수정됨')
  })

  it('[4] 내 글이면 「수정」(/posts/7/edit 링크)·「삭제」가 보이고 삭제를 눌러도 아무 일 없으며, 남의 글이면 둘 다 없다', async () => {
    get.mockResolvedValue(post({ mine: true }))
    await mountAt('/posts/7')

    expect(button('수정').attributes('href')).toBe('/posts/7/edit')
    await button('삭제').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.fullPath).toBe('/posts/7')
    expect(get).toHaveBeenCalledTimes(1)
    expect(wrapper.find('article').exists()).toBe(true)
    wrapper.unmount()

    get.mockResolvedValue(post({ mine: false }))
    await mountAt('/posts/7')
    expect(button('수정')).toBeUndefined()
    expect(button('삭제')).toBeUndefined()
    expect(button('목록')).toBeDefined()
  })

  it('[5] 같은 사이트의 목록(/posts?page=2)에서 왔으면 「목록」이 router.back()이다', async () => {
    window.history.replaceState({ back: '/posts?page=2' }, '')
    await mountAt('/posts/7')
    const back = vi.spyOn(router, 'back').mockImplementation(() => {})
    const push = vi.spyOn(router, 'push')

    await button('목록').trigger('click')

    expect(back).toHaveBeenCalledTimes(1)
    expect(push).not.toHaveBeenCalled()
  })

  it('[5] 바로 열었거나 다른 글·화면에서 왔으면 「목록」이 /posts로 간다', async () => {
    window.history.replaceState({ back: '/posts/3' }, '')
    await mountAt('/posts/7')
    const back = vi.spyOn(router, 'back').mockImplementation(() => {})

    await button('목록').trigger('click')
    await flushPromises()

    expect(back).not.toHaveBeenCalled()
    expect(router.currentRoute.value.fullPath).toBe('/posts')
  })

  it('[6][9] 404와 400(/posts/0 포함)이면 「글을 찾을 수 없어요」와 /posts로 가는 「목록」 버튼이다', async () => {
    get.mockRejectedValue(apiError(404, 'POST_NOT_FOUND'))
    await mountAt('/posts/0')

    expect(get).toHaveBeenCalledWith('/posts/0')
    expect(wrapper.text()).toContain('글을 찾을 수 없어요')
    expect(wrapper.text()).not.toContain('불러오지 못했어요')
    expect(button('목록').attributes('href')).toBe('/posts')
    expect(button('다시 시도')).toBeUndefined()
    wrapper.unmount()

    get.mockRejectedValue(apiError(400, 'INVALID_INPUT'))
    await mountAt('/posts/99999999999999999999')
    expect(wrapper.text()).toContain('글을 찾을 수 없어요')
  })

  it('[7] 5xx·네트워크 실패면 「글을 불러오지 못했어요」와 「다시 시도」이고, 누르면 다시 요청해 글을 보인다', async () => {
    get.mockRejectedValueOnce(apiError(500, 'INTERNAL_ERROR'))
    await mountAt('/posts/7')

    expect(wrapper.find('[role="alert"]').text()).toBe('글을 불러오지 못했어요')
    expect(wrapper.text()).not.toContain('글을 찾을 수 없어요')
    expect(get).toHaveBeenCalledTimes(1)

    get.mockRejectedValueOnce(new ApiError({ code: 'NETWORK_ERROR', message: '끊김' }))
    await button('다시 시도').trigger('click')
    await flushPromises()
    expect(get).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[role="alert"]').text()).toBe('글을 불러오지 못했어요')

    await button('다시 시도').trigger('click')
    await flushPromises()
    expect(get).toHaveBeenCalledTimes(3)
    expect(wrapper.find('article').exists()).toBe(true)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  it('[8] 글 번호가 바뀌면 다시 부르고, 늦게 온 앞 글의 응답은 버린다', async () => {
    const first = deferred()
    const second = deferred()
    get.mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise)
    const notify = vi.fn()
    await mountAt('/posts/7', { [CURRENT_POST_CATEGORY_KEY]: notify })

    await router.push('/posts/8')
    await flushPromises()
    expect(get).toHaveBeenCalledTimes(2)
    expect(get).toHaveBeenLastCalledWith('/posts/8')

    second.resolve(post({ postId: 8, category: 'FREE', title: '여덟 번째 글' }))
    await flushPromises()
    first.resolve(post({ postId: 7, category: 'BID_TALK', title: '일곱 번째 글' }))
    await flushPromises()

    expect(norm(wrapper.find('h2').text())).toBe('[자유] 여덟 번째 글')
    expect(notify).toHaveBeenCalledTimes(1)
    expect(notify).toHaveBeenCalledWith('FREE')
  })
})
