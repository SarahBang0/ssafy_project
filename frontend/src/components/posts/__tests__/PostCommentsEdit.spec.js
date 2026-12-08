// FR-BOARD-02.7 (디자인 시안 v2): 커뮤니티 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import ApiError from '@/api/ApiError'
import PostComments from '@/components/posts/PostComments.vue'
import { useAuthStore } from '@/stores/auth'

// FR-BOARD-04.12 내 댓글 고치기
vi.mock('@/api/http', () => ({
  default: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
}))

const get = vi.mocked(http.get)
const put = vi.mocked(http.put)

const T1 = '2026-12-04T10:00:00+09:00'
const T2 = '2026-12-04T11:00:00+09:00'

function comment(content, commentId, over = {}) {
  return {
    commentId,
    parentId: null,
    content,
    author: { companyId: 3, companyName: '(주)한빛소프트', withdrawn: false },
    mine: true,
    deleted: false,
    createdAt: T1,
    updatedAt: T1,
    replies: [],
    ...over,
  }
}
const pageBody = (items) => ({
  items,
  page: 1,
  size: 20,
  totalCount: items.length,
  commentCount: items.length,
})

let wrapper
async function mountComments() {
  useAuthStore().setLogin({ accessToken: 'x', member: { memberId: 1 } })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', component: { template: '<div />' } },
      { path: '/posts/:postId', component: { template: '<div />' } },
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

const row = (id) => wrapper.find(`[data-comment-id="${id}"]`)
const editButton = (id) => row(id).find('.post-comment-item__edit-button')
const textarea = () => wrapper.find('textarea[aria-label="댓글 고치기"]')
const button = (id, label) =>
  row(id)
    .findAll('.v-btn')
    .find((b) => b.text() === label)
const openEdit = async (id) => {
  await editButton(id).trigger('click')
  await flushPromises()
}

describe('FR-BOARD-04.12 내 댓글 고치기', () => {
  beforeEach(() => {
    get.mockReset()
    put.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  it('[1] 「수정」을 누르면 본문 자리에 지금 본문이 든 입력이 열리고 커서가 글 끝에 있다', async () => {
    get.mockResolvedValue(pageBody([comment('처음 본문', 1)]))
    await mountComments()
    await openEdit(1)

    const el = textarea().element
    expect(el.value).toBe('처음 본문')
    expect(document.activeElement).toBe(el)
    expect(el.selectionStart).toBe('처음 본문'.length)
    expect(row(1).find('.post-comment-item__content').exists()).toBe(false)
  })

  it('[2] 본문이 그대로면 「저장」이 막히고, 「취소」·Esc는 요청 없이 닫고 「수정」으로 포커스를 돌린다', async () => {
    get.mockResolvedValue(pageBody([comment('처음 본문', 1)]))
    await mountComments()
    await openEdit(1)
    expect(button(1, '저장').attributes('disabled')).toBeDefined()

    await button(1, '취소').trigger('click')
    await flushPromises()
    expect(textarea().exists()).toBe(false)
    expect(document.activeElement).toBe(editButton(1).element)

    await openEdit(1)
    await textarea().trigger('keydown', { key: 'Escape' })
    await flushPromises()
    expect(textarea().exists()).toBe(false)
    expect(put).not.toHaveBeenCalled()
  })

  it('[3] 「저장」은 PUT /comments/{id}에 { content }를 보내고 새 본문과 「수정됨」이 보인다', async () => {
    get.mockResolvedValue(pageBody([comment('처음 본문', 1)]))
    put.mockResolvedValue(comment('고친 본문', 1, { updatedAt: T2 }))
    await mountComments()
    await openEdit(1)
    await textarea().setValue('고친 본문')
    await button(1, '저장').trigger('click')
    await flushPromises()

    expect(put).toHaveBeenCalledWith('/comments/1', { content: '고친 본문' })
    expect(row(1).text()).toContain('고친 본문')
    expect(row(1).text()).toContain('수정됨')
    expect(textarea().exists()).toBe(false)
  })

  it('[4] 실패하면 안내를 보이고 입력과 열린 상태가 남는다', async () => {
    get.mockResolvedValue(pageBody([comment('처음 본문', 1)]))
    put.mockRejectedValue(new ApiError({ code: 'UNKNOWN_ERROR', message: 'x', status: 500 }))
    await mountComments()
    await openEdit(1)
    await textarea().setValue('고친 본문')
    await button(1, '저장').trigger('click')
    await flushPromises()

    expect(row(1).text()).toContain('댓글을 고치지 못했습니다')
    expect(textarea().element.value).toBe('고친 본문')
  })

  it('[5] 404 COMMENT_NOT_FOUND면 목록을 다시 불러 「이미 지워진 댓글입니다」를 보인다', async () => {
    get.mockResolvedValueOnce(pageBody([comment('처음 본문', 1)]))
    get.mockResolvedValueOnce(pageBody([]))
    put.mockRejectedValue(new ApiError({ code: 'COMMENT_NOT_FOUND', message: 'x', status: 404 }))
    await mountComments()
    await openEdit(1)
    await textarea().setValue('고친 본문')
    await button(1, '저장').trigger('click')
    await flushPromises()

    expect(get).toHaveBeenCalledTimes(2)
    expect(wrapper.text()).toContain('이미 지워진 댓글입니다')
    expect(row(1).exists()).toBe(false)
  })

  it('[5] 다시 부른 목록이 404 POST_NOT_FOUND면 입력을 남기고 「이 글은 지워졌습니다」를 보인다', async () => {
    get.mockResolvedValueOnce(pageBody([comment('처음 본문', 1)]))
    get.mockRejectedValueOnce(new ApiError({ code: 'POST_NOT_FOUND', message: 'x', status: 404 }))
    put.mockRejectedValue(new ApiError({ code: 'COMMENT_NOT_FOUND', message: 'x', status: 404 }))
    await mountComments()
    await openEdit(1)
    await textarea().setValue('고친 본문')
    await button(1, '저장').trigger('click')
    await flushPromises()

    expect(row(1).text()).toContain('이 글은 지워졌습니다')
    expect(textarea().element.value).toBe('고친 본문')
  })

  it('[정한 것 3] 다른 댓글의 「수정」을 열면 앞의 입력은 버리고 닫힌다', async () => {
    get.mockResolvedValue(pageBody([comment('첫째', 1), comment('둘째', 2)]))
    await mountComments()
    await openEdit(1)
    await textarea().setValue('첫째 고치는 중')
    await openEdit(2)

    expect(wrapper.findAll('textarea[aria-label="댓글 고치기"]')).toHaveLength(1)
    expect(textarea().element.value).toBe('둘째')
    expect(row(1).text()).toContain('첫째')
  })
})
