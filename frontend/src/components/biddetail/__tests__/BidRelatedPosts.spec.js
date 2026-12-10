import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getBidPosts } from '@/api/bids'
import BidRelatedPosts from '@/components/biddetail/BidRelatedPosts.vue'

// FR-BID-04.2 공고 상세 「해당 공고 관련 게시물」 (BID.md FR-BID-04.2 수용 기준 1 · 2 · 프론트 정한 것 2026-12-09).
// 응답은 서버 FR-BID-04.1과 같은 07 「글 목록」 한 줄 모양(BID.md FR-BID-04 정한 것 1번)의 가짜 값이다.
vi.mock('@/api/bids')

const NOW = new Date('2026-12-09T12:00:00+09:00')

const row = (postId, extra = {}) => ({
  postId,
  category: 'QUESTION',
  title: `글 ${postId}`,
  author: { companyId: postId, companyName: `회사${postId}`, withdrawn: false },
  createdAt: '2026-12-08T10:00:00+09:00',
  commentCount: 0,
  ...extra,
})
const page = (items, totalCount = items.length) => ({ items, page: 1, size: 5, totalCount })

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

let wrapper
let router

async function mountSection(bidNo = 'R26BK01774700') {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:pathMatch(.*)*', component: { template: '<p />' } }],
  })
  wrapper = mount(BidRelatedPosts, { props: { bidNo }, global: { plugins: [router] } })
  await flushPromises()
}

const rows = () => wrapper.findAll('.bid-posts__row')
const heading = () => wrapper.get('h2').text().replace(/\s+/g, ' ').trim()

describe('FR-BID-04.2 BidRelatedPosts', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(NOW)
    vi.mocked(getBidPosts).mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    vi.useRealTimers()
  })

  // FR-BID-03.19 2번(배포 검수 52): 제목 옆 개수 숫자를 없애 두 검사의 제목 기대값에서 숫자를 뺐다
  it('getBidPosts(공고번호, size 5)를 한 번 부르고 제목 옆에 숫자는 없다', async () => {
    vi.mocked(getBidPosts).mockResolvedValue(page([row(1), row(2)], 12))
    await mountSection()
    expect(getBidPosts).toHaveBeenCalledTimes(1)
    expect(getBidPosts).toHaveBeenCalledWith('R26BK01774700', { size: 5 })
    expect(heading()).toBe('해당 공고 관련 게시물')
    expect(rows()).toHaveLength(2)
  })

  it('한 줄: 분류 칩 · 제목 · 댓글 수, 오른쪽 「회사명 · 상대 날짜」, 줄 전체가 /posts/<postId> 링크', async () => {
    vi.mocked(getBidPosts).mockResolvedValue(
      page([row(7, { category: 'INFO', title: '예산이 10% 늘었습니다', commentCount: 3 })]),
    )
    await mountSection()
    const link = rows()[0]
    expect(link.element.tagName).toBe('A')
    expect(link.attributes('href')).toBe('/posts/7')
    expect(link.get('.ui-chip').text()).toBe('[정보 공유]')
    expect(link.get('.bid-posts__title').text()).toBe('예산이 10% 늘었습니다')
    expect(link.get('[data-testid="bid-post-comment-count"]').text()).toBe('댓글 [3]')
    expect(link.get('.bid-posts__meta').text().replace(/\s+/g, ' ')).toBe('회사7 · 어제')
    expect(link.get('time').attributes('datetime')).toBe('2026-12-08T10:00:00+09:00')
    expect(link.get('time').attributes('title')).toBe('2026.12.08 10:00')
  })

  it('댓글 수가 0이면 숨긴다', async () => {
    vi.mocked(getBidPosts).mockResolvedValue(page([row(1, { commentCount: 0 })]))
    await mountSection()
    expect(wrapper.find('[data-testid="bid-post-comment-count"]').exists()).toBe(false)
  })

  it('탈퇴한 회원의 글은 「탈퇴한 회원」이다 (게시판 목록과 같은 코드)', async () => {
    vi.mocked(getBidPosts).mockResolvedValue(
      page([row(1, { author: { companyId: null, companyName: null, withdrawn: true } })]),
    )
    await mountSection()
    expect(rows()[0].get('.bid-posts__meta').text()).toContain('탈퇴한 회원')
  })

  it('모르는 분류 값이면 칩이 없다', async () => {
    vi.mocked(getBidPosts).mockResolvedValue(page([row(1, { category: 'BID_TALK' })]))
    await mountSection()
    expect(rows()[0].find('.ui-chip').exists()).toBe(false)
  })

  it('글이 없으면 「아직 관련 게시물이 없습니다」이고 제목에 숫자는 없다', async () => {
    vi.mocked(getBidPosts).mockResolvedValue(page([], 0))
    await mountSection()
    expect(wrapper.text()).toContain('아직 관련 게시물이 없습니다')
    expect(heading()).toBe('해당 공고 관련 게시물')
    expect(rows()).toHaveLength(0)
  })

  it('불러오는 중에는 건수 없이 「불러오는 중입니다」', async () => {
    vi.mocked(getBidPosts).mockReturnValue(new Promise(() => {}))
    await mountSection()
    expect(wrapper.get('[role="status"]').text()).toBe('불러오는 중입니다')
    expect(heading()).toBe('해당 공고 관련 게시물')
  })

  it('실패하면 문구와 「다시 시도」, 누르면 다시 불러 목록을 보인다', async () => {
    vi.mocked(getBidPosts)
      .mockRejectedValueOnce(new Error('네트워크'))
      .mockResolvedValueOnce(page([row(1)]))
    await mountSection()
    expect(wrapper.get('[role="alert"]').text()).toBe('관련 게시물을 불러오지 못했습니다')

    await wrapper.get('.v-btn').trigger('click')
    await flushPromises()
    expect(getBidPosts).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    expect(rows()).toHaveLength(1)
  })

  it('loaded로 전체 건수를 올리고, 불러오는 중 · 실패면 null이다', async () => {
    vi.mocked(getBidPosts).mockResolvedValueOnce(page([row(1)], 3))
    await mountSection()
    expect(wrapper.emitted('loaded')).toEqual([[null], [3]])

    vi.mocked(getBidPosts).mockRejectedValueOnce(new Error('x'))
    await wrapper.setProps({ bidNo: 'R26BK00000002' })
    await flushPromises()
    expect(wrapper.emitted('loaded').at(-1)).toEqual([null])
  })

  it('공고번호가 바뀌면 다시 부르고, 늦게 온 앞 응답은 버린다', async () => {
    const first = deferred()
    vi.mocked(getBidPosts)
      .mockReturnValueOnce(first.promise)
      .mockResolvedValueOnce(page([row(2)], 1))
    await mountSection('A1')
    await wrapper.setProps({ bidNo: 'B2' })
    await flushPromises()
    first.resolve(page([row(1), row(3)], 2))
    await flushPromises()
    expect(rows()).toHaveLength(1)
    expect(rows()[0].attributes('href')).toBe('/posts/2')
  })

  it('「글쓰기」 링크는 없다 (범위 밖)', async () => {
    vi.mocked(getBidPosts).mockResolvedValue(page([row(1)]))
    await mountSection()
    expect(wrapper.text()).not.toContain('글쓰기')
  })
})
