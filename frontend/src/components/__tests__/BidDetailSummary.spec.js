import process from 'node:process'
import { afterAll, beforeAll, describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import BidDetailSummary from '@/components/BidDetailSummary.vue'
import { BID_DETAIL_MOCK } from '@/api/mocks/bidDetail'

// FR-BID-03.9 공고 상세 4칸 (체크리스트 1~10, 11번은 사람이 화면으로 확인)

// 현재 시각: 2026-12-03 10:00 KST (목)
const NOW = new Date('2026-12-03T10:00:00+09:00')

function mountSummary(overrides = {}) {
  return mount(BidDetailSummary, {
    props: { bid: { ...BID_DETAIL_MOCK, ...overrides }, now: NOW },
  })
}

function cell(wrapper, index) {
  const c = wrapper.findAll('.bid-detail-summary__cell')[index]
  return {
    label: c.find('.bid-detail-summary__label').text(),
    value: c.find('.bid-detail-summary__value'),
  }
}

// FR-BID-03.16 (디자이너 검수 2차): 3칸 × 2줄로 바뀌어 칸 번호만 옮겼다 (입찰 방식 · 기준 시각이 새로 들어옴)
const AMOUNT = 0
const BUDGET = 1
const METHOD = 2
const CLOSE = 3
const OPEN = 4
const COLLECTED = 5

// 실행 환경 시간대가 UTC여도 KST여도 같은 글자가 나와야 한다 (FR-BID-03 정한 것 18번)
describe.each(['UTC', 'Asia/Seoul'])('실행 환경 시간대 %s', (tz) => {
  const originalTz = process.env.TZ

  beforeAll(() => {
    process.env.TZ = tz
  })

  afterAll(() => {
    if (originalTz === undefined) {
      delete process.env.TZ
    } else {
      process.env.TZ = originalTz
    }
  })

  it(`[시간대 확인] 실행 환경 시간대가 ${tz}로 바뀌어 있다`, () => {
    const expectedOffset = tz === 'UTC' ? 0 : -540
    expect(new Date('2026-12-03T00:00:00Z').getTimezoneOffset()).toBe(expectedOffset)
  })

  // FR-BID-03.16: 4칸 → 3칸 × 2줄(입찰 방식 · 기준 시각 추가) 지시로 칸 이름 목록이 바뀌었다
  it('[1] 칸 이름이 추정가격·배정예산·입찰 방식 / 입찰마감·개찰일시·기준 시각 순서다', () => {
    const wrapper = mountSummary()
    const labels = wrapper.findAll('.bid-detail-summary__label').map((label) => label.text())
    expect(labels).toEqual([
      '추정가격',
      '배정예산',
      '입찰 방식 :', // FR-BID-01.66 4차-3(요구사항 변경): 콜론을 넣었다
      '입찰마감',
      '개찰일시',
      '기준 시각',
    ])
  })

  it('[2] 샘플 금액은 「14억 181만원」·「15억 5,356만원」이다', () => {
    const wrapper = mountSummary({ estimatedPrice: 1401818182, budgetAmount: 1553562760 })
    expect(cell(wrapper, AMOUNT).value.text()).toBe('14억 181만원')
    expect(cell(wrapper, BUDGET).value.text()).toBe('15억 5,356만원')
  })

  it('[3] 둘 다 1원이면 둘 다 「미공개」다', () => {
    const wrapper = mountSummary({ estimatedPrice: 1, budgetAmount: 1 })
    expect(cell(wrapper, AMOUNT).value.text()).toBe('미공개')
    expect(cell(wrapper, BUDGET).value.text()).toBe('미공개')
  })

  it('[3] 추정가격 null·배정예산 있음이면 칸마다 따로 「미공개」·금액이다', () => {
    const wrapper = mountSummary({ estimatedPrice: null, budgetAmount: 120000000 })
    expect(cell(wrapper, AMOUNT).value.text()).toBe('미공개')
    expect(cell(wrapper, BUDGET).value.text()).toBe('1억 2,000만원')
  })

  it('[4] 마감이 오늘 17:00이면 「12/03 (목) 17:00 · D-day」이고 빨강이다', () => {
    const wrapper = mountSummary({ closeAt: '2026-12-03T17:00:00+09:00' })
    const { value } = cell(wrapper, CLOSE)
    expect(value.text()).toBe('12/03 (목) 17:00 · D-day')
    expect(value.classes()).toContain('text-error')
  })

  it('[4] 마감이 12/06 17:00이면 「12/06 (일) 17:00 · D-3」이고 빨강이다', () => {
    const wrapper = mountSummary({ closeAt: '2026-12-06T17:00:00+09:00' })
    const { value } = cell(wrapper, CLOSE)
    expect(value.text()).toBe('12/06 (일) 17:00 · D-3')
    expect(value.classes()).toContain('text-error')
  })

  it('[5] 마감이 12/07 10:00이면 「12/07 (월) 10:00 · D-4」이고 색 클래스가 없다', () => {
    const wrapper = mountSummary({ closeAt: '2026-12-07T10:00:00+09:00' })
    const { value } = cell(wrapper, CLOSE)
    expect(value.text()).toBe('12/07 (월) 10:00 · D-4')
    expect(value.classes()).not.toContain('text-error')
    expect(value.classes()).not.toContain('text-grey')
  })

  it('[6] 마감이 지났으면 「12/03 (목) 09:59 · 마감」이고 회색이다', () => {
    const wrapper = mountSummary({ closeAt: '2026-12-03T09:59:00+09:00' })
    const { value } = cell(wrapper, CLOSE)
    expect(value.text()).toBe('12/03 (목) 09:59 · 마감')
    expect(value.classes()).toContain('text-grey')
    expect(value.classes()).not.toContain('text-error')
  })

  it('[7] closeAt이 null이면 「마감일 미정」이고 색 클래스가 없다', () => {
    const wrapper = mountSummary({ closeAt: null })
    const { value } = cell(wrapper, CLOSE)
    expect(value.text()).toBe('마감일 미정')
    expect(value.classes()).not.toContain('text-error')
    expect(value.classes()).not.toContain('text-grey')
  })

  it('[8] openAt 12/04 11:00이면 「12/04 (금) 11:00」이다', () => {
    const wrapper = mountSummary({ openAt: '2026-12-04T11:00:00+09:00' })
    expect(cell(wrapper, OPEN).value.text()).toBe('12/04 (금) 11:00')
  })

  it('[8] openAt이 null이면 「미정」이다', () => {
    const wrapper = mountSummary({ openAt: null })
    expect(cell(wrapper, OPEN).value.text()).toBe('미정')
  })

  it('[9] 직찰(closeAt·openAt 같은 값)이면 두 칸 모두 그대로 보인다', () => {
    const wrapper = mountSummary({
      bidNoticeNo: 'R26BK01774551',
      closeAt: '2026-11-04T14:30:00+09:00',
      openAt: '2026-11-04T14:30:00+09:00',
    })
    expect(cell(wrapper, CLOSE).value.text()).toBe('11/04 (수) 14:30 · 마감')
    expect(cell(wrapper, OPEN).value.text()).toBe('11/04 (수) 14:30')
  })

  it('[10] 취소 + 마감 12/06 17:00이면 날짜만 보이고 빨강이 없다', () => {
    const wrapper = mountSummary({ status: 'CANCELED', closeAt: '2026-12-06T17:00:00+09:00' })
    const { value } = cell(wrapper, CLOSE)
    expect(value.text()).toBe('12/06 (일) 17:00')
    expect(value.classes()).not.toContain('text-error')
  })

  it('[10] 취소 + 마감 12/03 09:59이면 날짜만 보이고 회색이 없다', () => {
    const wrapper = mountSummary({ status: 'CANCELED', closeAt: '2026-12-03T09:59:00+09:00' })
    const { value } = cell(wrapper, CLOSE)
    expect(value.text()).toBe('12/03 (목) 09:59')
    expect(value.classes()).not.toContain('text-grey')
  })

  it('[10] 취소 + 마감 null이면 「마감일 미정」이다', () => {
    const wrapper = mountSummary({ status: 'CANCELED', closeAt: null })
    expect(cell(wrapper, CLOSE).value.text()).toBe('마감일 미정')
  })

  it.each(['ACTIVE', 'canceled', 'UNKNOWN', null])(
    '[10] status가 %s이면 취소가 아니라 D-day가 붙는다',
    (status) => {
      const wrapper = mountSummary({ status, closeAt: '2026-12-06T17:00:00+09:00' })
      const { value } = cell(wrapper, CLOSE)
      expect(value.text()).toBe('12/06 (일) 17:00 · D-3')
      expect(value.classes()).toContain('text-error')
    },
  )
})

// FR-BID-03.16 (디자이너 검수 2차, 시안 377:4893): 입찰 방식 · 기준 시각 칸
describe('FR-BID-03.16 입찰 방식 · 기준 시각 칸', () => {
  it('입찰 방식은 계약방법 그대로, 없으면 「-」', () => {
    expect(cell(mountSummary({ contractMethod: '협상에 의한 계약' }), METHOD).value.text()).toBe(
      '협상에 의한 계약',
    )
    expect(cell(mountSummary({ contractMethod: null }), METHOD).value.text()).toBe('-')
  })

  it('기준 시각은 「MM/DD HH:mm 수집 · 실시간 아님」(KST), 없으면 「-」', () => {
    const wrapper = mountSummary({ collectedAt: '2026-12-04T09:00:00+09:00' })
    expect(cell(wrapper, COLLECTED).label).toBe('기준 시각')
    expect(cell(wrapper, COLLECTED).value.text()).toBe('12/04 09:00 수집 · 실시간 아님')
    expect(cell(mountSummary({ collectedAt: null }), COLLECTED).value.text()).toBe('-')
  })
})

// FR-BID-03.18 공고일 칸 (BID.md 03.18 1번, 서버 BID-03.17 noticedAt 모양)
describe('FR-BID-03.18 공고일 칸', () => {
  const labels = (wrapper) =>
    wrapper.findAll('.bid-detail-summary__label').map((label) => label.text())

  it('noticedAt이 있으면 시안 자리(입찰 방식 다음, 입찰마감 앞)에 「공고일」을 둔다', () => {
    const wrapper = mountSummary({ noticedAt: '2026-12-01T10:30:00+09:00' })

    expect(labels(wrapper)).toEqual([
      '추정가격',
      '배정예산',
      '입찰 방식 :', // FR-BID-01.66 4차-3(요구사항 변경): 콜론을 넣었다
      '공고일',
      '입찰마감',
      '개찰일시',
      '기준 시각',
    ])
    expect(cell(wrapper, 3).value.text()).toBe('12/01 (화) 10:30')
  })

  it('공고일은 다른 날짜 칸과 같은 형식이라 해가 다르면 연도를 붙인다', () => {
    const wrapper = mountSummary({ noticedAt: '2025-12-31T23:00:00+09:00' })
    expect(cell(wrapper, 3).value.text()).toBe('2025/12/31 (수) 23:00')
  })

  it('UTC로 와도 KST로 보인다 (12/01 01:00Z → 12/01 10:00)', () => {
    const wrapper = mountSummary({ noticedAt: '2026-12-01T01:00:00Z' })
    expect(cell(wrapper, 3).value.text()).toBe('12/01 (화) 10:00')
  })

  it.each([
    ['null', null],
    ['키 없음', undefined],
    ['읽을 수 없는 값', 'not-a-date'],
  ])('noticedAt이 %s이면 공고일 칸을 그리지 않고 6칸 그대로다', (_, noticedAt) => {
    const wrapper = mountSummary({ noticedAt })
    expect(labels(wrapper)).not.toContain('공고일')
    expect(labels(wrapper)).toHaveLength(6)
  })

  it('7칸이면 마지막 칸(기준 시각)이 마지막이다 (줄을 다 쓰는 CSS가 이 칸에 걸린다)', () => {
    const wrapper = mountSummary({ noticedAt: '2026-12-01T10:30:00+09:00' })
    const cells = wrapper.findAll('.bid-detail-summary__cell')
    expect(cells).toHaveLength(7)
    expect(cells.at(-1).find('.bid-detail-summary__label').text()).toBe('기준 시각')
  })
})

// FR-BID-03.22 (3차 검수 Z1) 4번: 「나라장터 원문」을 머리에서 이 요약 카드 오른쪽 위로 옮겼다.
// 아래 네 확인은 BidDetailHeader.spec.js에서 옮겨 온 것이다 (같은 동작, 클래스 이름만 bid-detail-summary__source로 바뀜)
describe('FR-BID-03.22 「나라장터 원문」 버튼', () => {
  it('요약 카드 오른쪽 위(입찰 방식 칩 줄)에 있고 칸이 아니다', () => {
    const wrapper = mountSummary()

    const wrap = wrapper.find('.bid-detail-summary > .bid-detail-summary__source-wrap')
    expect(wrap.exists()).toBe(true)
    expect(wrap.find('.bid-detail-summary__source').exists()).toBe(true)
    // 칸(label · value)은 그대로 여섯 개다
    expect(wrapper.findAll('.bid-detail-summary__cell')).toHaveLength(6)
    // 입찰 방식 라벨은 --ink (칩 값 글자는 그대로)
    expect(
      wrapper.find('.bid-detail-summary__cell--method .bid-detail-summary__label').exists(),
    ).toBe(true)
  })

  it('원문 버튼은 detailUrl을 새 탭 링크로 연다', () => {
    const wrapper = mountSummary()

    const link = wrapper.find('a.bid-detail-summary__source')
    expect(link.text()).toBe('나라장터 원문 보기 (새 탭)')
    expect(link.attributes('href')).toBe(BID_DETAIL_MOCK.detailUrl)
    expect(link.attributes('target')).toBe('_blank')
    expect(link.attributes('rel')).toContain('noopener')
    expect(link.attributes('rel')).toContain('noreferrer')
    expect(wrapper.text()).not.toContain('원문 링크가 없습니다')
  })

  it('대문자 HTTPS://로 시작하는 주소도 링크다', () => {
    const url = 'HTTPS://WWW.G2B.GO.KR/x'
    const link = mountSummary({ detailUrl: url }).find('a.bid-detail-summary__source')

    expect(link.attributes('href')).toBe(url)
  })

  it.each([[null], ['javascript:alert(1)'], [' https://www.g2b.go.kr/x']])(
    'detailUrl이 %j면 버튼이 비활성이고 「원문 링크가 없습니다」가 보인다',
    (detailUrl) => {
      const wrapper = mountSummary({ detailUrl })

      expect(wrapper.find('a.bid-detail-summary__source').exists()).toBe(false)
      const button = wrapper.find('.bid-detail-summary__source')
      expect(button.attributes('href')).toBeUndefined()
      expect(button.attributes('disabled')).toBeDefined()
      expect(wrapper.find('.bid-detail-summary__no-source').text()).toBe('원문 링크가 없습니다')
    },
  )
})
