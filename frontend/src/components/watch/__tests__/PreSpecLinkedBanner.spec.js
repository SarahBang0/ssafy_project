import { RouterLinkStub, mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import PreSpecLinkedBanner from '@/components/watch/PreSpecLinkedBanner.vue'
import bannerSource from '@/components/watch/PreSpecLinkedBanner.vue?raw'

// FR-DATA-10.7 찜 목록의 「본공고가 올라왔습니다」 줄. 07 WatchItem 모양 그대로 (서버 #964, FR-DATA-10.5)
const closeAt = '2026-12-20T17:00:00+09:00'
const item = (over = {}) => ({
  watchId: 1,
  targetType: 'BID',
  bid: {
    bidNoticeNo: 'R26BK01',
    bidNoticeOrd: '000',
    title: '스마트 민원 안내 시스템 구축',
    demandAgencyName: '○○광역시',
    estimatedPrice: 120000000,
    budgetAmount: null,
    closeAt,
    watched: true,
  },
  preSpec: null,
  memo: null,
  stage: 'NOTICE',
  gaveUpAt: null,
  closeAt,
  closed: false,
  canceled: false,
  fromPreSpec: true,
  ...over,
})
const preSpecItem = {
  watchId: 3,
  targetType: 'PRE_SPEC',
  bid: null,
  preSpec: { preSpecNo: 'R26BD01', title: '찜한 사전규격', opinionCloseAt: closeAt, watched: true },
  memo: null,
  stage: 'PRE_SPEC',
  gaveUpAt: null,
  closeAt,
  closed: false,
  canceled: false,
  fromPreSpec: false,
}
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

  it('하나면 「외 N건」이 없다', () => {
    const wrapper = mountBanner([item()])

    expect(wrapper.text()).toContain('「스마트 민원 안내 시스템 구축」')
    expect(wrapper.text()).not.toContain('외')
  })

  it('맨 앞이 아닌 찜·사전규격 찜은 건수에서 뺀다 (서버 순서의 첫 카드가 링크)', () => {
    const wrapper = mountBanner([
      item({ watchId: 9, bid: { bidNoticeNo: 'R26BK09', title: '첫 공고' } }),
      item({ watchId: 5, stage: 'PREP' }),
      item({ watchId: 4, fromPreSpec: false }),
      preSpecItem,
    ])

    expect(wrapper.text()).toContain('「첫 공고」')
    expect(wrapper.text()).not.toContain('외')
    expect(wrapper.findComponent(RouterLinkStub).props('to')).toBe('/bids/R26BK09')
  })

  it.each([
    ['넘어오지 않음(false)', { fromPreSpec: false }],
    ['값이 없음', { fromPreSpec: undefined }],
    ['공고 마감이 없음(null)', { closeAt: null }],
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

// FR-MYPAGE-01.12 (디자이너 검수): 첫 줄 「본공고가 올라왔습니다」, 다음 줄에 나머지
describe('PreSpecLinkedBanner 두 줄 (FR-MYPAGE-01.12)', () => {
  it('굵은 첫 줄은 「본공고가 올라왔습니다」 하나뿐이고 줄 나눔 클래스가 있으며, 「 · 」로 잇지 않는다', () => {
    const wrapper = mountBanner([item()])

    const lead = wrapper.find('strong')
    expect(lead.text()).toBe('본공고가 올라왔습니다')
    expect(lead.classes()).toContain('linked-banner__lead')
    expect(wrapper.text()).not.toContain('올라왔습니다 ·')
    expect(wrapper.text()).toContain('공고를 사전규격에서 입찰 공고로 옮겼습니다')
  })
})

// FR-MYPAGE-01.30 42번: NEW 칩은 상자의 세로 가운데
describe('PreSpecLinkedBanner NEW 배지 자리 (FR-MYPAGE-01.30)', () => {
  it('NEW 칩은 상자 바로 아래 첫 칸이고, 상자가 세로 가운데로 맞춘다', () => {
    const banner = mountBanner([item()]).find('.linked-banner')

    expect(banner.element.firstElementChild.textContent.trim()).toBe('NEW')
    const css = bannerSource.slice(bannerSource.indexOf('.linked-banner {'))
    const rule = css.slice(0, css.indexOf('}'))
    expect(rule).toContain('align-items: center')
  })
})

describe('PreSpecLinkedBanner 펼치기 (FR-MYPAGE-01.35)', () => {
  it('[1 · 3 · 5] 2건 이상이면 접힌 채로 시작하고, 펼치면 넘어온 공고가 모두 상세 링크로 나온다', async () => {
    const wrapper = mountBanner([
      item(),
      item({ watchId: 2, bid: { ...item().bid, bidNoticeNo: 'R26BK02', title: '둘째 공고' } }),
      item({ watchId: 3, stage: 'PREP' }),
    ])
    const toggle = wrapper.get('[data-testid="linked-toggle"]')
    const list = wrapper.get('[data-testid="linked-list"]')
    expect(toggle.text()).toBe('펼치기')
    expect(toggle.attributes('aria-expanded')).toBe('false')
    expect(toggle.attributes('aria-controls')).toBe(list.attributes('id'))
    expect(list.element.style.display).toBe('none')

    await toggle.trigger('click')

    expect(toggle.text()).toBe('접기')
    expect(toggle.attributes('aria-expanded')).toBe('true')
    expect(list.element.style.display).toBe('')
    expect(list.findAllComponents(RouterLinkStub).map((link) => link.props('to'))).toEqual([
      '/bids/R26BK01',
      '/bids/R26BK02',
    ])
    // 바뀜 알림은 문장에만 있고 목록은 들어 있지 않다
    expect(wrapper.get('[role="status"]').text()).not.toContain('둘째 공고')
  })

  it('[2] 1건이면 버튼과 목록이 없다', () => {
    const wrapper = mountBanner([item()])
    expect(wrapper.find('[data-testid="linked-toggle"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="linked-list"]').exists()).toBe(false)
  })
})
