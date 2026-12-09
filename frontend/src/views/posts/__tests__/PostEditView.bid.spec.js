import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { searchBids } from '@/api/bids'
import { getPost, updatePost } from '@/api/posts'
import PostEditView from '@/views/posts/PostEditView.vue'

// FR-BOARD-03.4 고치기의 「관련 공고」 (BOARD.md FR-BOARD-03.4 수용 기준 2 · 3 · 4).
// 글 보기 응답의 bid는 BOARD.md FR-BOARD-03 정한 것 7번(서버 03.2) 모양의 가짜 값이다.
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
const OTHER = { ...BID, bidNoticeNo: 'R26BK09999999', title: '다른 공고' }

const post = (extra = {}) => ({
  postId: 7,
  category: 'QUESTION',
  title: '원래 제목',
  content: '원래 본문',
  author: { companyId: 3, companyName: '(주)한빛소프트', withdrawn: false },
  mine: true,
  createdAt: '2026-12-04T14:20:00+09:00',
  updatedAt: '2026-12-04T14:20:00+09:00',
  bid: BID,
  ...extra,
})

let router
let wrapper

async function mountPage() {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', name: 'posts', component: { template: '<p>목록</p>' } },
      { path: '/posts/:postId(\\d+)', name: 'post-detail', component: { template: '<p>글</p>' } },
      { path: '/posts/:postId(\\d+)/edit', name: 'post-edit', component: PostEditView },
    ],
  })
  await router.push('/posts/7/edit')
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const picked = () => wrapper.find('[data-testid="post-bid-picked"]')
const button = (label) => wrapper.findAll('.v-btn').find((b) => b.text() === label)
const submit = async () => {
  await wrapper.find('button[type="submit"]').trigger('click')
  await flushPromises()
}

describe('FR-BOARD-03.4 고치기의 관련 공고', () => {
  beforeEach(() => {
    vi.mocked(getPost).mockReset()
    vi.mocked(updatePost).mockReset()
    vi.mocked(updatePost).mockResolvedValue(post())
    vi.mocked(searchBids).mockReset()
    vi.mocked(searchBids).mockResolvedValue({ items: [OTHER], page: 1, size: 5, totalCount: 1 })
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  it('[3] 글의 bid로 고른 공고가 채워져 있고, 그대로 저장해도 bidNo를 담는다', async () => {
    vi.mocked(getPost).mockResolvedValue(post())
    await mountPage()
    expect(picked().text()).toContain('2026 스마트 민원 안내 시스템 구축 용역')
    await submit()
    expect(updatePost).toHaveBeenCalledWith('7', {
      category: 'QUESTION',
      title: '원래 제목',
      content: '원래 본문',
      bidNo: 'R26BK01736987',
    })
  })

  it('[3] 글에 공고가 없으면(bid null · 키 없음) 검색 칸이고 저장 때 bidNo: null을 담는다', async () => {
    const withoutKey = post()
    delete withoutKey.bid
    for (const body of [post({ bid: null }), withoutKey]) {
      vi.mocked(getPost).mockResolvedValue(body)
      vi.mocked(updatePost).mockClear()
      await mountPage()
      expect(picked().exists()).toBe(false)
      expect(wrapper.find('#post-bid').exists()).toBe(true)
      await submit()
      expect(updatePost).toHaveBeenCalledWith('7', expect.objectContaining({ bidNo: null }))
      wrapper.unmount()
      wrapper = undefined
    }
  })

  it('[2] 「빼기」 뒤 저장하면 bidNo: null', async () => {
    vi.mocked(getPost).mockResolvedValue(post())
    await mountPage()
    await button('빼기').trigger('click')
    await flushPromises()
    await submit()
    expect(updatePost).toHaveBeenLastCalledWith('7', expect.objectContaining({ bidNo: null }))
  })

  it('「빼기」 뒤 다른 공고를 고르면 그 번호를 담는다', async () => {
    vi.mocked(getPost).mockResolvedValue(post())
    await mountPage()
    await button('빼기').trigger('click')
    await flushPromises()
    await wrapper.find('#post-bid').setValue('다른')
    await wrapper.find('#post-bid').trigger('keydown', { key: 'Enter' })
    await flushPromises()
    await wrapper.get('[role="option"]').trigger('click')
    await submit()
    expect(updatePost).toHaveBeenLastCalledWith(
      '7',
      expect.objectContaining({ bidNo: 'R26BK09999999' }),
    )
  })

  it('관련 공고만 바꾸고 「취소」를 누르면 바뀐 내용으로 본다 (확인 창)', async () => {
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener() {},
      removeEventListener() {},
    })
    vi.mocked(getPost).mockResolvedValue(post())
    await mountPage()
    const replace = vi.spyOn(router, 'replace')
    await button('빼기').trigger('click')
    await flushPromises()
    await button('취소').trigger('click')
    await flushPromises()
    expect(replace).not.toHaveBeenCalled()
    expect(document.body.querySelector('[role="dialog"]')).not.toBeNull()
  })

  it('[4] 저장이 404 BID_NOT_FOUND면 「이미 지워진 글」이 아니라 관련 공고 줄 아래 문구이고 입력이 남는다', async () => {
    vi.mocked(getPost).mockResolvedValue(post())
    vi.mocked(updatePost).mockRejectedValueOnce(
      new ApiError({ code: 'BID_NOT_FOUND', message: '공고를 찾을 수 없습니다.', status: 404 }),
    )
    await mountPage()
    await wrapper.find('#post-title').setValue('고친 제목')
    await submit()

    expect(wrapper.text()).not.toContain('이미 지워진 글입니다')
    expect(wrapper.get('[data-testid="post-bid-row"] [role="alert"]').text()).toBe(
      '공고를 찾을 수 없습니다. 다시 선택해 주십시오',
    )
    expect(wrapper.find('#post-title').element.value).toBe('고친 제목')
    expect(picked().exists()).toBe(true)
  })

  it('저장이 404 POST_NOT_FOUND면 지금처럼 「이미 지워진 글입니다」다', async () => {
    vi.mocked(getPost).mockResolvedValue(post())
    vi.mocked(updatePost).mockRejectedValueOnce(
      new ApiError({ code: 'POST_NOT_FOUND', message: 'x', status: 404 }),
    )
    await mountPage()
    await submit()
    expect(wrapper.text()).toContain('이미 지워진 글입니다')
    expect(wrapper.find('[data-testid="post-bid-row"] [role="alert"]').exists()).toBe(false)
  })
})

// FR-BOARD-03.6: 고른 공고가 있을 때도 「관련 공고」 이름표가 화면 읽기 프로그램에 읽힌다
describe('FR-BOARD-03.6 고른 관련 공고의 이름표', () => {
  beforeEach(() => {
    vi.mocked(getPost).mockReset()
    vi.mocked(getPost).mockResolvedValue(post())
    vi.mocked(searchBids).mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
  })

  it('[1·2·3] 고른 상태: 묶음이 「관련 공고」 이름표로 읽히고, 이름표의 for는 없는 칸을 가리키지 않는다', async () => {
    await mountPage()
    const labelId = picked().attributes('aria-labelledby')
    const label = wrapper.find(`#${labelId}`)
    expect(label.exists()).toBe(true)
    expect(label.text()).toBe('관련 공고')
    expect(picked().attributes('role')).toBe('group')
    expect(label.attributes('for')).toBeUndefined()
  })

  it('[2] 「빼기」를 누르면 이름표가 다시 검색 칸을 가리키고 초점도 검색 칸으로 간다', async () => {
    await mountPage()
    await button('빼기').trigger('click')
    await flushPromises()
    const label = wrapper.find('#post-bid-label')
    expect(label.attributes('for')).toBe('post-bid')
    expect(wrapper.find('#post-bid').exists()).toBe(true)
    expect(document.activeElement?.id).toBe('post-bid')
  })
})
