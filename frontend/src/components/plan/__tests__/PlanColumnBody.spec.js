import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import PlanCard from '@/components/plan/PlanCard.vue'
import PlanColumnBody from '@/components/plan/PlanColumnBody.vue'

// FR-PLAN-02.8 체크리스트 [12]: 카드의 open을 다시 올린다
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

describe('PlanColumnBody 열기 (FR-PLAN-02.8)', () => {
  it('[12] 카드가 open을 올리면 그 카드를 담아 open을 다시 올린다', async () => {
    const wrapper = mount(PlanColumnBody, {
      props: { stage: 'PREP', cards: [card], now: new Date(), messages: {} },
    })

    await wrapper.findComponent(PlanCard).find('[data-testid="plan-card-body"]').trigger('click')

    expect(wrapper.emitted('open')).toHaveLength(1)
    expect(wrapper.emitted('open')[0][0]).toMatchObject({ watchId: 3 })
  })
})
