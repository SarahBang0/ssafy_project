// FR-BOARD-02.7 (디자인 시안 v2): 커뮤니티 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import ApiError from '@/api/ApiError'
import PostComments from '@/components/posts/PostComments.vue'
import { useAuthStore } from '@/stores/auth'

// FR-BOARD-04.13 내 댓글 지우기
vi.mock('@/api/http', () => ({
  default: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
}))

const get = vi.mocked(http.get)
const del = vi.mocked(http.delete)

const T1 = '2026-12-04T10:00:00+09:00'

function comment(content, commentId, replies = []) {
  return {
    commentId,
    parentId: null,
    content,
    author: { companyId: 3, companyName: '(주)한빛소프트', withdrawn: false },
    mine: true,
    deleted: false,
    createdAt: T1,
    updatedAt: T1,
    replies,
  }
}
const pageBody = (items, totalCount = items.length) => ({
  items,
  page: 1,
  size: 20,
  totalCount,
  commentCount: totalCount,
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

const body = () => new DOMWrapper(document.body)
const dialog = () => body().find('[role="dialog"]')
const dialogButton = (label) =>
  dialog()
    .findAll('.v-btn')
    .find((b) => b.text() === label)
const deleteButton = (id) =>
  wrapper.find(`[data-comment-id="${id}"] .post-comment-item__delete-button`)
const openDelete = async (id) => {
  await deleteButton(id).trigger('click')
  await flushPromises()
}
const confirm = async () => {
  await dialogButton('삭제').trigger('click')
  await flushPromises()
}

describe('FR-BOARD-04.13 내 댓글 지우기', () => {
  beforeEach(() => {
    get.mockReset()
    del.mockReset()
    // jsdom에는 visualViewport가 없다. v-dialog가 열릴 때 쓰므로 빈 구현으로 채운다 (ConfirmDialog.spec.js와 같다).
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
    wrapper = undefined
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  it.each([
    ['없으면', [], false],
    ['있으면', [{ ...comment('답글', 11), parentId: 1 }], true],
  ])('[1] 답글이 %s 확인 창의 덧붙임 문구가 달라진다', async (_label, replies, appended) => {
    get.mockResolvedValue(pageBody([comment('내 댓글', 1, replies)]))
    await mountComments()
    await openDelete(1)

    expect(dialog().text()).toContain('댓글을 지우시겠습니까? 지우면 되돌릴 수 없습니다.')
    expect(dialog().text().includes('답글이 있어서 「삭제된 댓글입니다」로 남습니다')).toBe(
      appended,
    )
    expect(del).not.toHaveBeenCalled()
  })

  it('[2·3] 확인하면 DELETE를 한 번 보내고 지금 쪽을 다시 불러온다', async () => {
    get.mockResolvedValueOnce(pageBody([comment('내 댓글', 1)]))
    get.mockResolvedValueOnce(pageBody([]))
    del.mockResolvedValue(null)
    await mountComments()
    await openDelete(1)
    await confirm()

    expect(del).toHaveBeenCalledTimes(1)
    expect(del).toHaveBeenCalledWith('/comments/1')
    expect(get).toHaveBeenCalledTimes(2)
    expect(wrapper.text()).toContain('아직 댓글이 없습니다')
  })

  it('[5] 실패하면 창을 연 채 창 안에 문구를 보이고 댓글은 그대로다', async () => {
    get.mockResolvedValue(pageBody([comment('내 댓글', 1)]))
    del.mockRejectedValue(new ApiError({ code: 'UNKNOWN_ERROR', message: 'x', status: 500 }))
    await mountComments()
    await openDelete(1)
    await confirm()

    expect(dialog().text()).toContain('댓글을 지우지 못했습니다')
    expect(wrapper.text()).toContain('내 댓글')
  })

  it.each([
    ['목록을 다시 받으면', pageBody([]), '이미 지워진 댓글입니다'],
    ['글까지 지워졌으면', 'POST_NOT_FOUND', '이 글은 지워졌습니다'],
  ])('[6] 404 COMMENT_NOT_FOUND 뒤 %s 그 안내를 보인다', async (_label, second, text) => {
    get.mockResolvedValueOnce(pageBody([comment('내 댓글', 1)]))
    if (second === 'POST_NOT_FOUND') {
      get.mockRejectedValueOnce(new ApiError({ code: second, message: 'x', status: 404 }))
    } else get.mockResolvedValueOnce(second)
    del.mockRejectedValue(new ApiError({ code: 'COMMENT_NOT_FOUND', message: 'x', status: 404 }))
    await mountComments()
    await openDelete(1)
    await confirm()

    expect(wrapper.text()).toContain(text)
  })

  it('[버그] 답글 목록에는 글머리 기호를 없애는 클래스가 붙는다', async () => {
    get.mockResolvedValue(pageBody([comment('댓글', 1, [{ ...comment('답글', 11), parentId: 1 }])]))
    await mountComments()

    expect(wrapper.find('[data-comment-id="1"] ul').classes()).toContain('post-comments__replies')
  })
})
