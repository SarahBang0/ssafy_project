import { beforeEach, describe, expect, it } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import BidDetailHeader from '@/components/BidDetailHeader.vue'
import { BID_DETAIL_MOCK } from '@/api/mocks/bidDetail'

let router

beforeEach(async () => {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids', component: { template: '<div />' } },
      { path: '/bids/:bidNo', component: { template: '<div />' } },
    ],
  })
  router.push('/bids/R26BK01736987')
  await router.isReady()
})

function mountHeader(overrides = {}) {
  return mount(BidDetailHeader, {
    props: { bid: { ...BID_DETAIL_MOCK, ...overrides } },
    global: { plugins: [router] },
  })
}

const badgeTexts = (wrapper) =>
  wrapper.findAll('.bid-detail-header__badges .v-chip').map((chip) => chip.text())

describe('BidDetailHeader', () => {
  it('경로 줄: 「공고 검색」은 /bids 링크이고 「공고 상세」는 링크가 아닌 글자다', () => {
    const wrapper = mountHeader()

    const nav = wrapper.find('nav[aria-label="경로"]')
    const links = nav.findAll('a')
    expect(links).toHaveLength(1)
    expect(links[0].text()).toBe('공고 검색')
    expect(links[0].attributes('href')).toBe('/bids')
    expect(nav.text()).toContain('공고 상세')
  })

  it('배지는 변경공고·협상·차수 순서다', () => {
    expect(badgeTexts(mountHeader())).toEqual(['변경공고', '협상', '차수 001 (최신)'])
  })

  it('noticeKind가 null이면 그 칩이 없고, isNegotiation이 false면 「협상」이 없다', () => {
    expect(badgeTexts(mountHeader({ noticeKind: null }))).toEqual(['협상', '차수 001 (최신)'])
    expect(badgeTexts(mountHeader({ isNegotiation: false }))).toEqual([
      '변경공고',
      '차수 001 (최신)',
    ])
  })

  it('CANCELED면 맨 앞에 빨간 「취소됨」이 있고, ACTIVE·그 밖의 값이면 없다', () => {
    const canceled = mountHeader({ status: 'CANCELED' })
    expect(badgeTexts(canceled)[0]).toBe('취소됨')
    expect(canceled.find('.bid-detail-header__badges .v-chip').classes()).toContain('bg-error')

    expect(badgeTexts(mountHeader({ status: 'ACTIVE' }))).not.toContain('취소됨')
    expect(badgeTexts(mountHeader({ status: 'UNKNOWN' }))).not.toContain('취소됨')
  })

  it('제목은 h1에 그대로, 그 아래 수요기관이 보이고 null이면 그 줄이 없다', () => {
    const wrapper = mountHeader()
    expect(wrapper.find('h1').text()).toBe('국세청 AI 시스템 구축 ISMP 수립')
    expect(wrapper.find('.bid-detail-header__agency').text()).toBe('국세청')

    const noAgency = mountHeader({ demandAgencyName: null })
    expect(noAgency.find('.bid-detail-header__agency').exists()).toBe(false)
  })

  it('기준 시각 칩은 「12월 3일 10:00 기준」이고 collectedAt이 null이면 없다', () => {
    expect(mountHeader().find('.bid-detail-header__collected').text()).toBe('12월 3일 10:00 기준')
    expect(mountHeader({ collectedAt: null }).find('.bid-detail-header__collected').exists()).toBe(
      false,
    )
  })

  it('watched false면 빈 하트·「찜하기」, true면 찬 하트·「찜함」이다', () => {
    const off = mountHeader({ watched: false }).find('.bid-detail-header__watch')
    expect(off.text()).toBe('찜하기')
    expect(off.find('.mdi-heart-outline').exists()).toBe(true)
    expect(off.find('.mdi-heart').exists()).toBe(false)

    const on = mountHeader({ watched: true }).find('.bid-detail-header__watch')
    expect(on.text()).toBe('찜함')
    expect(on.find('.mdi-heart').exists()).toBe(true)
    expect(on.find('.mdi-heart-outline').exists()).toBe(false)
  })

  it('찜을 누르면 toggle-watch가 공고번호와 함께 한 번 올라오고 경로는 그대로다', async () => {
    const wrapper = mountHeader()

    await wrapper.find('.bid-detail-header__watch').trigger('click')
    await flushPromises()

    expect(wrapper.emitted('toggle-watch')).toEqual([['R26BK01736987']])
    expect(router.currentRoute.value.path).toBe('/bids/R26BK01736987')
  })

  it('원문 버튼은 detailUrl을 새 탭 링크로 연다', () => {
    const wrapper = mountHeader()

    const link = wrapper.find('a.bid-detail-header__source')
    expect(link.text()).toBe('나라장터 원문 보기 (새 탭)')
    expect(link.attributes('href')).toBe(BID_DETAIL_MOCK.detailUrl)
    expect(link.attributes('target')).toBe('_blank')
    expect(link.attributes('rel')).toContain('noopener')
    expect(link.attributes('rel')).toContain('noreferrer')
    expect(wrapper.text()).not.toContain('원문 링크가 없어요')
  })

  it('대문자 HTTPS://로 시작하는 주소도 링크다', () => {
    const url = 'HTTPS://WWW.G2B.GO.KR/x'
    const link = mountHeader({ detailUrl: url }).find('a.bid-detail-header__source')

    expect(link.attributes('href')).toBe(url)
  })

  it.each([[null], ['javascript:alert(1)'], [' https://www.g2b.go.kr/x']])(
    'detailUrl이 %j면 버튼이 비활성이고 「원문 링크가 없어요」가 보인다',
    (detailUrl) => {
      const wrapper = mountHeader({ detailUrl })

      expect(wrapper.find('a.bid-detail-header__source').exists()).toBe(false)
      const button = wrapper.find('.bid-detail-header__source')
      expect(button.attributes('href')).toBeUndefined()
      expect(button.attributes('disabled')).toBeDefined()
      expect(wrapper.find('.bid-detail-header__no-source').text()).toBe('원문 링크가 없어요')
    },
  )
})
