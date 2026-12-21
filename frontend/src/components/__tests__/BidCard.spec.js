// FR-MYPAGE-01.10 (디자인 시안 v2): D-3 이내 칩 색이 빨강(error)에서 청록(secondary)으로 바뀌어 기대 클래스를 bg-secondary로 고침. 날수 경계 확인은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import BidCard from '@/components/BidCard.vue'

const NOW = new Date('2026-12-03T10:00:00+09:00')

const sampleBid = {
  bidNoticeNo: 'R26BK01774739',
  bidNoticeOrd: '000',
  title: '2026년 스마트 민원 안내 시스템 구축 용역',
  demandAgencyName: '○○광역시 ○○구',
  estimatedPrice: 120000000,
  budgetAmount: null,
  closeAt: '2026-12-03T17:00:00+09:00',
  noticeKind: '등록공고',
  isNegotiation: false,
  watched: false,
}

let router

beforeEach(async () => {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids/:bidNo', component: { template: '<div />' } },
    ],
  })
  router.push('/')
  await router.isReady()
})

afterEach(() => {
  vi.useRealTimers()
})

function mountCard(bidOverrides = {}, props = {}) {
  return mount(BidCard, {
    props: { bid: { ...sampleBid, ...bidOverrides }, now: NOW, ...props },
    global: { plugins: [router] },
  })
}

describe('BidCard', () => {
  it('now를 주지 않으면 현재 시각으로 D-day와 마감 줄을 만든다', () => {
    vi.useFakeTimers()
    vi.setSystemTime(new Date('2026-12-03T10:00:00+09:00'))
    const wrapper = mount(BidCard, {
      props: { bid: { ...sampleBid, closeAt: '2026-12-04T10:00:00+09:00' } },
      global: { plugins: [router] },
    })

    expect(wrapper.text()).toContain('D-1')
    expect(wrapper.text()).toContain('마감 12/04 (금) 10:00')
  })

  it('공고명·수요기관·금액 줄·마감 줄을 보여 준다', () => {
    const wrapper = mountCard()

    expect(wrapper.text()).toContain('2026년 스마트 민원 안내 시스템 구축 용역')
    expect(wrapper.text()).toContain('○○광역시 ○○구')
    expect(wrapper.text()).toContain('추정가격 1억 2,000만원')
    expect(wrapper.text()).toContain('마감 12/03 (목) 17:00')
  })

  it.each([
    ['2026-12-03T17:00:00+09:00', 'D-day'],
    ['2026-12-04T10:00:00+09:00', 'D-1'],
    ['2026-12-03T09:59:00+09:00', '마감'],
  ])('마감 %s이면 D-day 배지는 「%s」다', (closeAt, expected) => {
    const wrapper = mountCard({ closeAt })

    const chips = wrapper.findAll('.v-chip').map((chip) => chip.text())
    expect(chips).toContain(expected)
  })

  // 마감 임박 = D-3 이내 (BID.md FR-BID-01 정한 것 2번). 홈 「마감 임박」 기준이 바뀌면 여기도 바뀐다.
  it.each([
    ['2026-12-03T17:00:00+09:00', 'D-day', 'bg-secondary'],
    ['2026-12-06T10:00:00+09:00', 'D-3', 'bg-secondary'],
    ['2026-12-07T10:00:00+09:00', 'D-4', 'text-primary'],
    ['2026-12-03T09:59:00+09:00', '마감', 'text-grey'],
  ])(
    '마감 %s이면 「%s」 배지에 %s 클래스가 붙는다 (D-3 이내만 청록)',
    (closeAt, label, colorClass) => {
      const wrapper = mountCard({ closeAt })

      const ddayChip = wrapper.findAll('.v-chip')[0]
      expect(ddayChip.text()).toBe(label)
      expect(ddayChip.classes()).toContain(colorClass)
    },
  )

  it('closeAt이 null이면 D-day 배지는 없고 「마감일 미정」이 보인다', () => {
    const wrapper = mountCard({ closeAt: null })

    const chips = wrapper.findAll('.v-chip').map((chip) => chip.text())
    // FR-BID-03.24 (#1588): 등록공고는 칩이 없어져 기대 칩 목록에서 뺐다
    expect(chips).toEqual([])
    expect(wrapper.text()).toContain('마감일 미정')
  })

  // FR-BID-03.24 (#1588): 종류 배지는 상세와 같은 이름(변경공고 → 「변경된 공고」, 등록공고는 없음)이라 기대 글자를 고쳤다
  it('종류 배지는 상세와 같은 이름이고 null이면 배지가 없다', () => {
    // FR-BID-03.26 (#1696): 칩이 UiChip이 되어 선택자를 넓힘 (기대값 그대로)
    const chipSelector = '.v-chip, .ui-chip'
    const withKind = mountCard({ noticeKind: '변경공고' })
    expect(withKind.findAll(chipSelector).map((chip) => chip.text())).toContain('변경된 공고')

    const withoutKind = mountCard({ noticeKind: null })
    expect(withoutKind.findAll(chipSelector).map((chip) => chip.text())).toEqual(['D-day'])
  })

  // FR-BID-03.24 (#1588): 「협상」 → 「협상 계약」
  it('「협상 계약」 배지는 isNegotiation이 true일 때만 보인다', () => {
    const negotiation = mountCard({ isNegotiation: true })
    // FR-BID-03.26 (#1696): 협상 칩이 UiChip이 되어 선택자를 넓힘 (기대값 그대로)
    expect(negotiation.findAll('.v-chip, .ui-chip').map((chip) => chip.text())).toContain(
      '협상 계약',
    )

    const normal = mountCard({ isNegotiation: false })
    expect(normal.text()).not.toContain('협상')
  })

  it('demandAgencyName이 null이면 수요기관 줄이 없다', () => {
    const wrapper = mountCard({ demandAgencyName: null })

    expect(wrapper.find('.bid-card__agency').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('○○광역시')
  })

  it('공고명은 /bids/<bidNoticeNo>로 가는 링크이고 누르면 그 경로로 이동한다', async () => {
    const wrapper = mountCard()

    const link = wrapper.find('a')
    expect(link.attributes('href')).toBe('/bids/R26BK01774739')
    expect(link.text()).toBe('2026년 스마트 민원 안내 시스템 구축 용역')

    await link.trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.path).toBe('/bids/R26BK01774739')
  })

  it('watched가 false면 빈 하트·「찜하기」, true면 찬 하트·「찜 해제」다', () => {
    const notWatched = mountCard({ watched: false })
    const emptyButton = notWatched.find('button[aria-label="찜하기"]')
    expect(emptyButton.exists()).toBe(true)
    expect(emptyButton.find('svg.lucide-heart[fill="none"]').exists()).toBe(true)
    expect(emptyButton.find('svg.lucide-heart[fill="currentColor"]').exists()).toBe(false)

    const watched = mountCard({ watched: true })
    const filledButton = watched.find('button[aria-label="찜 해제"]')
    expect(filledButton.exists()).toBe(true)
    expect(filledButton.find('svg.lucide-heart[fill="currentColor"]').exists()).toBe(true)
    expect(filledButton.find('svg.lucide-heart[fill="none"]').exists()).toBe(false)
  })

  it('하트를 누르면 toggle-watch가 bidNoticeNo와 함께 한 번 올라오고 경로는 그대로다', async () => {
    const wrapper = mountCard()

    await wrapper.find('button[aria-label="찜하기"]').trigger('click')
    await flushPromises()

    expect(wrapper.emitted('toggle-watch')).toEqual([['R26BK01774739']])
    expect(router.currentRoute.value.path).toBe('/')
  })
})

// FR-WATCH-01.7 하트 표시 props (watched·watchBusy·watchMessage). 하트 동작은 부모(목록)가 하고, 카드는 그리기만 한다.
describe('FR-WATCH-01.7 BidCard 하트 표시', () => {
  const place = (wrapper) => wrapper.find('[data-testid="watch-message"]')
  // 자리가 없으면 (기능 미구현) 빈 래퍼 오류 대신 이유가 드러나게 실패한다
  const placed = (wrapper) => {
    expect(
      place(wrapper).exists(),
      '하트 옆 문구 자리(data-testid="watch-message")가 있어야 한다',
    ).toBe(true)
    return place(wrapper)
  }
  const heart = (wrapper) => wrapper.find('.bid-card__heart')

  it('[3] watched prop이 true면 bid.watched가 false여도 찬 하트·「찜 해제」로 그린다', () => {
    const wrapper = mountCard({ watched: false }, { watched: true })

    const button = heart(wrapper)
    expect(button.attributes('aria-label')).toBe('찜 해제')
    expect(button.find('svg.lucide-heart[fill="currentColor"]').exists()).toBe(true)
    expect(button.find('svg.lucide-heart[fill="none"]').exists()).toBe(false)
  })

  it('[3] watched prop이 false면 bid.watched가 true여도 빈 하트·「찜하기」로 그린다', () => {
    const wrapper = mountCard({ watched: true }, { watched: false })

    const button = heart(wrapper)
    expect(button.attributes('aria-label')).toBe('찜하기')
    expect(button.find('svg.lucide-heart[fill="none"]').exists()).toBe(true)
    expect(button.find('svg.lucide-heart[fill="currentColor"]').exists()).toBe(false)
  })

  it('[3] watched prop을 주지 않으면 bid.watched를 따른다 (true)', () => {
    const wrapper = mountCard({ watched: true })

    expect(heart(wrapper).attributes('aria-label')).toBe('찜 해제')
  })

  it('[7] watchBusy가 true면 하트 버튼이 aria-busy="true"다', () => {
    const wrapper = mountCard({}, { watchBusy: true })

    expect(heart(wrapper).attributes('aria-busy')).toBe('true')
  })

  it('[7] watchBusy를 주지 않으면 하트 버튼은 aria-busy="true"가 아니다', () => {
    const wrapper = mountCard()

    expect(heart(wrapper).attributes('aria-busy')).not.toBe('true')
  })

  it('[6] 문구가 없어도 aria-live="polite" 자리가 하트 옆에 늘 있고 비어 있다', () => {
    const wrapper = mountCard()

    expect(place(wrapper).exists()).toBe(true)
    expect(place(wrapper).attributes('aria-live')).toBe('polite')
    expect(place(wrapper).text()).toBe('')
  })

  it('[6] watchMessage가 null이어도 자리는 있고 비어 있다', () => {
    const wrapper = mountCard({}, { watchMessage: null })

    expect(placed(wrapper).attributes('aria-live')).toBe('polite')
    expect(placed(wrapper).text()).toBe('')
  })

  it('[4] watchMessage를 주면 그 자리에 문구가 보인다', () => {
    const wrapper = mountCard({}, { watchMessage: '찜하지 못했어요' })

    expect(placed(wrapper).text()).toBe('찜하지 못했어요')
    expect(placed(wrapper).attributes('aria-live')).toBe('polite')
  })

  it('[4] watchMessage가 null로 바뀌면 문구가 사라지고 자리는 남는다', async () => {
    const wrapper = mountCard({}, { watchMessage: '찜하지 못했어요' })

    await wrapper.setProps({ watchMessage: null })

    expect(placed(wrapper).exists()).toBe(true)
    expect(placed(wrapper).text()).toBe('')
  })
})

describe('FR-MATCH-01.14 BidCard 「N개 일치」 칩', () => {
  // FR-BID-03.26 (#1696): 협상 칩이 UiChip이 되어 선택자를 넓힘 (기대값 그대로)
  const chipTexts = (wrapper) => wrapper.findAll('.v-chip, .ui-chip').map((chip) => chip.text())

  it('[6] score 2이면 협상 칩 뒤에 「2개 일치」 칩이 있다 (D-day · 공고 종류 · 협상 · 일치)', () => {
    const wrapper = mountCard({ isNegotiation: true }, { score: 2 })

    // FR-BID-03.24 (#1588): 등록공고 칩 없음 · 「협상 계약」
    expect(chipTexts(wrapper)).toEqual(['D-day', '협상 계약', '2개 일치'])
  })

  it.each([[0], [null], [undefined]])('[6] score가 %s이면 칩이 없다 (D-74)', (score) => {
    const wrapper = mountCard({}, { score })

    expect(wrapper.text()).not.toContain('개 일치')
  })

  it('[7] score를 안 주면 칩이 없다', () => {
    expect(chipTexts(mountCard({ isNegotiation: true }))).toEqual(['D-day', '협상 계약'])
  })
})

describe('FR-BID-03.24 홈 카드 칩 이름 (#1588)', () => {
  // FR-BID-03.26 (#1696): 협상 칩이 UiChip이 되어 선택자를 넓힘 (기대값 그대로)
  const chipTexts = (wrapper) => wrapper.findAll('.v-chip, .ui-chip').map((chip) => chip.text())

  it.each([
    ['등록공고', []],
    ['변경공고', ['변경된 공고']],
    ['재공고', ['다시 낸 공고']],
    ['취소공고', ['취소된 공고']],
    [null, []],
  ])('[4] 공고 종류 %s → 칩 %j (상세와 같은 이름)', (noticeKind, expected) => {
    const texts = chipTexts(mountCard({ noticeKind, isNegotiation: false })).filter(
      (text) => text !== 'D-day',
    )
    expect(texts).toEqual(expected)
  })

  it('[4] 협상이면 「협상 계약」, 아니면 협상 칩이 없다', () => {
    expect(chipTexts(mountCard({ isNegotiation: true }))).toContain('협상 계약')
    expect(chipTexts(mountCard({ isNegotiation: false })).join()).not.toContain('협상')
  })
})

// FR-BID-03.26 (#1696): 「협상 계약」 배지는 게시판 분류 배지와 같은 UiChip soft다
describe('FR-BID-03.26 홈 카드 협상 배지 모양 (#1696)', () => {
  it('[5] 협상이면 「협상 계약」이 .ui-chip.ui-chip--soft이고 .v-chip이 아니다', () => {
    const wrapper = mountCard({ isNegotiation: true })

    const chip = wrapper.findAll('.ui-chip').find((el) => el.text() === '협상 계약')
    expect(chip).toBeDefined()
    expect(chip.classes()).toContain('ui-chip--soft')
    expect(wrapper.findAll('.v-chip').map((el) => el.text())).not.toContain('협상 계약')
  })
})

// FR-BID-03.26 (#1696): 공고 종류 칩 · 「변경됨」도 보조 배지다
describe('FR-BID-03.26 홈 카드 종류 칩 · 「변경됨」 모양 (#1696)', () => {
  it('[a] 종류 칩(변경된 공고)이 .ui-chip.ui-chip--soft이고 .v-chip이 아니다', () => {
    const wrapper = mountCard({ noticeKind: '변경공고' })

    const chip = wrapper.findAll('.ui-chip').find((el) => el.text() === '변경된 공고')
    expect(chip).toBeDefined()
    expect(chip.classes()).toContain('ui-chip--soft')
    expect(wrapper.findAll('.v-chip').map((el) => el.text())).not.toContain('변경된 공고')
  })

  it('[b] 「변경됨」 링크는 주소 · 글자 · aria-label이 그대로이고, 꾸밈 카드면 링크 없이 글자만 있다', () => {
    const link = mountCard({}, { changed: true }).get('a.bid-card__changed')
    expect(link.text()).toBe('변경됨')
    expect(link.attributes('aria-label')).toBe('변경됨, 변경 내역 보기')
    expect(link.attributes('href')).toContain('#bid-changes')

    const decorative = mountCard({}, { changed: true, decorative: true })
    expect(decorative.find('a.bid-card__changed').exists()).toBe(false)
    expect(decorative.get('span.bid-card__changed').text()).toBe('변경됨')
  })
})
