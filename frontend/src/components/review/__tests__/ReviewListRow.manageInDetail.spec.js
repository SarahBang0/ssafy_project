import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ReviewListRow from '@/components/review/ReviewListRow.vue'

// FR-REVIEW-06.7: 기관 리뷰 탭 · 「내 활동」 리뷰 탭이 함께 쓰는 줄 — 「수정」·「삭제」는 펼친 칸 오른쪽
const item = (over = {}) => ({
  reviewId: 1,
  agencyCode: '7010000',
  agencyName: '○○시청',
  ratingChange: 4,
  ratingPayment: 3,
  ratingCommunication: 3,
  summaryLine: '그저 그래요',
  createdAt: '2026-12-11T10:00:00+09:00',
  mine: true,
  author: { companyId: 7, companyName: '방디소프트', withdrawn: false },
  ...over,
})

let wrapper
function mountRow(props) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:p(.*)*', component: { render: () => null } }],
  })
  wrapper = mount(ReviewListRow, {
    props,
    global: { plugins: [router] },
    attachTo: document.body,
  })
}
const row = () => wrapper.find('.review-tab__row')
const detail = () => wrapper.find('#review-detail-1')

describe('FR-REVIEW-06.7 리뷰 줄: 단추는 펼친 칸에', () => {
  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
  })

  it('[2] 내 리뷰의 「수정」·「삭제」는 접힌 줄에 없고 펼친 칸의 세부 점수 뒤에 있다. 접혀 있으면 보이지 않는다', async () => {
    mountRow({ item: item(), manageable: true })

    expect(row().findAll('.review-tab__edit, .review-tab__delete')).toHaveLength(0)
    expect([...detail().element.children].map((el) => el.className)).toEqual([
      'review-tab__scores',
      'review-tab__actions',
    ])
    expect(
      detail()
        .findAll('.review-tab__actions button')
        .map((b) => b.text()),
    ).toEqual(['수정', '삭제'])
    expect(detail().find('.review-tab__edit').isVisible()).toBe(false)

    await wrapper.find('.review-tab__toggle').trigger('click')
    expect(detail().find('.review-tab__edit').isVisible()).toBe(true)
  })

  it('[3] 남의 리뷰나 manageable이 꺼진 줄을 펼친 칸에는 세부 점수 3개만 있다', async () => {
    mountRow({ item: item({ mine: false }), manageable: true })
    await wrapper.find('.review-tab__toggle').trigger('click')
    expect(detail().findAll('.review-tab__detail-item')).toHaveLength(3)
    expect(detail().findAll('button')).toHaveLength(0)
    wrapper.unmount()

    mountRow({ item: item(), manageable: false })
    expect(detail().findAll('button')).toHaveLength(0)
  })

  it('[6] 펼친 칸의 단추는 그 줄로 edit · delete를 올리고, 눌러도 줄이 접히지 않는다', async () => {
    const mine = item()
    mountRow({ item: mine, manageable: true })
    await wrapper.find('.review-tab__toggle').trigger('click')

    await detail().find('.review-tab__edit').trigger('click')
    await detail().find('.review-tab__delete').trigger('click')
    expect(wrapper.emitted('edit')).toEqual([[mine]])
    expect(wrapper.emitted('delete')).toEqual([[mine]])
    expect(wrapper.find('.review-tab__toggle').attributes('aria-expanded')).toBe('true')
  })

  it('[6] 단추 칸의 빈 곳을 눌러도 단추의 초점이 빠지지 않게 mousedown을 막는다 (받는 중인 「수정」 뒤가 눌릴 때)', async () => {
    mountRow({ item: item(), manageable: true, busy: true })
    await wrapper.find('.review-tab__toggle').trigger('click')

    const event = new MouseEvent('mousedown', { bubbles: true, cancelable: true })
    detail().find('.review-tab__actions').element.dispatchEvent(event)
    expect(event.defaultPrevented).toBe(true)
  })
})
