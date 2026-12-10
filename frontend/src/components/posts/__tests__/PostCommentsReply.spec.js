// FR-BOARD-02.7 (디자인 시안 v2): 커뮤니티 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import ApiError from '@/api/ApiError'
import PostComments from '@/components/posts/PostComments.vue'
import { useAuthStore } from '@/stores/auth'

// FR-BOARD-04.11 답글 쓰기. http 모듈만 목이라 api/comments.js·PostCommentInput·PostCommentItem·ListPagination을 함께 거친다.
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

function comment(content, commentId = 1, replies = []) {
  return {
    commentId,
    parentId: null,
    content,
    author: { companyId: 3, companyName: '(주)한빛소프트', withdrawn: false },
    mine: false,
    deleted: false,
    createdAt: T1,
    updatedAt: T1,
    replies,
  }
}

function replyOf(content, commentId, parentId) {
  return { ...comment(content, commentId), parentId }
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
const replyBox = () => wrapper.find('.post-comments__reply-box')
const textarea = () => replyBox().find('textarea')
const replyButton = (commentId) =>
  wrapper.find(`[data-comment-id="${commentId}"] .post-comment-item__reply-button`)
const boxButton = (label) =>
  replyBox()
    .findAll('.v-btn')
    .find((b) => b.text() === label)
const openReply = async (commentId) => {
  await replyButton(commentId).trigger('click')
  await flushPromises()
}
const typeText = async (text) => {
  await textarea().setValue(text)
}

describe('FR-BOARD-04.11 답글 쓰기', () => {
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

  it('[1] 「답글」을 누르면 그 댓글의 답글들 맨 끝에 상자가 열리고 입력에 포커스한다. 「답글」은 aria-expanded=true', async () => {
    login()
    get.mockResolvedValue(
      pageBody([comment('첫 댓글', 1, [replyOf('기존 답글', 11, 1)]), comment('둘째 댓글', 2)], 2),
    )
    await mountComments()
    expect(replyButton(1).attributes('aria-expanded')).toBe('false')

    await openReply(1)

    const parent = wrapper.find('[data-comment-id="1"]')
    const lastChild = parent.element.lastElementChild
    expect(lastChild).toBe(replyBox().element)
    expect(lastChild.previousElementSibling.tagName).toBe('UL') // 기존 답글들 바로 뒤
    expect(wrapper.findAll('.post-comments__reply-box')).toHaveLength(1)
    expect(textarea().attributes('placeholder')).toBe(
      '답글을 남겨 주십시오. 답글에는 회사명이 함께 보입니다.',
    )
    expect(textarea().attributes('aria-label')).toBe('답글')
    expect(boxButton('취소')).toBeDefined()
    expect(boxButton('등록')).toBeDefined()
    expect(replyButton(1).attributes('aria-expanded')).toBe('true')
    expect(document.activeElement).toBe(textarea().element)
  })

  it('[1-1] 「답글」 버튼은 보이는 글자는 그대로이고, 이름에 회사명(탈퇴면 「탈퇴한 회원」)이 든다', async () => {
    login()
    const withdrawn = comment('탈퇴 댓글', 2)
    withdrawn.author = { companyId: null, companyName: null, withdrawn: true }
    get.mockResolvedValue(pageBody([comment('첫 댓글', 1), withdrawn], 2))

    await mountComments()

    expect(replyButton(1).text()).toBe('답글')
    expect(replyButton(1).attributes('aria-label')).toBe('(주)한빛소프트 댓글에 답글')
    expect(replyButton(2).attributes('aria-label')).toBe('탈퇴한 회원 댓글에 답글')
  })

  it('[2] 다른 댓글의 「답글」을 누르면 앞 상자는 닫히고 쓰던 글자는 버려진다', async () => {
    login()
    get.mockResolvedValue(pageBody([comment('첫 댓글', 1), comment('둘째 댓글', 2)], 2))
    await mountComments()
    await openReply(1)
    await typeText('쓰던 답글')

    await openReply(2)

    expect(wrapper.findAll('.post-comments__reply-box')).toHaveLength(1)
    expect(wrapper.find('[data-comment-id="1"] .post-comments__reply-box').exists()).toBe(false)
    expect(replyButton(1).attributes('aria-expanded')).toBe('false')
    expect(wrapper.find('[data-comment-id="2"] .post-comments__reply-box').exists()).toBe(true)
    expect(textarea().element.value).toBe('')
    expect(document.activeElement).toBe(textarea().element)
  })

  it('[3] 「취소」를 누르면 닫히고 포커스가 그 「답글」 버튼으로 돌아간다. 요청은 없다', async () => {
    login()
    get.mockResolvedValue(pageBody([comment('첫 댓글', 1)], 1))
    await mountComments()
    await openReply(1)
    await typeText('쓰던 답글')

    await boxButton('취소').trigger('click')
    await flushPromises()

    expect(replyBox().exists()).toBe(false)
    expect(replyButton(1).attributes('aria-expanded')).toBe('false')
    expect(document.activeElement).toBe(replyButton(1).element)
    expect(post).not.toHaveBeenCalled()
    expect(get).toHaveBeenCalledTimes(1)
  })

  it('[4] 로그인하지 않고 「답글」을 누르면 /login?redirect=/posts/7로 보내고 상자는 열지 않는다', async () => {
    get.mockResolvedValue(pageBody([comment('첫 댓글', 1)], 1))
    await mountComments()

    await openReply(1)

    expect(router.currentRoute.value.path).toBe('/login')
    expect(router.currentRoute.value.query.redirect).toBe('/posts/7')
    expect(replyBox().exists()).toBe(false)
  })

  it('[5] 로그인을 되살리는 중이면 「답글」을 눌러도 아무 일도 없다', async () => {
    useAuthStore().isRestoring = true
    get.mockResolvedValue(pageBody([comment('첫 댓글', 1)], 1))
    await mountComments()

    await openReply(1)

    expect(router.currentRoute.value.path).toBe('/posts/7')
    expect(replyBox().exists()).toBe(false)
  })

  it('[6] 보내면 { content, parentId(숫자) }를 한 번 보내고, 보내는 동안 입력·「등록」·「취소」가 막힌다', async () => {
    login()
    get.mockResolvedValue(pageBody([comment('첫 댓글', 5)], 1))
    await mountComments()
    await openReply(5)
    const sending = deferred()
    post.mockReturnValue(sending.promise)
    await typeText('답글이에요')

    await boxButton('등록').trigger('click')
    await boxButton('등록').trigger('click')

    expect(post).toHaveBeenCalledTimes(1)
    expect(post).toHaveBeenCalledWith('/posts/7/comments', { content: '답글이에요', parentId: 5 })
    expect(textarea().attributes('disabled')).toBeDefined()
    expect(boxButton('등록').attributes('disabled')).toBeDefined()
    expect(boxButton('취소').attributes('disabled')).toBeDefined()
    sending.resolve(replyOf('답글이에요', 99, 5))
    await flushPromises()
  })

  it('[7] 성공하면 상자를 닫고 「답글」에 포커스하며, 목록을 그대로 둔 채 지금 쪽을 다시 불러 새 답글·「댓글 N」을 바꿔 끼우고 스크롤한다', async () => {
    login()
    get.mockResolvedValueOnce(pageBody([comment('1쪽 댓글', 30)], 41))
    await mountComments()
    get.mockResolvedValueOnce(pageBody([comment('첫 댓글', 1)], 41, 2, 41))
    await wrapper
      .findAll('.v-btn')
      .find((b) => b.text() === '2')
      .trigger('click')
    await flushPromises()
    scrollIntoView.mockReset() // 쪽을 바꿀 때의 머리 스크롤은 센 것에서 뺀다
    const reload = deferred()
    get.mockReturnValueOnce(reload.promise)
    post.mockResolvedValue(replyOf('답글이에요', 99, 1))
    await openReply(1)
    await typeText('답글이에요')

    await boxButton('등록').trigger('click')
    await flushPromises()

    expect(get).toHaveBeenLastCalledWith('/posts/7/comments', { params: { page: 2 } })
    expect(replyBox().exists()).toBe(false)
    expect(document.activeElement).toBe(replyButton(1).element)
    expect(wrapper.find('[role="status"]').exists()).toBe(false) // 자리표시를 켜지 않는다
    expect(wrapper.text()).toContain('첫 댓글')
    expect(wrapper.find('[aria-live="polite"]').text()).toBe('등록했습니다')

    reload.resolve(pageBody([comment('첫 댓글', 1, [replyOf('답글이에요', 99, 1)])], 41, 2, 42))
    await flushPromises()

    expect(wrapper.find('h3').text().replace(/\s+/g, '')).toBe('댓글42')
    const created = wrapper.find('[data-comment-id="1"] [data-comment-id="99"]')
    expect(created.text()).toContain('답글이에요')
    expect(scrollIntoView).toHaveBeenCalledTimes(1)
    expect(scrollIntoView).toHaveBeenCalledWith({ block: 'nearest' })
    expect(scrollIntoView.mock.contexts[0]).toBe(created.element)
    expect(document.activeElement).toBe(replyButton(1).element)
  })

  it.each([
    ['X', '답글을 등록하지 못했습니다', 500],
    ['COMMENT_NOT_FOUND', '이미 지워진 댓글입니다', 404],
  ])(
    '[8] 실패(%s)하면 상자 아래에 「%s」가 보이고 입력이 남는다',
    async (code, message, status) => {
      login()
      get.mockResolvedValue(pageBody([comment('첫 댓글', 1)], 1))
      await mountComments()
      await openReply(1)
      post.mockRejectedValue(new ApiError({ code, message: '개발자용', status }))
      await typeText('답글이에요')

      await boxButton('등록').trigger('click')
      await flushPromises()

      expect(replyBox().find('[role="alert"]').text()).toBe(message)
      expect(textarea().element.value).toBe('답글이에요')
      expect(textarea().attributes('disabled')).toBeUndefined()
      expect(get).toHaveBeenCalledTimes(1)
    },
  )

  it('[9] 404 POST_NOT_FOUND면 「이 글은 지워졌습니다」와 「목록으로」(/posts)가 보이고 입력이 남는다', async () => {
    login()
    get.mockResolvedValue(pageBody([comment('첫 댓글', 1)], 1))
    await mountComments()
    await openReply(1)
    post.mockRejectedValue(new ApiError({ code: 'POST_NOT_FOUND', message: '글', status: 404 }))
    await typeText('답글이에요')

    await boxButton('등록').trigger('click')
    await flushPromises()

    const alert = replyBox().find('[role="alert"]')
    expect(alert.text()).toContain('이 글은 지워졌습니다')
    const link = alert.find('a')
    expect(link.text()).toBe('목록으로')
    expect(link.attributes('href')).toBe('/posts')
    expect(textarea().element.value).toBe('답글이에요')
  })

  it('[10] 쪽을 바꾸면 열려 있던 상자가 닫히고 글자·오류를 버린다', async () => {
    login()
    get.mockResolvedValue(pageBody([comment('첫 댓글', 1)], 41))
    await mountComments()
    await openReply(1)
    await typeText('쓰던 답글')

    await wrapper
      .findAll('.v-btn')
      .find((b) => b.text() === '2')
      .trigger('click')
    await flushPromises()

    expect(replyBox().exists()).toBe(false)
    expect(replyButton(1).attributes('aria-expanded')).toBe('false')
    await openReply(1)
    expect(textarea().element.value).toBe('')
  })

  it('[11] 로그아웃하면 상자가 닫히고 글자·오류를 버린다', async () => {
    login()
    get.mockResolvedValue(pageBody([comment('첫 댓글', 1)], 1))
    await mountComments()
    await openReply(1)
    post.mockRejectedValue(new ApiError({ code: 'X', message: '개발자용', status: 500 }))
    await typeText('쓰던 답글')
    await boxButton('등록').trigger('click')
    await flushPromises()
    expect(replyBox().find('[role="alert"]').exists()).toBe(true)

    useAuthStore().clear()
    await flushPromises()

    expect(replyBox().exists()).toBe(false)

    login()
    await openReply(1)
    expect(textarea().element.value).toBe('')
    expect(replyBox().find('[role="alert"]').exists()).toBe(false)
  })
})
