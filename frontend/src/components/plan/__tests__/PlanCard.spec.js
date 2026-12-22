import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import PlanCard from '@/components/plan/PlanCard.vue'
import planCardSource from '@/components/plan/PlanCard.vue?raw'

// FR-PLAN-01.8 보드 카드 표시 → FR-PLAN-01.13(3차 시안 C-1)에서 한 줄 모양으로 바뀌어 기대값을 고쳤다.
// 바뀐 것: 제목은 상세로 가는 링크, 기관 · 마감이 아래 한 줄(plan-meta), 막대는 role=progressbar 일반 요소(폭 %), 「…」 메뉴는 메모 · 포기.
// 칩은 data-testid="plan-chip"(상태 칩)·"dday-chip"(D-day).
const NOW = new Date('2026-12-03T10:00:00+09:00')

const bidCard = {
  watchId: 11,
  stage: 'PREP',
  targetType: 'BID',
  bidNoticeNo: 'R26BK01774739',
  preSpecNo: null,
  title: '2026년 스마트 민원 안내 시스템 구축 용역',
  demandAgencyName: '○○광역시 ○○구',
  closeAt: '2026-12-05T17:00:00+09:00',
  closed: false,
  canceled: false,
  checklistDone: 2,
  checklistTotal: 4,
}
const preSpecCard = {
  ...bidCard,
  watchId: 12,
  stage: 'PRE_SPEC',
  targetType: 'PRE_SPEC',
  bidNoticeNo: null,
  preSpecNo: 'R26BD00271700',
  closeAt: '2026-12-04T10:00:00+09:00',
}

const wrappers = []
function mountCard(card = bidCard, props = {}) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:p(.*)*', component: { template: '<i />' } }],
  })
  const wrapper = mount(PlanCard, {
    props: { card, now: NOW, ...props },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  wrappers.push(wrapper)
  return wrapper
}
afterEach(() => {
  while (wrappers.length) wrappers.pop().unmount()
  document.body.innerHTML = ''
})

const leftChips = (wrapper) => wrapper.findAll('[data-testid="plan-chip"]').map((c) => c.text())
const barOf = (wrapper) => wrapper.find('[role="progressbar"][aria-label="체크리스트 진행률"]')
const dday = (wrapper) => wrapper.find('[data-testid="dday-chip"]')

describe('PlanCard 표시 (FR-PLAN-01.8 → 01.13)', () => {
  it('[1] 일반 공고: 상태 칩 없음, D-day 칩', () => {
    const wrapper = mountCard()

    expect(leftChips(wrapper)).toStrictEqual([])
    expect(dday(wrapper).text()).toBe('D-2')
  })

  it('[1] 마감 지남: 「마감 지남」(error 글자 칩), D-day 칩은 「마감」', () => {
    const wrapper = mountCard({ ...bidCard, closed: true, closeAt: '2026-12-01T17:00:00+09:00' })

    expect(leftChips(wrapper)).toStrictEqual(['마감 지남'])
    expect(wrapper.find('[data-testid="plan-chip"]').classes()).toContain('text-error')
    expect(dday(wrapper).text()).toBe('마감')
  })

  it('[1] 취소(마감 전): 「취소됨」만 있고 D-day 칩은 없다', () => {
    const wrapper = mountCard({ ...bidCard, canceled: true })

    expect(leftChips(wrapper)).toStrictEqual(['취소됨'])
    expect(dday(wrapper).exists()).toBe(false)
  })

  it('[1] 취소 + 마감 지남: 「취소됨」「마감 지남」 순서, D-day 칩 없음', () => {
    const wrapper = mountCard({
      ...bidCard,
      canceled: true,
      closed: true,
      closeAt: '2026-12-01T17:00:00+09:00',
    })

    expect(leftChips(wrapper)).toStrictEqual(['취소됨', '마감 지남'])
    expect(dday(wrapper).exists()).toBe(false)
  })

  it('[1] closeAt이 null이면 D-day 칩이 없다', () => {
    const wrapper = mountCard({ ...bidCard, closeAt: null })

    expect(dday(wrapper).exists()).toBe(false)
    expect(leftChips(wrapper)).toStrictEqual([])
  })

  it('[2] 사전규격: 마감 전 「의견 D-N」', () => {
    const wrapper = mountCard(preSpecCard)

    expect(dday(wrapper).text()).toBe('의견 D-1')
  })

  it('[2] 사전규격: 당일 「의견 D-day」', () => {
    const wrapper = mountCard({ ...preSpecCard, closeAt: '2026-12-03T18:00:00+09:00' })

    expect(dday(wrapper).text()).toBe('의견 D-day')
  })

  it('[2] 사전규격: 마감이 지나면 「의견 마감」', () => {
    const wrapper = mountCard({
      ...preSpecCard,
      closed: true,
      closeAt: '2026-12-01T10:00:00+09:00',
    })

    expect(dday(wrapper).text()).toBe('의견 마감')
    expect(leftChips(wrapper)).toStrictEqual(['마감 지남'])
  })

  it('[3] 제목은 그대로(「(사전규격)」을 붙이지 않음), 아래 줄은 「기관 · 마감 …」이다', () => {
    const wrapper = mountCard(preSpecCard)

    expect(wrapper.find('[data-testid="plan-title"]').text()).toBe(preSpecCard.title)
    expect(wrapper.text()).not.toContain('(사전규격)')
    expect(wrapper.find('[data-testid="plan-meta"]').text()).toBe(
      '○○광역시 ○○구 · 의견 마감 12/04 (금)',
    )
  })

  it('[3] 공고는 「기관 · 마감 12/05 (토) 17:00」, 기관이 null이면 마감만 보인다', () => {
    expect(mountCard().find('[data-testid="plan-meta"]').text()).toBe(
      '○○광역시 ○○구 · 마감 12/05 (토) 17:00',
    )
    expect(
      mountCard({ ...bidCard, demandAgencyName: null })
        .find('[data-testid="plan-meta"]')
        .text(),
    ).toBe('마감 12/05 (토) 17:00')
  })

  it('[3] 제목은 한 줄로 줄이는 칸(…)이고 줄 전체를 덮는 링크다 (공고 /bids, 사전규격 /pre-specs)', () => {
    const wrapper = mountCard({ ...bidCard, title: '가'.repeat(200) })
    expect(wrapper.find('[data-testid="plan-title"] a').attributes('href')).toBe(
      '/bids/R26BK01774739',
    )
    expect(wrapper.find('.plan-card__link').exists()).toBe(true)

    expect(mountCard(preSpecCard).find('[data-testid="plan-title"] a').attributes('href')).toBe(
      '/pre-specs/R26BD00271700',
    )
  })

  it('[3] 항목이 있으면 「체크리스트 2/4」와 폭 50%의 막대(aria-label 「체크리스트 진행률」)', () => {
    const wrapper = mountCard()
    const bar = barOf(wrapper)

    expect(wrapper.find('[data-testid="plan-checklist"]').text()).toBe('체크리스트 2/4')
    expect(bar.exists()).toBe(true)
    expect(Number(bar.attributes('aria-valuenow'))).toBe(50)
    expect(bar.find('span').attributes('style')).toContain('width: 50%')
  })

  it('[3] 3개 중 1개 완료면 막대 값은 반올림하지 않은 비율×100이다', () => {
    const wrapper = mountCard({ ...bidCard, checklistDone: 1, checklistTotal: 3 })

    expect(Number(barOf(wrapper).attributes('aria-valuenow'))).toBeCloseTo(100 / 3, 5)
  })

  it('[3] 항목이 0개면 「체크리스트 없음」만 보이고 막대를 그리지 않는다', () => {
    const wrapper = mountCard({ ...bidCard, checklistDone: 0, checklistTotal: 0 })

    expect(wrapper.find('[data-testid="plan-checklist"]').text()).toBe('체크리스트 없음')
    expect(barOf(wrapper).exists()).toBe(false)
  })

  it('[9] 문구 자리는 aria-live="polite"로 늘 있고 message를 보인다', async () => {
    const wrapper = mountCard()
    const place = wrapper.find('[aria-live="polite"]')

    expect(place.exists()).toBe(true)
    expect(place.text()).toBe('')

    await wrapper.setProps({ message: '옮기지 못했어요. 다시 시도해 주세요.' })
    expect(wrapper.find('[aria-live="polite"]').text()).toBe('옮기지 못했어요. 다시 시도해 주세요.')
  })
})

// FR-MYPAGE-01.30 44번: 체크리스트에 마우스를 올릴 때 공고 이름 색은 바뀌지 않는다
describe('PlanCard 마우스 올림 (FR-MYPAGE-01.30)', () => {
  it('공고 이름 색은 줄 전체(.plan-card:hover)가 아니라 링크 hover에서만 바뀐다', () => {
    expect(planCardSource).not.toContain('.plan-card:hover')
    expect(planCardSource).toMatch(/\.plan-card__link:hover \{\s*color: var\(--accent-deep\)/)
  })
})
