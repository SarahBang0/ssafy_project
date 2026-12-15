// FR-BID-04.2 공고 상세의 관련 게시물: 변경 내역 아래 자리, 탭 줄 「이 공고 이야기 n」, 이 구역만 실패해도 나머지는 그대로.
// FR-BID-03.19 (배포 검수 51 · 52): 탭 이름이 「해당 공고 관련 게시물」이고 개수 숫자가 없어져, 탭 글자 기대값을 새 이름 하나로 바꿨다.
// 응답은 서버 FR-BID-04.1(#1087)과 같은 07 「글 목록」 한 줄 모양의 가짜 값이다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getBidDetail, getBidPosts } from '@/api/bids'
import { BID_DETAIL_MOCK } from '@/api/mocks/bidDetail'
import BidDetailHeader from '@/components/BidDetailHeader.vue'
import BidDetailInfo from '@/components/BidDetailInfo.vue'
import BidChanges from '@/components/biddetail/BidChanges.vue'
import BidRelatedPosts from '@/components/biddetail/BidRelatedPosts.vue'
import BidDetailView from '@/views/BidDetailView.vue'

vi.mock('@/api/bids')
vi.mock('@/api/bidOpening')

const FIXED_NOW = new Date('2026-12-09T09:00:00+09:00')

const post = (postId) => ({
  postId,
  category: 'QUESTION',
  title: `글 ${postId}`,
  author: { companyId: 1, companyName: '세움테크', withdrawn: false },
  createdAt: '2026-12-08T10:00:00+09:00',
  commentCount: 0,
})

async function mountAt(path) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/bids/:bidNo', component: BidDetailView },
      { path: '/:pathMatch(.*)*', component: { template: '<p />' } },
    ],
  })
  await router.push(path)
  await router.isReady()
  const wrapper = mount(BidDetailView, { global: { plugins: [router] }, attachTo: document.body })
  await flushPromises()
  return wrapper
}

const tab = (wrapper) =>
  wrapper.get('[data-testid="bid-anchor-posts"]').text().replace(/\s+/g, ' ').trim()

describe('BidDetailView 관련 게시물 (FR-BID-04.2)', () => {
  let wrapper

  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(FIXED_NOW)
    vi.mocked(getBidDetail).mockReset().mockResolvedValue(BID_DETAIL_MOCK)
    vi.mocked(getBidPosts).mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    vi.useRealTimers()
  })

  it('변경 내역 바로 아래에 두고, 공고번호로 size 5를 부른다', async () => {
    vi.mocked(getBidPosts).mockResolvedValue({ items: [post(1)], page: 1, size: 5, totalCount: 1 })
    wrapper = await mountAt(`/bids/${BID_DETAIL_MOCK.bidNoticeNo}`)

    expect(getBidPosts).toHaveBeenCalledWith(BID_DETAIL_MOCK.bidNoticeNo, { size: 5 })
    const changes = wrapper.findComponent(BidChanges).element
    const posts = wrapper.findComponent(BidRelatedPosts).element
    expect(changes.nextElementSibling).toBe(posts)
  })

  it('탭 줄 맨 끝 「해당 공고 관련 게시물」은 건수가 많아도 숫자 없이, 누르면 #bid-posts로 스크롤한다', async () => {
    vi.mocked(getBidPosts).mockResolvedValue({
      items: [post(1)],
      page: 1,
      size: 5,
      totalCount: 1234,
    })
    wrapper = await mountAt(`/bids/${BID_DETAIL_MOCK.bidNoticeNo}`)

    const nav = wrapper.get('nav[aria-label="공고 구역"]')
    const last = nav.element.lastElementChild
    expect(last.dataset.testid).toBe('bid-anchor-posts')
    expect(tab(wrapper)).toBe('해당 공고 관련 게시물')

    const scroll = vi.fn()
    document.getElementById('bid-posts').scrollIntoView = scroll
    await wrapper.get('[data-testid="bid-anchor-posts"]').trigger('click')
    expect(scroll).toHaveBeenCalledTimes(1)
  })

  it('글이 0개여도 탭은 숫자 없이 「해당 공고 관련 게시물」이다', async () => {
    vi.mocked(getBidPosts).mockResolvedValue({ items: [], page: 1, size: 5, totalCount: 0 })
    wrapper = await mountAt(`/bids/${BID_DETAIL_MOCK.bidNoticeNo}`)
    expect(tab(wrapper)).toBe('해당 공고 관련 게시물')
    expect(wrapper.text()).toContain('아직 관련 게시물이 없습니다')
  })

  it('관련 게시물만 실패하면 그 구역에 안내 · 「다시 시도」, 나머지 상세와 탭은 그대로다 (탭은 숫자 없이)', async () => {
    vi.mocked(getBidPosts).mockRejectedValue(new Error('네트워크'))
    wrapper = await mountAt(`/bids/${BID_DETAIL_MOCK.bidNoticeNo}`)

    const section = wrapper.findComponent(BidRelatedPosts)
    expect(section.get('[role="alert"]').text()).toBe('관련 게시물을 불러오지 못했습니다')
    expect(section.text()).toContain('다시 시도')
    expect(wrapper.findComponent(BidDetailHeader).exists()).toBe(true)
    expect(wrapper.findComponent(BidDetailInfo).exists()).toBe(true)
    expect(wrapper.findComponent(BidChanges).exists()).toBe(true)
    expect(tab(wrapper)).toBe('해당 공고 관련 게시물')
  })

  it('불러오는 중에도 탭은 「해당 공고 관련 게시물」이다', async () => {
    vi.mocked(getBidPosts).mockReturnValue(new Promise(() => {}))
    wrapper = await mountAt(`/bids/${BID_DETAIL_MOCK.bidNoticeNo}`)
    expect(tab(wrapper)).toBe('해당 공고 관련 게시물')
  })
})
