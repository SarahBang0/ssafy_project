// FR-BOARD-02.7 (디자인 시안 v2): 커뮤니티 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import ApiError from '@/api/ApiError'
import itemSource from '@/components/posts/PostCommentItem.vue?raw'
import PostComments from '@/components/posts/PostComments.vue'
import PostDetailView from '@/views/posts/PostDetailView.vue'

// FR-BOARD-04.8 댓글 구역 보기 (1쪽). http 모듈만 목이라 api/comments.js와 부품을 함께 거친다.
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
const T2 = '2026-12-04T11:30:00+09:00'

function comment(overrides = {}) {
  return {
    commentId: 1,
    parentId: null,
    content: '실적증명은 홈택스에서 떼면 돼요.',
    author: { companyId: 3, companyName: '(주)한빛소프트', withdrawn: false },
    mine: false,
    deleted: false,
    createdAt: T1,
    updatedAt: T1,
    replies: [],
    ...overrides,
  }
}

function reply(overrides = {}) {
  const { replies, ...rest } = comment({ commentId: 2, parentId: 1, ...overrides })
  void replies
  return rest
}

function deletedSlot(overrides = {}) {
  return comment({
    content: null,
    author: null,
    createdAt: null,
    updatedAt: null,
    deleted: true,
    ...overrides,
  })
}

function body(items, commentCount = items.length) {
  return { items, page: 1, size: 20, totalCount: items.length, commentCount }
}

const compact = (text) => text.replace(/\s+/g, '')

let wrapper
const mountComments = (postId = 7) => {
  wrapper = mount(PostComments, { props: { postId } })
  return flushPromises()
}
const button = (label) => wrapper.findAll('.v-btn').filter((b) => b.text() === label)

describe('FR-BOARD-04.8 댓글 구역 보기', () => {
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  it('[1] 로그인 없이 GET /posts/7/comments를 page 없이 한 번 부르고, 머리 「댓글 N」은 commentCount다', async () => {
    get.mockResolvedValue(body([comment()], 4))

    await mountComments()

    expect(get).toHaveBeenCalledTimes(1)
    expect(get).toHaveBeenCalledWith('/posts/7/comments')
    expect(compact(wrapper.find('h3').text())).toBe('댓글4')
  })

  it('[2] 댓글 한 줄: 회사명·시각(time)·본문 링크·「답글」, 고쳤으면 「수정됨」, 탈퇴한 회원은 이름 자리 글자', async () => {
    get.mockResolvedValue(
      body([
        comment({
          content: '자세히는 https://example.com/a 를 보세요 javascript:alert(1)',
          updatedAt: T2,
        }),
        comment({
          commentId: 9,
          author: { companyId: null, companyName: null, withdrawn: true },
        }),
      ]),
    )

    await mountComments()

    const [first, second] = wrapper.findAll('li')
    expect(first.text()).toContain('(주)한빛소프트')
    const time = first.find('time')
    expect(time.attributes('datetime')).toBe(T1)
    expect(time.text()).toBe('2026.12.04 10:00')
    expect(first.text()).toContain('수정됨')
    const links = first.findAll('.post-comment-item__content a')
    expect(links).toHaveLength(1)
    expect(links[0].attributes()).toMatchObject({
      href: 'https://example.com/a',
      target: '_blank',
      rel: 'noopener noreferrer',
    })
    expect(first.find('.post-comment-item__content').text()).toContain('javascript:alert(1)')
    expect(button('답글')).toHaveLength(2)
    expect(second.text()).toContain('탈퇴한 회원')
    expect(second.text()).not.toContain('수정됨')
  })

  // FR-BOARD-04.15 (1.5차 E1): 댓글 · 답글의 회사명은 글쓴이와 같은 회사 화면 링크(CompanyLink), 탈퇴한 회원은 글자만
  it('[E1] 댓글 · 답글의 회사명은 /companies/{companyId} 링크이고, 탈퇴한 회원은 링크 없이 글자만이다', async () => {
    get.mockResolvedValue(
      body([
        comment({
          replies: [
            reply({ author: { companyId: 8, companyName: '떡잎소프트', withdrawn: false } }),
          ],
        }),
        comment({ commentId: 9, author: { companyId: null, companyName: null, withdrawn: true } }),
        deletedSlot({ commentId: 11, replies: [] }),
      ]),
    )
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/:pathMatch(.*)*', component: { template: '<div />' } }],
    })
    wrapper = mount(PostComments, { props: { postId: 7 }, global: { plugins: [router] } })
    await flushPromises()

    const authors = wrapper.findAll('.post-comment-item__author')
    expect(authors).toHaveLength(3)
    expect(authors[0].find('a').attributes('href')).toBe('/companies/3')
    expect(authors[0].text()).toBe('(주)한빛소프트')
    expect(authors[1].find('a').attributes('href')).toBe('/companies/8')
    expect(authors[1].text()).toBe('떡잎소프트')
    expect(authors[2].find('a').exists()).toBe(false)
    expect(authors[2].text()).toBe('탈퇴한 회원')
    // 삭제된 자리(author null)는 회사명 자리 없이 한 줄이다
    const slot = wrapper.findAll('li').at(-1)
    expect(slot.text()).toBe('삭제된 댓글입니다')
    expect(slot.find('a').exists()).toBe(false)
  })

  it('[3] 답글은 「ㄴ」(흰 바탕, FR-BOARD-01.14 C3)에 「답글」이 없고, 삭제된 자리는 한 줄만이며 그 아래 답글은 그대로다', async () => {
    get.mockResolvedValue(
      body(
        [
          comment({ replies: [reply({ content: '감사합니다' })] }),
          deletedSlot({
            commentId: 5,
            replies: [reply({ commentId: 6, parentId: 5, content: '남은 답글' })],
          }),
        ],
        3,
      ),
    )

    await mountComments()

    const [top, child, deleted, orphan] = wrapper.findAll('.post-comment-item')
    expect(wrapper.findAll('.post-comment-item')).toHaveLength(4)
    // FR-BOARD-02.7: 답글은 post-comment-item--reply 클래스로 그려 그 클래스를 본다 (FR-BOARD-01.14 C3: 회색 바탕은 없앴다)
    expect(top.classes()).not.toContain('post-comment-item--reply')
    expect(child.classes()).toContain('post-comment-item--reply')
    expect(child.text()).toContain('ㄴ')
    expect(child.text()).toContain('감사합니다')
    expect(child.findAll('.v-btn')).toHaveLength(0)
    expect(deleted.text()).toBe('삭제된 댓글입니다')
    expect(deleted.find('time').exists()).toBe(false)
    expect(deleted.findAll('.v-btn')).toHaveLength(0)
    expect(orphan.text()).toContain('남은 답글')
    expect(button('답글')).toHaveLength(1)
  })

  it('[4] 「수정」·「삭제」는 mine인 댓글·답글에만 보인다', async () => {
    get.mockResolvedValue(
      body([
        comment({ mine: true, replies: [reply({ mine: true }), reply({ commentId: 3 })] }),
        comment({ commentId: 4 }),
        deletedSlot({ commentId: 5 }),
      ]),
    )

    await mountComments()

    expect(button('수정')).toHaveLength(2)
    expect(button('삭제')).toHaveLength(2)
    const rows = wrapper.findAll('.post-comment-item')
    expect(rows[3].findAll('.v-btn').map((b) => b.text())).toEqual(['답글'])
    expect(rows[4].findAll('.v-btn')).toHaveLength(0)
  })

  it('[5] 댓글이 없으면 「댓글 0」과 「아직 댓글이 없습니다」가 보인다', async () => {
    get.mockResolvedValue(body([], 0))

    await mountComments()

    expect(compact(wrapper.find('h3').text())).toBe('댓글0')
    expect(wrapper.text()).toContain('아직 댓글이 없습니다')
  })

  it('[6] 기다리는 동안 role="status" 자리 표시가 보이고 목록은 없다', async () => {
    get.mockReturnValue(deferred().promise)

    await mountComments()

    expect(wrapper.find('[role="status"]').text()).toContain('불러오는 중')
    expect(wrapper.find('h3').exists()).toBe(false)
  })

  it('[7] 실패하면 role="alert" 안내와 「다시 시도」가 보이고, 다시 부르는 동안 막혔다가 성공하면 목록이 된다', async () => {
    get.mockRejectedValueOnce(new ApiError({ code: 'X', message: '개발자용', status: 500 }))
    await mountComments()

    expect(wrapper.find('[role="alert"]').text()).toBe('댓글을 불러오지 못했습니다')
    const retry = deferred()
    get.mockReturnValueOnce(retry.promise)
    await button('다시 시도')[0].trigger('click')
    expect(button('다시 시도')[0].attributes('disabled')).toBeDefined()

    retry.resolve(body([comment({ content: '다시 받은 댓글' })], 1))
    await flushPromises()
    expect(get).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    expect(wrapper.text()).toContain('다시 받은 댓글')
  })

  it('[8] 글 번호가 바뀌면 앞 글의 늦은 응답은 버린다', async () => {
    const first = deferred()
    const second = deferred()
    get.mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise)
    await mountComments(7)

    await wrapper.setProps({ postId: 8 })
    second.resolve(body([comment({ content: '8번 글 댓글' })], 1))
    await flushPromises()
    first.resolve(body([comment({ content: '7번 글 댓글' })], 1))
    await flushPromises()

    expect(get).toHaveBeenNthCalledWith(2, '/posts/8/comments')
    expect(wrapper.text()).toContain('8번 글 댓글')
    expect(wrapper.text()).not.toContain('7번 글 댓글')
  })

  describe('글 보기 화면 안에서', () => {
    let view

    async function mountView(postResult) {
      get.mockImplementation((url) =>
        url === '/posts/7' ? postResult() : Promise.resolve(body([comment()], 1)),
      )
      const router = createRouter({
        history: createMemoryHistory(),
        routes: [
          { path: '/posts', name: 'posts', component: { template: '<p>목록</p>' } },
          { path: '/posts/:postId(\\d+)', name: 'post-detail', component: PostDetailView },
        ],
      })
      await router.push('/posts/7')
      view = mount(RouterView, { global: { plugins: [router] } })
      await flushPromises()
    }

    afterEach(() => {
      view?.unmount()
      view = undefined
    })

    it('[9] 글이 보이면 댓글을 부르고, 글이 없는 화면(404)에는 댓글 구역이 없다', async () => {
      await mountView(() =>
        Promise.resolve({
          postId: 7,
          category: 'QUESTION',
          title: '제목',
          content: '본문',
          author: { companyId: 3, companyName: '(주)한빛소프트', withdrawn: false },
          mine: false,
          createdAt: T1,
          updatedAt: T1,
        }),
      )
      expect(get).toHaveBeenCalledWith('/posts/7/comments')
      expect(compact(view.find('article h3').text())).toBe('댓글1')
      view.unmount()

      get.mockReset()
      await mountView(() =>
        Promise.reject(new ApiError({ code: 'POST_NOT_FOUND', message: '', status: 404 })),
      )
      expect(view.text()).toContain('글을 찾을 수 없습니다')
      expect(view.find('h3').exists()).toBe(false)
      expect(get).not.toHaveBeenCalledWith('/posts/7/comments')
    })
  })

  // FR-BOARD-01.14 C3: 답글은 흰 바탕이고 앞의 「ㄴ」은 장식이라 읽지 않는다 (테스트 환경은 scoped CSS를 적용하지 않아 소스의 규칙으로 본다)
  it('[01.14 C3] 답글 앞 「ㄴ」은 화면 읽기에서 숨기고, 답글 줄에는 회색 바탕 규칙이 없다', async () => {
    get.mockResolvedValue(body([comment({ replies: [reply({ content: '감사합니다' })] })], 2))

    await mountComments()

    const arrow = wrapper.get('.post-comment-item--reply .post-comment-item__arrow')
    expect(arrow.text()).toBe('ㄴ')
    expect(arrow.attributes('aria-hidden')).toBe('true')
    expect(itemSource).not.toMatch(/\.post-comment-item--reply\s*\{[^}]*background/)
  })
})
