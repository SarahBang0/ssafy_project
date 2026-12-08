import { RouterLinkStub, mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import BidDetailHeader from '@/components/BidDetailHeader.vue'

// FR-DATA-10 공고 상세의 「사전규격 ○일 먼저 공개」
const router = createRouter({
  history: createMemoryHistory(),
  routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
})
const mountHeader = (bid) =>
  mount(BidDetailHeader, {
    props: { bid: { bidNoticeNo: 'R1', title: '공고', watched: false, ...bid } },
    global: { plugins: [router], stubs: { RouterLink: RouterLinkStub } },
  })

describe('FR-DATA-10 사전규격 배지', () => {
  it.each([
    [{ preSpecNo: 'PS1', preSpecLeadDays: 9 }, '사전규격 9일 먼저 공개'],
    [{ preSpecNo: 'PS1', preSpecLeadDays: 0 }, '사전규격 같은 날 공개'],
    [{ preSpecNo: 'PS1', preSpecLeadDays: null }, '사전규격 보기'],
  ])('%o → 「%s」', (bid, text) => {
    expect(mountHeader(bid).find('.bid-detail-header__pre-spec').text()).toBe(text)
  })

  it('사전규격 번호가 없으면 배지가 없다', () => {
    expect(mountHeader({}).find('.bid-detail-header__pre-spec').exists()).toBe(false)
  })
})
