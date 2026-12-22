// FR-BOARD-02.7 (디자인 시안 v2): 커뮤니티 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import ApiError from '@/api/ApiError'
import inputSource from '@/components/posts/PostCommentInput.vue?raw'
import PostComments from '@/components/posts/PostComments.vue'
import { useAuthStore } from '@/stores/auth'

// FR-BOARD-04.10 댓글 쓰기. http 모듈만 목이라 api/comments.js·PostCommentInput·ListPagination을 함께 거친다.
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), post: vi.fn() } }))

const get = vi.mocked(http.get)
const post = vi.mocked(http.post)

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

const T1 = '2026-12-04T10:00:00+09:00'

function comment(content, commentId = 1) {
  return {
    commentId,
    parentId: null,
    content,
    author: { companyId: 3, companyName: '(주)한빛소프트', withdrawn: false },
    mine: false,
    deleted: false,
    createdAt: T1,
    updatedAt: T1,
    replies: [],
  }
}

function pageBody(items, totalCount, page = 1, commentCount = totalCount) {
  return { items, page, size: 20, totalCount, commentCount }
}

const login = () => useAuthStore().setLogin({ accessToken: 'x', member: { memberId: 1 } })

let wrapper
let router
async function mountComments() {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', component: { template: '<div />' } },
      { path: '/posts/:postId', component: { template: '<div />' } },
      { path: '/login', component: { template: '<div />' } },
    ],
  })
  router.push('/posts/7')
  await router.isReady()
  wrapper = mount(PostComments, {
    props: { postId: 7 },
    attachTo: document.body,
    global: { plugins: [router] },
  })
  await flushPromises()
}
const textarea = () => wrapper.find('textarea')
const submitButton = () => wrapper.findAll('.v-btn').find((b) => b.text() === '등록')
const typeText = async (text) => {
  await textarea().setValue(text)
}

describe('FR-BOARD-04.10 댓글 쓰기', () => {
  const scrollIntoView = vi.fn()

  beforeEach(() => {
    get.mockReset()
    post.mockReset()
    scrollIntoView.mockReset()
    Element.prototype.scrollIntoView = scrollIntoView // jsdom에는 없다
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    delete Element.prototype.scrollIntoView
  })

  it('[1] 로그인했으면 댓글이 0개여도 자리표시가 있는 상자와 「0 / 500」·막힌 「등록」이 보인다', async () => {
    login()
    get.mockResolvedValue(pageBody([], 0))

    await mountComments()

    expect(textarea().attributes('placeholder')).toBe(
      '댓글을 남겨 주십시오. 댓글에는 회사명이 함께 보입니다.',
    )
    expect(wrapper.find('[data-testid="comment-count"]').text().replace(/\s+/g, ' ')).toBe(
      '0 / 500',
    )
    expect(submitButton().attributes('disabled')).toBeDefined()
  })

  it.each([
    [501, true],
    [500, false],
  ])(
    '[2] 이모지 %i자는 코드포인트로 세어 「등록」 막힘: %s (입력은 안 잘린다)',
    async (count, blocked) => {
      login()
      get.mockResolvedValue(pageBody([comment('첫 댓글')], 1))
      await mountComments()

      await typeText('😀'.repeat(count))

      expect(submitButton().attributes('disabled') !== undefined).toBe(blocked)
      const number = wrapper.find('[data-testid="comment-count"] span')
      expect(number.text()).toBe(String(count))
      expect(number.classes('text-error')).toBe(blocked)
      expect([...textarea().element.value]).toHaveLength(count)
    },
  )

  it('[3] 공백·줄바꿈뿐이면 「등록」이 막힌다', async () => {
    login()
    get.mockResolvedValue(pageBody([comment('첫 댓글')], 1))
    await mountComments()

    await typeText(' \n\t ')

    expect(submitButton().attributes('disabled')).toBeDefined()
    await submitButton().trigger('click')
    expect(post).not.toHaveBeenCalled()
  })

  it('[4] 보내는 동안 입력·버튼이 막히고, 두 번 눌러도 POST는 한 번이다', async () => {
    login()
    get.mockResolvedValue(pageBody([comment('첫 댓글')], 1))
    await mountComments()
    const sending = deferred()
    post.mockReturnValue(sending.promise)
    await typeText('안녕하세요')

    await submitButton().trigger('click')
    await submitButton().trigger('click')

    expect(post).toHaveBeenCalledTimes(1)
    expect(post).toHaveBeenCalledWith('/posts/7/comments', { content: '안녕하세요' })
    expect(textarea().attributes('disabled')).toBeDefined()
    expect(submitButton().attributes('disabled')).toBeDefined()
    sending.resolve(comment('안녕하세요', 99))
    await flushPromises()
  })

  it('[5] 성공하면 입력을 비우고 마지막 쪽을 부르며, 새 댓글로 스크롤·「등록했습니다」·입력에 포커스한다', async () => {
    login()
    get.mockResolvedValueOnce(pageBody([comment('첫 댓글')], 20))
    await mountComments()
    const reload = deferred()
    get.mockReturnValueOnce(reload.promise)
    post.mockResolvedValue(comment('안녕하세요', 99))
    await typeText('안녕하세요')

    await submitButton().trigger('click')
    await flushPromises()

    expect(get).toHaveBeenLastCalledWith('/posts/7/comments', { params: { page: 2 } })
    expect(textarea().element.value).toBe('')
    expect(wrapper.find('h3').exists()).toBe(true)
    expect(wrapper.find('[role="status"]').text()).toContain('불러오는 중')
    expect(wrapper.find('[aria-live="polite"]').text()).toBe('등록했습니다')
    expect(document.activeElement).toBe(textarea().element)

    reload.resolve(pageBody([comment('안녕하세요', 99)], 21, 2, 21))
    await flushPromises()

    expect(wrapper.find('h3').text().replace(/\s+/g, '')).toBe('댓글21')
    const created = wrapper.find('[data-comment-id="99"]')
    expect(created.text()).toContain('안녕하세요')
    expect(scrollIntoView).toHaveBeenCalledTimes(1)
    expect(scrollIntoView).toHaveBeenCalledWith({ block: 'nearest' })
    expect(scrollIntoView.mock.contexts[0]).toBe(created.element)
    expect(document.activeElement).toBe(textarea().element)
  })

  it('[6] 실패하면 상자 아래에 「댓글을 등록하지 못했습니다」가 보이고 입력이 남는다', async () => {
    login()
    get.mockResolvedValue(pageBody([comment('첫 댓글')], 1))
    await mountComments()
    post.mockRejectedValue(new ApiError({ code: 'X', message: '개발자용', status: 500 }))
    await typeText('안녕하세요')

    await submitButton().trigger('click')
    await flushPromises()

    expect(wrapper.find('[role="alert"]').text()).toBe('댓글을 등록하지 못했습니다')
    expect(textarea().element.value).toBe('안녕하세요')
    expect(textarea().attributes('disabled')).toBeUndefined()
    expect(get).toHaveBeenCalledTimes(1)
  })

  it('[7] 404 POST_NOT_FOUND면 「이 글은 지워졌습니다」와 「목록으로」(/posts)가 보이고 입력이 남는다', async () => {
    login()
    get.mockResolvedValue(pageBody([comment('첫 댓글')], 1))
    await mountComments()
    post.mockRejectedValue(new ApiError({ code: 'POST_NOT_FOUND', message: '글', status: 404 }))
    await typeText('안녕하세요')

    await submitButton().trigger('click')
    await flushPromises()

    const alert = wrapper.find('[role="alert"]')
    expect(alert.text()).toContain('이 글은 지워졌습니다')
    expect(alert.text()).not.toContain('댓글을 등록하지 못했습니다')
    const link = alert.find('a')
    expect(link.text()).toBe('목록으로')
    expect(link.attributes('href')).toBe('/posts')
    expect(textarea().element.value).toBe('안녕하세요')
  })

  // FR-BOARD-02.10 7번: 검정 「로그인」 버튼이 회색 바 오른쪽 「로그인하러 가기 →」 링크로 바뀌어 누르는 대상을 고침. 가는 곳 확인은 그대로다.
  it('[8] 로그인하지 않았으면 상자 대신 안내가 보이고, 「로그인하러 가기」는 /login?redirect=/posts/7로 보낸다', async () => {
    get.mockResolvedValue(pageBody([comment('첫 댓글')], 1))
    await mountComments()

    expect(textarea().exists()).toBe(false)
    expect(wrapper.text()).toContain('로그인하면 댓글을 쓸 수 있습니다')
    await wrapper
      .findAll('a')
      .find((a) => a.text().startsWith('로그인하러 가기'))
      .trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.path).toBe('/login')
    expect(router.currentRoute.value.query.redirect).toBe('/posts/7')
  })

  it('FR-BOARD-02.10 [7] 비로그인 안내는 바 하나에 글과 더 보기 링크(/login?redirect=/posts/7)이고 「로그인」 버튼은 없다', async () => {
    get.mockResolvedValue(pageBody([comment('첫 댓글')], 1))
    await mountComments()

    const bar = wrapper.find('.post-comments__login')
    expect(bar.find('p').text()).toBe('로그인하면 댓글을 쓸 수 있습니다')
    const link = bar.find('a.ui-more-link')
    expect(link.find('.ui-more-link__text').text()).toBe('로그인하러 가기')
    expect(link.attributes('href')).toBe('/login?redirect=/posts/7')
    expect(bar.find('.v-btn').exists()).toBe(false)
  })

  it('[9] 쓰던 중 로그아웃하면 안내로 바뀌고 글자·오류를 지운다. 다시 로그인하면 빈 상자다', async () => {
    login()
    get.mockResolvedValue(pageBody([comment('첫 댓글')], 1))
    await mountComments()
    post.mockRejectedValue(new ApiError({ code: 'X', message: '개발자용', status: 500 }))
    await typeText('쓰던 글')
    await submitButton().trigger('click')
    await flushPromises()
    expect(wrapper.find('[role="alert"]').exists()).toBe(true)

    useAuthStore().clear()
    await flushPromises()

    expect(textarea().exists()).toBe(false)
    expect(wrapper.text()).toContain('로그인하면 댓글을 쓸 수 있습니다')
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)

    login()
    await flushPromises()

    expect(textarea().element.value).toBe('')
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  it('[10] 로그인을 되살리는 중이면 상자도 안내도 그리지 않는다', async () => {
    useAuthStore().isRestoring = true
    get.mockResolvedValue(pageBody([comment('첫 댓글')], 1))

    await mountComments()

    expect(textarea().exists()).toBe(false)
    expect(wrapper.text()).not.toContain('로그인하면 댓글을 쓸 수 있습니다')
    expect(wrapper.text()).toContain('첫 댓글')
  })

  it('[11] 처음 여는 중과 목록 실패에는 상자도 안내도 없다', async () => {
    login()
    const first = deferred()
    get.mockReturnValueOnce(first.promise)

    await mountComments()
    expect(textarea().exists()).toBe(false)

    first.reject(new ApiError({ code: 'X', message: '개발자용', status: 500 }))
    await flushPromises()

    expect(wrapper.find('[role="alert"]').text()).toBe('댓글을 불러오지 못했습니다')
    expect(textarea().exists()).toBe(false)
  })

  it('[12] 등록 뒤 받은 totalCount의 마지막 쪽이 더 뒤면 그 쪽을 한 번 더 부르고, 거기서 새 댓글로 스크롤한다', async () => {
    login()
    get.mockResolvedValueOnce(pageBody([comment('첫 댓글')], 19))
    await mountComments()
    post.mockResolvedValue(comment('안녕하세요', 99))
    get.mockResolvedValueOnce(pageBody([comment('남의 댓글', 50)], 22, 1, 22))
    get.mockResolvedValueOnce(pageBody([comment('안녕하세요', 99)], 41, 2, 41))
    await typeText('안녕하세요')

    await submitButton().trigger('click')
    await flushPromises()

    expect(get).toHaveBeenCalledTimes(3)
    expect(get).toHaveBeenNthCalledWith(2, '/posts/7/comments')
    expect(get).toHaveBeenNthCalledWith(3, '/posts/7/comments', { params: { page: 2 } })
    const created = wrapper.find('[data-comment-id="99"]')
    expect(created.text()).toContain('안녕하세요')
    expect(wrapper.find('[data-comment-id="50"]').exists()).toBe(false)
    expect(scrollIntoView).toHaveBeenCalledTimes(1)
    expect(scrollIntoView.mock.contexts[0]).toBe(created.element)
    // 2쪽 응답이 또 totalCount 41(마지막 3쪽)이어도 더 부르지 않는다
    expect(get).toHaveBeenCalledTimes(3)
  })

  // #721 지은 리뷰: 등록 뒤 목록이 줄었다 늘며 쓰기 상자가 창 밖으로 밀렸다. jsdom은 높이가 0이라 모의한다.
  it('[13] 등록 뒤 부르는 동안 자리 표시가 앞 목록 높이를 지키고, 응답 뒤에는 푼다', async () => {
    login()
    get.mockResolvedValueOnce(pageBody([comment('첫 댓글')], 5))
    await mountComments()
    wrapper.find('ul.post-comments__list').element.getBoundingClientRect = () => ({ height: 480 })
    post.mockResolvedValue(comment('안녕하세요', 99))
    const reload = deferred()
    get.mockReturnValueOnce(reload.promise)
    await typeText('안녕하세요')

    await submitButton().trigger('click')
    await flushPromises()
    expect(wrapper.find('div.post-comments__list').element.style.minHeight).toBe('480px')

    reload.resolve(pageBody([comment('첫 댓글'), comment('안녕하세요', 99)], 6))
    await flushPromises()

    expect(wrapper.find('div.post-comments__list').exists()).toBe(false)
    expect(wrapper.find('ul.post-comments__list').element.style.minHeight).toBe('')
  })

  // FR-BOARD-01.14 C4 (02.8 4번의 흰 카드 · 그림자를 바꿈): 1px --line 테두리 · 모서리 0 · 그림자 없음, 글이 비었거나 공백뿐이면 「등록」이 막힌다
  it('[01.14 C4] 입력 칸은 1px --line 테두리 · 모서리 0 · 그림자 없음이고, 비었거나 공백뿐이면 「등록」이 흐리다(disabled)', async () => {
    login()
    get.mockResolvedValue(pageBody([comment('첫 댓글')], 1))
    await mountComments()

    expect(submitButton().attributes('disabled')).toBeDefined()
    await typeText('   ')
    expect(submitButton().attributes('disabled')).toBeDefined()
    await typeText('안녕')
    expect(submitButton().attributes('disabled')).toBeUndefined()

    const rule = inputSource.match(/\.post-comment-input\s*\{([^}]*)\}/)[1]
    expect(rule).toMatch(/border:\s*1px solid var\(--line\)/)
    expect(rule).toMatch(/border-radius:\s*0\b/)
    expect(rule).not.toMatch(/box-shadow/)
  })
})
