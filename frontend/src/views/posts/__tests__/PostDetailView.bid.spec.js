import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import { getPost } from '@/api/posts'
import cardSource from '@/components/posts/PostBidCard.vue?raw'
import PostDetailView from '@/views/posts/PostDetailView.vue'

// FR-BOARD-03.5 글 보기의 연결된 공고 카드: 글 머리와 본문 사이, bid가 null이거나 키가 없으면 자리가 없다.
// 카드를 누르면 /bids/<bidNoticeNo>로 간다. 글 보기 응답 모양은 BOARD.md FR-BOARD-03 정한 것 7번(서버 03.2)이고
// 이 테스트의 bid는 그 모양의 가짜 응답이다.
vi.mock('@/api/posts')
vi.mock('@/api/companyCards')

const BID = {
  bidNoticeNo: 'R26BK01736987',
  title: '2026 스마트 민원 안내 시스템 구축 용역',
  demandAgencyName: '서울특별시교육청',
  estimatedPrice: 120_000_000,
  budgetAmount: null,
  closeAt: '2099-12-05T18:00:00+09:00',
  status: 'ACTIVE',
}

const post = (extra = {}) => ({
  postId: 7,
  category: 'QUESTION',
  title: '적격심사 서류 중 실적증명은 어디서 떼나요?',
  content: '본문입니다',
  author: { companyId: 3, companyName: '(주)한빛소프트', withdrawn: false },
  mine: false,
  createdAt: '2026-12-04T14:20:00+09:00',
  updatedAt: '2026-12-04T14:20:00+09:00',
  bid: BID,
  ...extra,
})

let router
let wrapper

async function mountAt(path) {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', name: 'posts', component: { template: '<p>목록</p>' } },
      { path: '/posts/:postId(\\d+)', name: 'post-detail', component: PostDetailView },
      { path: '/bids/:bidNo', name: 'bid-detail', component: { template: '<p>공고 상세</p>' } },
    ],
  })
  await router.push(path)
  wrapper = mount(RouterView, {
    global: { plugins: [router], stubs: { PostComments: true } },
    attachTo: document.body,
  })
  await flushPromises()
}

describe('FR-BOARD-03.5 글 보기의 공고 카드', () => {
  beforeEach(() => {
    vi.mocked(getPost).mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  it('bid가 있으면 카드가 글 머리와 본문 사이에 있다', async () => {
    vi.mocked(getPost).mockResolvedValue(post())
    await mountAt('/posts/7')

    const head = wrapper.get('.post-detail-view__head').element
    const card = wrapper.get('[data-testid="post-bid-card"]').element
    const content = wrapper.get('.post-detail-view__content').element
    expect(head.compareDocumentPosition(card) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
    expect(card.compareDocumentPosition(content) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
    expect(card.textContent).toContain('2026 스마트 민원 안내 시스템 구축 용역')
  })

  // FR-BOARD-01.14 C6: 카드 전체가 링크(키보드로도 들어감)이고 「공고 보기」는 없다. 마우스 올림 그림자는 소스의 규칙으로 본다 (테스트 환경은 scoped CSS를 적용하지 않는다)
  it('[01.14 C6] 카드 전체가 공고 상세 링크이고 「공고 보기」 글자가 없으며, 올리면 더 큰 그림자 토큰을 쓴다', async () => {
    vi.mocked(getPost).mockResolvedValue(post())
    await mountAt('/posts/7')

    const card = wrapper.get('[data-testid="post-bid-card"]')
    expect(card.element.tagName).toBe('A')
    expect(card.attributes('href')).toBe('/bids/R26BK01736987')
    expect(card.text()).not.toContain('공고 보기')
    expect(cardSource).toMatch(
      /\.post-bid-card:hover\s*\{[^}]*box-shadow:\s*var\(--shadow-card-lift\)/,
    )
  })

  it('카드를 누르면 /bids/<bidNoticeNo>로 간다', async () => {
    vi.mocked(getPost).mockResolvedValue(post())
    await mountAt('/posts/7')

    await wrapper.get('[data-testid="post-bid-card"]').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.fullPath).toBe('/bids/R26BK01736987')
  })

  it('bid가 null이거나 키가 없으면 카드 자리가 없다', async () => {
    const withoutKey = post()
    delete withoutKey.bid
    for (const body of [post({ bid: null }), withoutKey]) {
      vi.mocked(getPost).mockResolvedValue(body)
      await mountAt('/posts/7')
      expect(wrapper.find('[data-testid="post-bid-card"]').exists()).toBe(false)
      expect(wrapper.find('.post-detail-view__bid').exists()).toBe(false)
      expect(wrapper.find('.post-detail-view__content').text()).toBe('본문입니다')
      wrapper.unmount()
      wrapper = undefined
    }
  })

  it('bid에 공고번호가 없으면 카드 자리가 없다', async () => {
    vi.mocked(getPost).mockResolvedValue(post({ bid: { ...BID, bidNoticeNo: null } }))
    await mountAt('/posts/7')
    expect(wrapper.find('.post-detail-view__bid').exists()).toBe(false)
  })
})
