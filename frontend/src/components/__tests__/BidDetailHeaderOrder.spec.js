import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it } from 'vitest'
import { nextTick } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'

import BidDetailHeader from '@/components/BidDetailHeader.vue'

// FR-BID-01.66 5차-3: 600 미만은 맨 앞 배지 → 하트 · AI 분석 → 나머지 배지. 초점 순서가 보이는 순서와 같다
const router = createRouter({
  history: createMemoryHistory(),
  routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
})
const widthBefore = window.innerWidth
function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
}
let wrapper
afterEach(() => {
  wrapper?.unmount()
  setWidth(widthBefore)
})

async function focusOrder(width, bid) {
  setWidth(width)
  await nextTick() // Vuetify는 바뀐 폭을 다음 틱에 반영한다
  wrapper = mount(BidDetailHeader, {
    props: {
      bid: { bidNoticeNo: 'R1', title: '공고', watched: false, isNegotiation: true, ...bid },
    },
    slots: { ai: '<button class="ai">AI 분석</button>' },
    global: { plugins: [router] },
  })
  return wrapper
    .findAll('.bid-detail-header__top :is(a, button)')
    .map((el) => el.text().replace(/\s+/g, ' '))
}

describe('BidDetailHeader 초점 순서', () => {
  const link = { preSpecNo: 'PS1', preSpecLeadDays: 12 }
  it.each([
    [360, link, ['사전규격 12일 먼저 공개', '찜하기', 'AI 분석']],
    // 취소된 공고는 링크가 버튼 아래 줄이라 버튼이 먼저다
    [360, { ...link, status: 'CANCELED' }, ['찜하기', 'AI 분석', '사전규격 12일 먼저 공개']],
    [360, {}, ['찜하기', 'AI 분석']],
    [1024, { ...link, status: 'CANCELED' }, ['사전규격 12일 먼저 공개', '찜하기', 'AI 분석']],
  ])('폭 %i, %o → %o', async (width, bid, order) => {
    expect(await focusOrder(width, bid)).toEqual(order)
  })

  it('360에서도 하트를 누르면 toggle-watch를 공고번호와 함께 한 번 올린다', async () => {
    await focusOrder(360, link)
    await wrapper.get('.bid-detail-header__watch').trigger('click')
    expect(wrapper.emitted('toggle-watch')).toEqual([['R1']])
  })
})
