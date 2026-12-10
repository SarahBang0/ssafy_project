// FR-BOARD-02.7 (디자인 시안 v2): 커뮤니티 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import http from '@/api/http'
import ApiError from '@/api/ApiError'
import PostComments from '@/components/posts/PostComments.vue'

// FR-BOARD-04.9 댓글 쪽 줄. http 모듈만 목이라 api/comments.js·ListPagination을 함께 거친다.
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

function pageBody(items, totalCount, page = 1) {
  return { items, page, size: 20, totalCount, commentCount: totalCount }
}

const compact = (text) => text.replace(/\s+/g, '')

let wrapper
const mountComments = (postId = 7) => {
  wrapper = mount(PostComments, { props: { postId } })
  return flushPromises()
}
const button = (label) => wrapper.findAll('.v-btn').filter((b) => b.text() === label)
const clickPage = async (n) => {
  await button(String(n))[0].trigger('click')
}

describe('FR-BOARD-04.9 댓글 쪽 줄', () => {
  const scrollIntoView = vi.fn()

  beforeEach(() => {
    get.mockReset()
    scrollIntoView.mockReset()
    Element.prototype.scrollIntoView = scrollIntoView // jsdom에는 없다
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    delete Element.prototype.scrollIntoView
  })

  it.each([
    [21, true],
    [20, false],
  ])('[1] totalCount가 %i이면 쪽 줄이 있다: %s', async (totalCount, visible) => {
    get.mockResolvedValue(pageBody([comment('첫 댓글')], totalCount))

    await mountComments()

    expect(wrapper.find('.list-pagination').exists()).toBe(visible)
  })

  it('[2] 「2」를 누르면 page 2로 부르고 그 쪽 댓글을 그리며 머리로 스크롤한다', async () => {
    get.mockResolvedValueOnce(pageBody([comment('1쪽 댓글')], 41))
    await mountComments()
    get.mockResolvedValueOnce(pageBody([comment('2쪽 댓글', 21)], 41, 2))

    await clickPage(2)
    await flushPromises()

    expect(get).toHaveBeenLastCalledWith('/posts/7/comments', { params: { page: 2 } })
    expect(wrapper.text()).toContain('2쪽 댓글')
    expect(wrapper.text()).not.toContain('1쪽 댓글')
    expect(scrollIntoView).toHaveBeenCalledWith({ block: 'start' })
    expect(scrollIntoView.mock.contexts[0]).toBe(wrapper.find('h3').element)
  })

  it('[3] 쪽을 부르는 동안 자리 표시가 보이고 머리·쪽 줄은 남으며, 2쪽 응답이 늦게 와도 3쪽만 그린다', async () => {
    get.mockResolvedValueOnce(pageBody([comment('1쪽 댓글')], 60))
    await mountComments()
    const second = deferred()
    const third = deferred()
    get.mockReturnValueOnce(second.promise).mockReturnValueOnce(third.promise)

    await clickPage(2)
    const active = wrapper.findAll('.list-pagination [aria-current="page"]')
    expect(active.map((b) => b.text())).toEqual(['2'])
    expect(wrapper.find('[role="status"]').text()).toContain('불러오는 중')
    expect(wrapper.find('h3').exists()).toBe(true)
    expect(wrapper.find('.list-pagination').exists()).toBe(true)
    expect(wrapper.text()).not.toContain('1쪽 댓글')

    await clickPage(3)
    third.resolve(pageBody([comment('3쪽 댓글', 41)], 60, 3))
    await flushPromises()
    second.resolve(pageBody([comment('2쪽 댓글', 21)], 60, 2))
    await flushPromises()

    expect(wrapper.text()).toContain('3쪽 댓글')
    expect(wrapper.text()).not.toContain('2쪽 댓글')
    expect(wrapper.find('[role="status"]').exists()).toBe(false)
  })

  it('[4] 2쪽이 실패하면 안내가 보이고, 「다시 시도」는 page 2로 다시 부른다', async () => {
    get.mockResolvedValueOnce(pageBody([comment('1쪽 댓글')], 41))
    await mountComments()
    get.mockRejectedValueOnce(new ApiError({ code: 'X', message: '개발자용', status: 500 }))

    await clickPage(2)
    await flushPromises()

    expect(wrapper.find('[role="alert"]').text()).toBe('댓글을 불러오지 못했습니다')
    expect(wrapper.find('h3').exists()).toBe(false)
    get.mockResolvedValueOnce(pageBody([comment('2쪽 댓글', 21)], 41, 2))
    await button('다시 시도')[0].trigger('click')
    await flushPromises()

    expect(get).toHaveBeenLastCalledWith('/posts/7/comments', { params: { page: 2 } })
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    expect(wrapper.text()).toContain('2쪽 댓글')
  })

  it('[5] 받은 쪽이 비면 마지막 쪽을 저절로 부르고, 그 쪽도 비었으면 더 부르지 않고 빈 안내를 보인다', async () => {
    get.mockResolvedValueOnce(pageBody([comment('1쪽 댓글')], 60))
    await mountComments()
    get.mockResolvedValueOnce(pageBody([], 40, 3))
    get.mockResolvedValueOnce(pageBody([comment('2쪽 댓글', 21)], 40, 2))

    await clickPage(3)
    await flushPromises()

    expect(get).toHaveBeenCalledTimes(3)
    expect(get).toHaveBeenLastCalledWith('/posts/7/comments', { params: { page: 2 } })
    expect(wrapper.text()).toContain('2쪽 댓글')

    wrapper.unmount()
    get.mockReset()
    get.mockResolvedValueOnce(pageBody([comment('1쪽 댓글')], 60))
    await mountComments()
    get.mockResolvedValueOnce(pageBody([], 40, 3))
    get.mockResolvedValueOnce(pageBody([], 40, 2))

    await clickPage(3)
    await flushPromises()

    expect(get).toHaveBeenCalledTimes(3)
    expect(wrapper.text()).toContain('아직 댓글이 없습니다')
    expect(compact(wrapper.find('h3').text())).toBe('댓글40')
  })

  it('[6] 2쪽을 보다 글 번호가 8로 바뀌면 page 없이 1쪽부터 부른다', async () => {
    get.mockResolvedValueOnce(pageBody([comment('1쪽 댓글')], 41))
    await mountComments()
    get.mockResolvedValueOnce(pageBody([comment('2쪽 댓글', 21)], 41, 2))
    await clickPage(2)
    await flushPromises()
    get.mockResolvedValueOnce(pageBody([comment('8번 글 댓글')], 3))

    await wrapper.setProps({ postId: 8 })
    await flushPromises()

    expect(get).toHaveBeenLastCalledWith('/posts/8/comments')
    expect(wrapper.text()).toContain('8번 글 댓글')
  })

  // jsdom은 높이가 0이라 getBoundingClientRect를 모의해 앞 목록 높이를 준다.
  it('[7] 쪽을 부르는 동안 자리 표시가 앞 목록 높이를 지키고(두 번째에도 처음 값), 응답 뒤에는 푼다', async () => {
    get.mockResolvedValueOnce(pageBody([comment('1쪽 댓글')], 60))
    await mountComments()
    wrapper.find('ul.post-comments__list').element.getBoundingClientRect = () => ({ height: 480 })
    const second = deferred()
    const third = deferred()
    get.mockReturnValueOnce(second.promise).mockReturnValueOnce(third.promise)

    await clickPage(2)
    expect(wrapper.find('div.post-comments__list').element.style.minHeight).toBe('480px')

    await clickPage(3)
    expect(wrapper.find('div.post-comments__list').element.style.minHeight).toBe('480px')

    third.resolve(pageBody([comment('3쪽 댓글', 41)], 60, 3))
    await flushPromises()

    expect(wrapper.find('div.post-comments__list').exists()).toBe(false)
    expect(wrapper.find('ul.post-comments__list').element.style.minHeight).toBe('')
  })
})
