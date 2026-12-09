import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { searchBids } from '@/api/bids'
import { createPost } from '@/api/posts'
import PostNewView from '@/views/posts/PostNewView.vue'

// FR-BOARD-03.4 글쓰기의 「관련 공고」 (BOARD.md FR-BOARD-03.4 수용 기준 1 · 2 · 4).
// api 모듈 두 개(posts · bids)가 목이다. 검색 응답과 글 쓰기 404는 07 · BOARD.md 정한 것 7번 모양의 가짜 값이다.
vi.mock('@/api/posts')
vi.mock('@/api/bids')

const BID = {
  bidNoticeNo: 'R26BK01736987',
  title: '2026 스마트 민원 안내 시스템 구축 용역',
  demandAgencyName: '서울특별시교육청',
  estimatedPrice: 120_000_000,
  budgetAmount: null,
  closeAt: '2099-12-05T18:00:00+09:00',
  status: 'ACTIVE',
}

let router
let wrapper

async function mountPage() {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', name: 'posts', component: { template: '<p>목록</p>' } },
      { path: '/posts/:postId(\\d+)', name: 'post-detail', component: { template: '<p>글</p>' } },
      { path: '/posts/new', name: 'post-new', component: PostNewView },
    ],
  })
  await router.push('/posts/new')
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const fill = async () => {
  wrapper.findComponent({ name: 'VSelect' }).vm.$emit('update:modelValue', 'QUESTION')
  await wrapper.find('#post-title').setValue('제목')
  await wrapper.find('#post-content').setValue('본문')
  await flushPromises()
}
const bidInput = () => wrapper.find('#post-bid')
const enter = async () => {
  const event = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true })
  bidInput().element.dispatchEvent(event)
  await flushPromises()
  return event
}
const pickFirst = async () => {
  await bidInput().setValue('민원')
  await enter()
  await wrapper.get('[role="option"]').trigger('click')
  await flushPromises()
}
const submit = async () => {
  await wrapper.find('button[type="submit"]').trigger('click')
  await flushPromises()
}

describe('FR-BOARD-03.4 글쓰기의 관련 공고', () => {
  beforeEach(() => {
    vi.mocked(createPost).mockReset()
    vi.mocked(createPost).mockResolvedValue({ postId: 31 })
    vi.mocked(searchBids).mockReset()
    vi.mocked(searchBids).mockResolvedValue({ items: [BID], page: 1, size: 5, totalCount: 1 })
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
  })

  it('「관련 공고」 줄은 제목과 내용 사이에 있다', async () => {
    await mountPage()
    const names = wrapper.findAll('.post-form__name').map((n) => n.text())
    expect(names.indexOf('관련 공고')).toBe(names.indexOf('* 제목') + 1)
    expect(names.indexOf('* 내용')).toBe(names.indexOf('관련 공고') + 1)
  })

  it('[1] 고르지 않아도 등록되고 요청의 bidNo는 null이다', async () => {
    await mountPage()
    await fill()
    await submit()
    expect(createPost).toHaveBeenCalledWith({
      category: 'QUESTION',
      title: '제목',
      content: '본문',
      bidNo: null,
    })
  })

  it('[1] 검색해 하나를 고르면 고른 공고(제목 · 수요기관 · 마감)가 보이고 요청에 bidNo가 담긴다', async () => {
    await mountPage()
    await fill()
    await pickFirst()

    const picked = wrapper.get('[data-testid="post-bid-picked"]')
    expect(picked.text()).toContain('2026 스마트 민원 안내 시스템 구축 용역')
    expect(picked.text()).toContain('서울특별시교육청')
    expect(picked.text()).toContain('마감 2099/12/05')
    expect(bidInput().exists()).toBe(false)

    await submit()
    expect(createPost).toHaveBeenCalledWith(expect.objectContaining({ bidNo: 'R26BK01736987' }))
  })

  it('[2] 「빼기」를 누르면 고른 공고가 사라지고 요청에 bidNo: null이 담긴다', async () => {
    await mountPage()
    await fill()
    await pickFirst()
    await wrapper
      .findAll('.v-btn')
      .find((b) => b.text() === '빼기')
      .trigger('click')
    await flushPromises()

    expect(wrapper.find('[data-testid="post-bid-picked"]').exists()).toBe(false)
    expect(document.activeElement).toBe(bidInput().element)
    await submit()
    expect(createPost).toHaveBeenCalledWith(expect.objectContaining({ bidNo: null }))
  })

  it('검색 칸의 Enter는 글을 등록하지 않는다 (검색 Enter · 조합 중 Enter · 고르는 Enter 모두)', async () => {
    await mountPage()
    await fill()
    await bidInput().setValue('민원')
    await enter()
    const composing = new KeyboardEvent('keydown', {
      key: 'Enter',
      isComposing: true,
      bubbles: true,
      cancelable: true,
    })
    bidInput().element.dispatchEvent(composing)
    await flushPromises()
    await bidInput().trigger('keydown', { key: 'ArrowDown' })
    await enter()

    expect(createPost).not.toHaveBeenCalled()
    expect(wrapper.find('[data-testid="post-bid-picked"]').exists()).toBe(true)
  })

  it('[4] 404 BID_NOT_FOUND면 입력을 남기고 관련 공고 줄 아래에 문구를 보이며 이동하지 않는다', async () => {
    vi.mocked(createPost).mockRejectedValueOnce(
      new ApiError({ code: 'BID_NOT_FOUND', message: '공고를 찾을 수 없습니다.', status: 404 }),
    )
    await mountPage()
    const replace = vi.spyOn(router, 'replace')
    await fill()
    await pickFirst()
    await submit()

    const row = wrapper.get('[data-testid="post-bid-row"]')
    expect(row.get('[role="alert"]').text()).toBe('공고를 찾을 수 없습니다. 다시 선택해 주십시오')
    expect(wrapper.text()).not.toContain('잠시 후 다시 시도해 주십시오')
    expect(wrapper.find('#post-title').element.value).toBe('제목')
    expect(wrapper.find('#post-content').element.value).toBe('본문')
    expect(wrapper.find('[data-testid="post-bid-picked"]').exists()).toBe(true)
    expect(replace).not.toHaveBeenCalled()
    expect(wrapper.find('button[type="submit"]').attributes('disabled')).toBeUndefined()

    // 공고를 다시 고르면 문구가 사라진다
    await wrapper
      .findAll('.v-btn')
      .find((b) => b.text() === '빼기')
      .trigger('click')
    await flushPromises()
    expect(row.find('[role="alert"]').exists()).toBe(false)
  })
})
