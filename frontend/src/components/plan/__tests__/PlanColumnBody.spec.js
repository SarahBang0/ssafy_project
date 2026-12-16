import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import PlanCard from '@/components/plan/PlanCard.vue'
import PlanColumnBody from '@/components/plan/PlanColumnBody.vue'

// FR-PLAN-02.8 체크리스트 [12]: 카드의 open을 다시 올린다.
// FR-PLAN-01.13: 열기는 줄 본체 누르기가 아니라 「⋯ → 메모」로 바뀌어, 카드가 open을 올리는 것을 직접 흉내 낸다. 빈 판 문구도 확인한다.
const card = {
  watchId: 3,
  stage: 'PREP',
  targetType: 'BID',
  bidNoticeNo: 'R26BK00000003',
  title: '카드 3',
  closeAt: '2026-12-05T17:00:00+09:00',
  closed: false,
  canceled: false,
  checklistDone: 1,
  checklistTotal: 4,
}

function mountBody(cards) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:p(.*)*', component: { template: '<i />' } }],
  })
  return mount(PlanColumnBody, {
    props: { cards, now: new Date(), messages: {} },
    global: { plugins: [router] },
  })
}

describe('PlanColumnBody 열기 (FR-PLAN-02.8 · FR-PLAN-01.13)', () => {
  it('[12] 카드가 open을 올리면 그 카드를 담아 open을 다시 올린다', async () => {
    const wrapper = mountBody([card])

    wrapper.findComponent(PlanCard).vm.$emit('open', card)

    expect(wrapper.emitted('open')).toHaveLength(1)
    expect(wrapper.emitted('open')[0][0]).toMatchObject({ watchId: 3 })
  })

  it('[6] 줄이 없으면 「이 단계에 공고가 없습니다」를 보인다', () => {
    const wrapper = mountBody([])

    expect(wrapper.find('[data-testid="plan-empty"]').text()).toBe('이 단계에 공고가 없습니다')
  })
})
