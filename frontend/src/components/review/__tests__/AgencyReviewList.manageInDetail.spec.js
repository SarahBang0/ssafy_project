import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getParticipationCandidates } from '@/api/agencies'
import { getProfile } from '@/api/companies'
import { getAgencyReviews } from '@/api/reviews'
import AgencyReviewList from '@/components/review/AgencyReviewList.vue'

vi.mock('@/api/reviews')
vi.mock('@/api/companies', () => ({ getProfile: vi.fn() }))
vi.mock('@/api/agencies', () => ({
  getParticipationCandidates: vi.fn(),
  confirmParticipation: vi.fn(),
}))

// FR-REVIEW-06.7: 기관 상세 리뷰 목록 — 「수정」·「삭제」는 펼친 칸 오른쪽, 「참가 확인」은 접힌 줄(좁으면 펼친 칸)
const review = (id, over = {}) => ({
  reviewId: id,
  ratingChange: 4,
  ratingPayment: 5,
  ratingCommunication: 3,
  content: `내용 ${id}`,
  createdAt: '2026-12-01T10:00:00+09:00',
  updatedAt: '2026-12-01T10:00:00+09:00',
  mine: false,
  author: { companyId: 7, companyName: '○○건설', withdrawn: false },
  ...over,
})

let wrapper
async function mountList(items) {
  getAgencyReviews.mockResolvedValue({ items, page: 1, size: 8, totalCount: items.length })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:p(.*)*', component: { render: () => null } }],
  })
  wrapper = mount(AgencyReviewList, {
    props: { agencyCode: '7010000' },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  await flushPromises()
}
const rows = () => wrapper.findAll('li.agency-reviews__row')
const detail = (id) => wrapper.find(`#agency-review-detail-${id}`)
const texts = (list) => list.map((el) => el.text())

describe('FR-REVIEW-06.7 기관 상세 리뷰: 단추는 펼친 칸에', () => {
  beforeEach(() => {
    vi.mocked(getProfile).mockReset()
    vi.mocked(getParticipationCandidates).mockReset()
    vi.mocked(getParticipationCandidates).mockReturnValue(new Promise(() => {}))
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
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  it('[1·2] 내 리뷰의 「수정」·「삭제」는 펼친 칸 안에만 있고, 펼친 칸은 세부 점수 3개 묶음 뒤에 단추 칸이 온다', async () => {
    vi.mocked(getProfile).mockResolvedValue({ businessNo: '' })
    await mountList([review(11, { mine: true })])

    const buttons = rows()[0].findAll('.agency-reviews__edit, .agency-reviews__delete')
    expect(texts(buttons)).toEqual(['수정', '삭제'])
    expect(buttons.every((b) => detail(11).element.contains(b.element))).toBe(true)
    expect(rows()[0].find('.agency-reviews__actions').exists()).toBe(false)

    const parts = [...detail(11).element.children].map((el) => el.className)
    expect(parts).toEqual(['agency-reviews__scores', 'agency-reviews__manage'])
    expect(texts(detail(11).findAll('.agency-reviews__scores dt'))).toHaveLength(3)
  })

  it('[2] 접혀 있으면 단추가 보이지 않고, 펼치면 보인다', async () => {
    vi.mocked(getProfile).mockResolvedValue({ businessNo: '' })
    await mountList([review(11, { mine: true })])

    expect(rows()[0].find('.agency-reviews__edit').isVisible()).toBe(false)
    await rows()[0].find('.agency-reviews__toggle').trigger('click')
    expect(rows()[0].find('.agency-reviews__edit').isVisible()).toBe(true)
    expect(rows()[0].find('.agency-reviews__delete').isVisible()).toBe(true)
  })

  it('[3] 남의 리뷰를 펼친 칸에는 세부 점수만 있고 단추 칸이 없다', async () => {
    await mountList([review(14)])

    await rows()[0].find('.agency-reviews__toggle').trigger('click')
    expect(detail(14).isVisible()).toBe(true)
    expect(detail(14).findAll('dt')).toHaveLength(3)
    expect(detail(14).find('.agency-reviews__manage').exists()).toBe(false)
    expect(detail(14).findAll('button')).toHaveLength(0)
  })

  it('[4·5] 「참가 확인」은 접힌 줄에 있고, 좁을 때 쓰는 것은 펼친 칸의 「수정」 앞에 있다', async () => {
    vi.mocked(getProfile).mockResolvedValue({ businessNo: '1234567890' })
    await mountList([review(11, { mine: true })])

    const inRow = rows()[0].find('.agency-reviews__actions .agency-reviews__participate')
    expect(inRow.text()).toBe('참가 확인')
    expect(detail(11).element.contains(inRow.element)).toBe(false)
    expect(texts(detail(11).findAll('.agency-reviews__manage button'))).toEqual([
      '참가 확인',
      '수정',
      '삭제',
    ])
    expect(detail(11).find('.agency-reviews__participate-narrow').exists()).toBe(true)
  })

  it('[5] 사업자번호가 없으면 「참가 확인」은 어디에도 없고 펼친 칸에는 「수정」·「삭제」만 있다', async () => {
    vi.mocked(getProfile).mockResolvedValue({ businessNo: '' })
    await mountList([review(11, { mine: true })])

    expect(wrapper.find('.agency-reviews__participate').exists()).toBe(false)
    expect(texts(detail(11).findAll('.agency-reviews__manage button'))).toEqual(['수정', '삭제'])
  })

  it('[6] 펼친 칸의 「수정」은 그 리뷰로 edit를 올리고, 단추 칸의 빈 곳을 눌러도 줄이 접히지 않는다', async () => {
    vi.mocked(getProfile).mockResolvedValue({ businessNo: '' })
    const mine = review(11, { mine: true })
    await mountList([mine])
    await rows()[0].find('.agency-reviews__toggle').trigger('click')

    await rows()[0].find('.agency-reviews__manage').trigger('click')
    expect(rows()[0].find('.agency-reviews__toggle').attributes('aria-expanded')).toBe('true')

    await rows()[0].find('.agency-reviews__edit').trigger('click')
    expect(wrapper.emitted('edit')).toEqual([[mine]])
    expect(rows()[0].find('.agency-reviews__toggle').attributes('aria-expanded')).toBe('true')
  })

  it('[5] 펼친 칸의 「참가 확인」을 눌러도 참가 확인 창이 열린다', async () => {
    vi.mocked(getProfile).mockResolvedValue({ businessNo: '1234567890' })
    await mountList([review(11, { mine: true })])
    await rows()[0].find('.agency-reviews__toggle').trigger('click')

    await detail(11).find('.agency-reviews__participate-narrow').trigger('click')
    await flushPromises()
    expect(getParticipationCandidates).toHaveBeenCalledTimes(1)
  })

  it('[6] 「수정」을 누른 뒤 다시 받으면 그 줄만 펼친 채로 남아 「수정」이 계속 보인다. 수정 없이 다시 받으면 모두 접힌다', async () => {
    vi.mocked(getProfile).mockResolvedValue({ businessNo: '' })
    await mountList([review(11, { mine: true }), review(14)])
    await rows()[0].find('.agency-reviews__toggle').trigger('click')
    await rows()[1].find('.agency-reviews__toggle').trigger('click')

    await rows()[0].find('.agency-reviews__edit').trigger('click')
    await wrapper.setProps({ reloadKey: 1 })
    await flushPromises()

    expect(rows()[0].find('.agency-reviews__edit').isVisible()).toBe(true)
    expect(detail(14).isVisible()).toBe(false)

    // 수정을 누르지 않고 다시 받으면 전처럼 모두 접힌다 (FR-REVIEW-01.11 8번)
    await wrapper.setProps({ reloadKey: 2 })
    await flushPromises()
    expect(detail(11).isVisible()).toBe(false)
  })
})
