import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getAgencyReviews } from '@/api/reviews'
import AgencyReviewList from '@/components/review/AgencyReviewList.vue'
import listSource from '@/components/review/AgencyReviewList.vue?raw'

vi.mock('@/api/reviews')

// FR-REVIEW-01.11 8번: 리뷰 줄(링크 · 단추 밖)이나 줄 끝 단추를 누르면 그 줄 아래에 세부 점수 3개를 펼친다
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

describe('FR-REVIEW-01.11 기관 리뷰 줄 펼치기', () => {
  it('줄이나 줄 끝 단추로 세부 점수를 펼치고 접는다. 링크 · 수정 단추는 펼치지 않고, 다시 불러오면 모두 접힌다', async () => {
    getAgencyReviews.mockResolvedValue({
      items: [review(11, { mine: true }), review(12)],
      page: 1,
      size: 8,
      totalCount: 2,
    })
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/:p(.*)*', component: { render: () => null } }],
    })
    const wrapper = mount(AgencyReviewList, {
      props: { agencyCode: '7010000' },
      attachTo: document.body, // isVisible은 문서에 붙어 있어야 맞게 읽는다
      global: { plugins: [router] },
    })
    await flushPromises()

    // 「리뷰 n」 제목 줄은 없고 정렬 칸도 목록 안에 없다 (FR-MYPAGE-01.34: 탭 줄로 옮김). 별점 아래 세부 점수 글자 줄도 없다
    expect(wrapper.find('.ui-section-head').exists()).toBe(false)
    expect(wrapper.find('[aria-haspopup="listbox"]').exists()).toBe(false)
    // 목록 위 검정 선(.ui-list 윗선)도 없앤다. jsdom이 scoped CSS를 적용하지 않아 소스 규칙으로 본다
    expect(wrapper.find('ul.ui-list').classes()).toContain('agency-reviews__list')
    expect(listSource).toMatch(/\.agency-reviews__list\s*\{\s*border-top:\s*0;/)
    const rows = wrapper.findAll('li.agency-reviews__row')
    const detail = () => wrapper.find('#agency-review-detail-11')
    const toggle = () => rows[0].find('button[aria-controls="agency-review-detail-11"]')

    // 처음엔 접힘. 펼친 칸은 그 li 안 마지막에 있다
    expect(detail().isVisible()).toBe(false)
    expect(toggle().attributes('aria-expanded')).toBe('false')
    expect(toggle().attributes('aria-label')).toBe('세부 점수 펼치기')
    expect(rows[0].element.lastElementChild).toBe(detail().element)

    // 줄 누르기 → 펼침 (세부 점수 3개: 이름 + 별 + 숫자)
    await rows[0].find('.agency-reviews__content').trigger('click')
    expect(detail().isVisible()).toBe(true)
    expect(
      detail()
        .findAll('dt')
        .map((el) => el.text()),
    ).toEqual(['과업 변경 빈도', '대금 지급', '소통'])
    expect(
      detail()
        .findAll('dd')
        .map((el) => [
          el.findAll('.ui-stars__star--on').length,
          el.text(),
          el.find('[role="img"]').attributes('aria-label'),
        ]),
    ).toEqual([
      [4, '4.0', '별점 5점 중 4.0점'],
      [5, '5.0', '별점 5점 중 5.0점'],
      [3, '3.0', '별점 5점 중 3.0점'],
    ])
    expect(toggle().attributes('aria-expanded')).toBe('true')
    expect(toggle().attributes('aria-label')).toBe('세부 점수 접기')
    expect(toggle().find('.lucide-chevron-up').exists()).toBe(true)
    expect(wrapper.find('#agency-review-detail-12').isVisible()).toBe(false)

    // 링크(회사명) · 수정 단추를 눌러도 접히거나 펼쳐지지 않는다
    await rows[0].find('a').trigger('click')
    await rows[0].find('.agency-reviews__edit').trigger('click')
    expect(detail().isVisible()).toBe(true)
    expect(wrapper.emitted('edit')).toHaveLength(1)

    // 줄 끝 단추 → 한 번 눌러 접힘 (줄 눌림과 겹쳐 두 번 바뀌지 않는다)
    await toggle().trigger('click')
    expect(detail().isVisible()).toBe(false)
    expect(toggle().find('.lucide-chevron-down').exists()).toBe(true)

    // 펼친 뒤 목록을 다시 불러오면 모두 접힌다
    await toggle().trigger('click')
    expect(detail().isVisible()).toBe(true)
    // 바뀜 (FR-REVIEW-06.7 6번, 2026-12-23): 위에서 「수정」을 누른 줄은 다시 불러와도 한 번은 펼친 채로 남는다
    // (접으면 펼친 칸 안의 「수정」이 사라져 창을 닫은 뒤 초점을 잃는다). 그다음부터는 전처럼 모두 접힌다
    await wrapper.setProps({ reloadKey: 1 })
    await flushPromises()
    expect(wrapper.find('#agency-review-detail-11').isVisible()).toBe(true)
    await wrapper.setProps({ reloadKey: 2 })
    await flushPromises()
    expect(wrapper.find('#agency-review-detail-11').isVisible()).toBe(false)
    wrapper.unmount()
  })
})
