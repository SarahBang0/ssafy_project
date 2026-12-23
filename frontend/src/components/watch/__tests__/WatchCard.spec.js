import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { saveBidMemo } from '@/api/watches'
import WatchCard from '@/components/watch/WatchCard.vue'
import { useAuthStore } from '@/stores/auth'

// FR-WATCH-03.6 찜 카드 (docs/tdd/FR-WATCH-03/FR-WATCH-03.6.md 케이스 1~17·20~22, 18은 수동, 19는 BidCard.spec.js)
// 칩 찾기: 왼쪽 위 칩(취소됨·마감 지남·포기·보드 단계)은 data-testid="watch-chip" (그리는 순서대로),
// 오른쪽 위 마감 날수 칩은 data-testid="dday-chip" (DdayChip 루트).
vi.mock('@/api/watches', () => ({
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const NOW = new Date('2026-12-03T10:00:00+09:00')
const BID_NO = 'R26BK01774739'
const PRE_SPEC_NO = 'R26BD00271700'
const BID_TITLE = '2026년 스마트 민원 안내 시스템 구축 용역'

const bidItem = {
  watchId: 11,
  targetType: 'BID',
  bid: {
    bidNoticeNo: BID_NO,
    bidNoticeOrd: '000',
    title: BID_TITLE,
    demandAgencyName: '○○광역시 ○○구',
    estimatedPrice: 120000000,
    budgetAmount: null,
    closeAt: '2026-12-05T17:00:00+09:00',
    noticeKind: '등록공고',
    isNegotiation: false,
    watched: true,
  },
  preSpec: null,
  memo: '회의 전에 확인',
  stage: 'NOTICE',
  gaveUpAt: null,
  closeAt: '2026-12-05T17:00:00+09:00',
  closed: false,
  canceled: false,
  fromPreSpec: false,
}

const preSpecItem = {
  watchId: 12,
  targetType: 'PRE_SPEC',
  bid: null,
  preSpec: {
    preSpecNo: PRE_SPEC_NO,
    title: '○○센터 통합 유지관리 용역',
    demandAgencyName: '○○공사',
    budgetAmount: 88000000,
    opinionCloseAt: '2026-12-04T10:00:00+09:00',
    registeredAt: '2026-11-20T09:00:00+09:00',
    attachmentUrl: null,
    watched: true,
  },
  memo: null,
  stage: 'PRE_SPEC',
  gaveUpAt: null,
  closeAt: '2026-12-04T10:00:00+09:00',
  closed: false,
  canceled: false,
  fromPreSpec: false,
}

// 공고 찜: 공고 마감(closeAt)을 item·bid 양쪽에 같이 바꾼다
function makeBid(overrides = {}, bidOverrides = {}) {
  const closeAt = 'closeAt' in overrides ? overrides.closeAt : bidItem.closeAt
  return { ...bidItem, ...overrides, bid: { ...bidItem.bid, closeAt, ...bidOverrides } }
}

// 사전규격 찜: 의견 마감을 item.closeAt·preSpec.opinionCloseAt 양쪽에 같이 바꾼다
function makePreSpec(overrides = {}, preSpecOverrides = {}) {
  const closeAt = 'closeAt' in overrides ? overrides.closeAt : preSpecItem.closeAt
  return {
    ...preSpecItem,
    ...overrides,
    preSpec: { ...preSpecItem.preSpec, opinionCloseAt: closeAt, ...preSpecOverrides },
  }
}

let router
let wrapper

beforeEach(async () => {
  vi.resetAllMocks()
  useAuthStore().setLogin({ accessToken: 'access-token', member: { id: 1 } })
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
  wrapper?.unmount()
})

function mountCard(item = bidItem, options = {}) {
  wrapper = mount(WatchCard, {
    props: { item, now: NOW },
    global: { plugins: [router] },
    ...options,
  })
  return wrapper
}

const chipTexts = (w) => w.findAll('[data-testid="watch-chip"]').map((chip) => chip.text())
// FR-MYPAGE-01.14 (디자이너 검수 2차): 보드 단계 칩은 제목 위 칩 줄에서 왼쪽 칸으로 옮겨 따로 찾는다.
// 화면 읽기 글자 「보드: 」를 앞에 붙여 두어 칩 글자(text)는 예전과 같다.
const stageChip = (w) => w.find('[data-testid="watch-stage"]')
const ddayChip = (w) => w.find('[data-testid="dday-chip"]')
const buttonOf = (w, text) => w.findAll('button').find((b) => b.text().includes(text))

describe('FR-WATCH-03.6 WatchCard', () => {
  it('[1] 마감 전 공고 찜이면 보드 단계·D-day·제목 링크·정보 줄·메모 줄·찜 해제 버튼을 그린다', () => {
    const w = mountCard()

    // FR-MYPAGE-01.14: 단계 칩이 왼쪽 칸으로 옮겨 상태 칩 줄은 비고, 단계 칩을 따로 본다
    expect(chipTexts(w)).toEqual([])
    expect(stageChip(w).text()).toBe('보드: 공고')
    expect(ddayChip(w).text()).toBe('D-2')
    const link = w.find('a')
    expect(link.text()).toBe(BID_TITLE)
    expect(link.attributes('href')).toBe(`/bids/${BID_NO}`)
    expect(w.text()).toContain('○○광역시 ○○구')
    expect(w.text()).toContain('마감 12/05 (토) 17:00')
    expect(w.text()).toContain('추정가격 1억 2,000만원')
    expect(w.text()).toContain('메모: 회의 전에 확인')
    expect(buttonOf(w, '찜 해제')).toBeDefined()
  })

  it.each([
    ['PRE_SPEC', '보드: 사전규격'],
    ['NOTICE', '보드: 공고'],
    ['PREP', '보드: 준비'],
    ['BID', '보드: 투찰'],
    ['RESULT', '보드: 결과'],
  ])('[2] 단계가 %s이면 단계 칩 「%s」를 그린다', (stage, expected) => {
    const w = mountCard(makeBid({ stage }))

    // FR-MYPAGE-01.14: 단계 칩은 왼쪽 칸의 단계 색 칩으로 옮겼다 (글자는 같다)
    expect(chipTexts(w)).toEqual([])
    expect(stageChip(w).text()).toBe(expected)
  })

  it('[3] 취소된 공고면 「취소됨」 칩을 그리고 D-day 칩은 없으며 마감 줄은 그대로다', () => {
    const w = mountCard(makeBid({ canceled: true }))

    // FR-MYPAGE-01.14: 단계 칩은 왼쪽 칸으로 옮겨 따로 본다
    expect(chipTexts(w)).toEqual(['취소됨'])
    expect(stageChip(w).text()).toBe('보드: 공고')
    expect(ddayChip(w).exists()).toBe(false)
    expect(w.text()).toContain('마감 12/05 (토) 17:00')
  })

  it('[4] 마감이 지난 찜이면 「마감 지남」 칩과 「마감」 D-day 칩을 그린다', () => {
    const w = mountCard(makeBid({ closed: true, closeAt: '2026-12-02T18:00:00+09:00' }))

    // FR-MYPAGE-01.14: 단계 칩은 왼쪽 칸으로 옮겨 따로 본다
    expect(chipTexts(w)).toEqual(['마감 지남'])
    expect(stageChip(w).text()).toBe('보드: 공고')
    expect(ddayChip(w).text()).toBe('마감')
  })

  it('[5] 포기한 찜이면 「포기」와 「보드에서 빠짐」 칩을 그리고 보드 단계 칩은 없다', () => {
    const w = mountCard(makeBid({ gaveUpAt: '2026-12-01T09:00:00+09:00' }))

    expect(chipTexts(w)).toEqual(['포기', '보드에서 빠짐'])
    expect(stageChip(w).exists()).toBe(false)
  })

  // FR-MYPAGE-01.22 수용 기준 4(3차 시안): 「포기」가 「마감 지남」 앞으로 바뀌어 기대 순서를 고침
  it('[6] 취소·포기·마감 지남이 모두 해당하면 세 칩을 이 순서로 그린다', () => {
    const w = mountCard(
      makeBid({
        canceled: true,
        closed: true,
        gaveUpAt: '2026-12-01T09:00:00+09:00',
        closeAt: '2026-12-02T18:00:00+09:00',
      }),
    )

    expect(chipTexts(w)).toEqual(['취소됨', '포기', '마감 지남', '보드에서 빠짐'])
  })

  it('[7] 마감 정각이면 D-day 칩은 「D-day」다', () => {
    const w = mountCard(makeBid({ closeAt: '2026-12-03T10:00:00+09:00' }))

    expect(ddayChip(w).text()).toBe('D-day')
  })

  it('[8] closeAt이 null이면 D-day 칩은 없고 「마감일 미정」이 보인다', () => {
    const w = mountCard(makeBid({ closeAt: null }))

    expect(ddayChip(w).exists()).toBe(false)
    expect(w.text()).toContain('마감일 미정')
  })

  it('[9] 추정가격·배정예산이 모두 없으면 「금액 미공개」가 보인다', () => {
    const w = mountCard(makeBid({}, { estimatedPrice: null, budgetAmount: null }))

    expect(w.text()).toContain('금액 미공개')
  })

  it('[10] 사전규격 찜이면 「사업명 (사전규격)」을 상세 링크로 그리고 의견 마감·배정예산을 보인다', () => {
    const w = mountCard(preSpecItem)

    expect(w.text()).toContain('○○센터 통합 유지관리 용역 (사전규격)')
    // FR-PRESPEC-01: 사전규격 상세 화면이 생겨 링크가 됐다
    expect(w.find('h3 a').exists()).toBe(true)
    expect(w.text()).toContain('○○공사')
    expect(w.text()).toContain('의견 마감 12/04 (금)')
    expect(w.text()).toContain('배정예산 8,800만원')
    // FR-MYPAGE-01.14: 단계 칩은 왼쪽 칸으로 옮겨 따로 본다
    expect(chipTexts(w)).toEqual([])
    expect(stageChip(w).text()).toBe('보드: 사전규격')
  })

  it.each([
    ['2026-12-04T10:00:00+09:00', '의견 D-1'],
    ['2026-12-03T17:00:00+09:00', '의견 D-day'],
    ['2026-12-03T09:59:00+09:00', '의견 마감'],
  ])('[10] 의견 마감이 %s이면 D-day 칩은 「%s」다', (closeAt, expected) => {
    const w = mountCard(makePreSpec({ closeAt }))

    expect(ddayChip(w).text()).toBe(expected)
  })

  it('[21] 사전규격 배정예산이 없으면 「금액 미공개」가 보인다 (기존 카드와 같은 글자)', () => {
    const w = mountCard(makePreSpec({}, { budgetAmount: null }))

    expect(w.text()).toContain('금액 미공개')
    expect(w.text()).not.toContain('배정예산')
  })

  it.each([
    ['공고 찜', () => bidItem, '○○광역시 ○○구 · 마감 12/05 (토) 17:00 · 추정가격 1억 2,000만원'],
    ['사전규격 찜', () => preSpecItem, '○○공사 · 의견 마감 12/04 (금) · 배정예산 8,800만원'],
    [
      '수요기관이 없는 공고 찜',
      () => makeBid({}, { demandAgencyName: null }),
      '마감 12/05 (토) 17:00 · 추정가격 1억 2,000만원',
    ],
  ])(
    '[22] %s의 정보 줄은 수요기관 · 마감 · 금액을 한 줄로 잇는다 (와이어프레임 10)',
    (_label, makeItem, expected) => {
      const w = mountCard(makeItem())

      expect(w.find('[data-testid="watch-info"]').text()).toBe(expected)
    },
  )

  it('[11] 의견 마감이 null이면 D-day 칩은 없고 「마감일 미정」이 보인다', () => {
    const w = mountCard(makePreSpec({ closeAt: null }))

    expect(ddayChip(w).exists()).toBe(false)
    expect(w.text()).toContain('마감일 미정')
  })

  it('[12] 「♥ 찜 해제」를 누르면 item과 함께 unwatch 이벤트를 올린다', async () => {
    const w = mountCard()

    await buttonOf(w, '찜 해제').trigger('click')

    expect(w.emitted('unwatch')).toEqual([[bidItem]])
  })

  it('[13] 메모를 저장하면 저장된 메모와 함께 memo-saved 이벤트를 올린다', async () => {
    saveBidMemo.mockResolvedValueOnce({ memo: '새 메모' })
    const w = mountCard()

    await w
      .findAll('button')
      .find((b) => b.text() === '수정')
      .trigger('click')
    await w.find('textarea').setValue('새 메모')
    await w
      .findAll('button')
      .find((b) => b.text() === '저장')
      .trigger('click')
    await flushPromises()

    expect(saveBidMemo).toHaveBeenCalledWith(BID_NO, '새 메모')
    expect(w.emitted('memo-saved')).toEqual([['새 메모']])
  })

  it('[13] 메모를 저장하다 찜이 없다(404)고 하면 watch-gone 이벤트를 올린다', async () => {
    saveBidMemo.mockRejectedValueOnce(
      new ApiError({ code: 'WATCH_NOT_FOUND', message: '찜 없음', status: 404 }),
    )
    const w = mountCard()

    await w
      .findAll('button')
      .find((b) => b.text() === '수정')
      .trigger('click')
    await w
      .findAll('button')
      .find((b) => b.text() === '저장')
      .trigger('click')
    await flushPromises()

    expect(w.emitted('watch-gone')).toHaveLength(1)
    expect(w.emitted('memo-saved')).toBeUndefined()
  })

  it('[14] 「보드로」·「포기 되돌리기」는 그리지 않는다', () => {
    const w = mountCard(makeBid({ gaveUpAt: '2026-12-01T09:00:00+09:00' }))

    expect(w.text()).toContain('포기') // 카드가 그려진 뒤의 확인이다 (빈 화면이면 아래가 저절로 통과하므로)
    expect(w.text()).not.toContain('보드로')
    expect(w.text()).not.toContain('포기 되돌리기')
  })

  // FR-MYPAGE-01.22로 바뀜: actions 슬롯은 하트보다 앞이 아니라 아래 줄 오른쪽 끝(「상세 보기 ›」 자리)에 그린다
  it('[15] actions 슬롯 내용을 아래 줄 오른쪽 끝(「상세 보기 ›」 자리)에 그린다', () => {
    const w = mountCard(bidItem, {
      slots: { actions: '<button data-testid="slot-action">보드로</button>' },
    })

    const bottom = w.get('.watch-card__bottom')
    expect(bottom.find('[data-testid="slot-action"]').exists()).toBe(true)
    expect(bottom.text()).not.toContain('상세 보기')
    expect(w.get('.watch-card__top').find('[data-testid="slot-action"]').exists()).toBe(false)
  })

  it('[16] 모든 칩과 버튼에 글자가 있다 (색만으로 전하지 않음)', () => {
    const w = mountCard(
      makeBid({ canceled: true, closed: true, gaveUpAt: '2026-12-01T09:00:00+09:00' }),
    )

    const chips = w
      .findAll('.v-chip, .watch-card__chip, .watch-card__stage')
      .map((chip) => chip.text().trim())
    const buttons = w.findAll('button').map((button) => button.text().trim())
    expect(chips.length).toBeGreaterThan(0)
    expect(chips.every((text) => text !== '')).toBe(true)
    expect(buttons.length).toBeGreaterThan(0)
    expect(buttons.every((text) => text !== '')).toBe(true)
  })

  // FR-MYPAGE-01.22로 바뀜: 테두리 칩(v-chip 빨강 · 회색)이 칩 모양(취소됨 · 포기 = 빨강 계열 바탕, 나머지 = 회색 바탕)으로
  it.each([
    ['취소됨', 'watch-card__chip--danger'],
    ['마감 지남', 'watch-card__chip--mute'],
    ['포기', 'watch-card__chip--danger'],
    ['보드에서 빠짐', 'watch-card__chip--mute'],
  ])('[20] 취소·마감 지남·포기가 모두 해당하면 「%s」 칩은 %s 모양이다', (text, colorClass) => {
    const w = mountCard(
      makeBid({
        canceled: true,
        closed: true,
        gaveUpAt: '2026-12-01T09:00:00+09:00',
        closeAt: '2026-12-02T18:00:00+09:00',
      }),
    )

    const chip = w.findAll('[data-testid="watch-chip"]').find((c) => c.text() === text)
    expect(chip.classes()).toContain(colorClass)
  })

  // FR-MYPAGE-01.14 (디자이너 검수 2차): 단계 색(청록이 짙을수록 마감에 가까움) → FR-MYPAGE-01.22: 모든 단계가 같은 --teal-50 칩(글자만 다르다)
  it.each([
    ['PRE_SPEC', '사전규격'],
    ['NOTICE', '공고'],
    ['PREP', '준비'],
    ['BID', '투찰'],
    ['RESULT', '결과'],
  ])('[20] 포기가 아니면 단계 %s 칩은 「%s」 글자의 단계 칩이다', (stage, label) => {
    const w = mountCard(makeBid({ stage }))

    expect(stageChip(w).classes()).toContain('watch-card__stage')
    expect(stageChip(w).text()).toBe(`보드: ${label}`)
  })

  it('[17] 긴 제목은 제목 요소가 줄바꿈을 막지 않는다 (text-truncate·text-no-wrap 없음)', () => {
    const longTitle = '매우 긴 공고명 '.repeat(20).trim()
    const w = mountCard(makeBid({}, { title: longTitle }))

    const link = w.find('a')
    expect(link.text()).toBe(longTitle)
    const titleClasses = [link.classes(), [...link.element.parentElement.classList]].flat()
    expect(titleClasses).not.toContain('text-truncate')
    expect(titleClasses).not.toContain('text-no-wrap')
  })

  it('[FR-DATA-10.7] fromPreSpec이 true면 회색 「사전규격에서 넘어옴」 칩을 그린다', () => {
    const w = mountCard(makeBid({ fromPreSpec: true }))

    // FR-MYPAGE-01.14: 보드 단계 칩이 왼쪽 칸으로 옮겨 칩 줄에는 이 칩만 남는다
    expect(chipTexts(w)).toEqual(['사전규격에서 넘어옴'])
    expect(stageChip(w).text()).toBe('보드: 공고')
    const chip = w.findAll('[data-testid="watch-chip"]')[0]
    expect(chip.classes()).toContain('watch-card__chip--mute')
  })

  it('[FR-DATA-10.7] 포기·마감 지남이어도 fromPreSpec이 true면 칩은 남는다 (서버 값 true 그대로)', () => {
    const w = mountCard(makeBid({ fromPreSpec: true, gaveUpAt: '2026-12-01T09:00:00+09:00' }))

    expect(chipTexts(w)).toContain('사전규격에서 넘어옴')
  })

  it('[FR-DATA-10.7] fromPreSpec이 false면 「사전규격에서 넘어옴」 칩이 없다', () => {
    expect(chipTexts(mountCard(makeBid({ fromPreSpec: false })))).not.toContain(
      '사전규격에서 넘어옴',
    )
  })

  it('[BUG-615] 입찰 공고 제목 링크는 watch-card__link 클래스로 검색 카드처럼 검정·밑줄 없이 보인다', () => {
    const w = mountCard()

    const link = w.find('a')
    expect(link.attributes('href')).toBe(`/bids/${BID_NO}`)
    expect(link.classes()).toContain('watch-card__link')
  })
})

// FR-MYPAGE-01.14 (디자이너 검수 2차, 시안 377:5813): 오른쪽 체크리스트 진행 막대
describe('FR-MYPAGE-01.14 WatchCard 체크리스트 막대', () => {
  it('checklist를 주면 「체크리스트 2/4」와 50% 막대를 그린다', () => {
    const w = mountCard(bidItem, {
      props: { item: bidItem, now: NOW, checklist: { done: 2, total: 4 } },
    })

    const box = w.find('[data-testid="watch-checklist"]')
    expect(box.text()).toContain('체크리스트 2/4')
    // FR-MYPAGE-01.35: 글자와 막대가 창을 여는 한 버튼이라 막대는 장식이고, 진행은 버튼 이름 「체크리스트 2/4」로 읽힌다
    expect(box.element.tagName).toBe('BUTTON')
    expect(box.find('.watch-card__bar').attributes('aria-hidden')).toBe('true')
    expect(box.find('.watch-card__bar-fill').attributes('style')).toContain('width: 50%')
  })

  it('전체가 0이면 0% 막대, checklist가 없으면(포기 · 보드 못 받음) 막대가 없다', () => {
    const zero = mountCard(bidItem, {
      props: { item: bidItem, now: NOW, checklist: { done: 0, total: 0 } },
    })
    expect(zero.find('.watch-card__bar-fill').attributes('style')).toContain('width: 0%')

    const none = mountCard()
    expect(none.find('[data-testid="watch-checklist"]').exists()).toBe(false)
  })
})
