import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import PlanCard from '@/components/plan/PlanCard.vue'

// FR-PLAN-01.14 (5차 검수 S22): 줄 가운데 「체크리스트 n/m」 + 막대 부분 전체가 메모 · 체크리스트 창을 여는 버튼 하나다.
const card = {
  watchId: 11,
  stage: 'PREP',
  targetType: 'BID',
  bidNoticeNo: 'R26BK01774739',
  preSpecNo: null,
  title: '2026년 스마트 민원 안내 시스템 구축 용역',
  demandAgencyName: '○○광역시 ○○구',
  closeAt: '2026-12-05T17:00:00+09:00',
  closed: false,
  canceled: false,
  checklistDone: 2,
  checklistTotal: 4,
}

const wrappers = []
function mountCard(value = card) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:p(.*)*', component: { template: '<i />' } }],
  })
  const wrapper = mount(PlanCard, {
    props: { card: value, now: new Date('2026-12-03T10:00:00+09:00') },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  wrappers.push(wrapper)
  return wrapper
}
afterEach(() => {
  while (wrappers.length) wrappers.pop().unmount()
  document.body.innerHTML = ''
})

const openButton = (wrapper) =>
  wrapper.find(`button[aria-label="${card.title} 메모 · 체크리스트 열기"]`)

describe('FR-PLAN-01.14 보드 줄 체크리스트 진행 부분 버튼', () => {
  it('진행 글자와 막대가 버튼 하나 안에 있고, 진행 글자는 설명으로 읽힌다', () => {
    const wrapper = mountCard()
    const button = openButton(wrapper)
    expect(button.exists()).toBe(true)
    expect(button.attributes('type')).toBe('button')
    expect(button.find('[data-testid="plan-checklist"]').text()).toBe('체크리스트 2/4')
    expect(button.find('.plan-card__bar').exists()).toBe(true)
    const describedBy = document.getElementById(button.attributes('aria-describedby'))
    expect(describedBy?.textContent.trim()).toBe('체크리스트 2/4')
  })

  it('누르면 그 줄로 open을 올린다', async () => {
    const wrapper = mountCard()
    await openButton(wrapper).trigger('click')
    expect(wrapper.emitted('open')).toEqual([[card]])
  })

  it('「체크리스트 없음」 줄도 같은 버튼이고 누르면 open을 올린다', async () => {
    const empty = { ...card, checklistDone: 0, checklistTotal: 0 }
    const wrapper = mountCard(empty)
    const button = openButton(wrapper)
    expect(button.text()).toBe('체크리스트 없음')
    await button.trigger('click')
    expect(wrapper.emitted('open')).toEqual([[empty]])
  })

  it('버튼은 공고명 링크 밖에 있고 ⋯ 메뉴 · 진행 단계 드롭다운은 그대로다', () => {
    const wrapper = mountCard()
    expect(openButton(wrapper).element.closest('a')).toBeNull()
    expect(wrapper.get('[data-testid="plan-title"] a').attributes('href')).toBe(
      '/bids/R26BK01774739',
    )
    expect(wrapper.find('button[aria-label="카드 메뉴"]').exists()).toBe(true)
    expect(wrapper.find('.plan-card__stage').exists()).toBe(true)
  })
})
