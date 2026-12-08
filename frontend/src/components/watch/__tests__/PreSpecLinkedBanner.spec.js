import { RouterLinkStub, mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import PreSpecLinkedBanner from '@/components/watch/PreSpecLinkedBanner.vue'

// FR-DATA-10 찜 목록의 「본공고가 올라왔습니다」 줄
const item = (over = {}) => ({
  watchId: 1,
  fromPreSpec: true,
  stage: 'NOTICE',
  gaveUpAt: null,
  canceled: false,
  closed: false,
  bid: { bidNoticeNo: 'R26BK01', title: '스마트 민원 안내 시스템 구축' },
  ...over,
})
const mountBanner = (items) =>
  mount(PreSpecLinkedBanner, {
    props: { items },
    global: { stubs: { RouterLink: RouterLinkStub } },
  })

describe('FR-DATA-10 본공고 알림 줄', () => {
  it('넘어온 찜이 있으면 첫 공고 링크와 나머지 건수를 보인다', () => {
    const wrapper = mountBanner([item(), item({ watchId: 2 })])

    expect(wrapper.text()).toContain('본공고가 올라왔습니다')
    expect(wrapper.text()).toContain('외 1건')
    expect(wrapper.findComponent(RouterLinkStub).props('to')).toBe('/bids/R26BK01')
  })

  it.each([
    ['값이 없음', { fromPreSpec: undefined }],
    ['준비 칸으로 옮김', { stage: 'PREP' }],
    ['포기', { gaveUpAt: '2026-12-07T10:00:00+09:00' }],
    ['마감 지남', { closed: true }],
    ['취소', { canceled: true }],
  ])('%s이면 줄이 없다', (_label, over) => {
    expect(
      mountBanner([item(over)])
        .find('.linked-banner')
        .exists(),
    ).toBe(false)
  })
})
