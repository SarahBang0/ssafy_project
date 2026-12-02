import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import PlanCard from '@/components/plan/PlanCard.vue'

// FR-PLAN-01.8 보드 카드 (표시: 체크리스트 1~3·9번). 칩은 data-testid="plan-chip"(왼쪽 상태 칩)·"dday-chip"(오른쪽).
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
// 진행 바 (v-select 안에도 로딩용 progress-linear가 있어 aria-label로 찾는다)
const barOf = (wrapper) => wrapper.find('[role="progressbar"][aria-label="체크리스트 진행률"]')
const dday = (wrapper) => wrapper.find('[data-testid="dday-chip"]')

describe('PlanCard 표시 (FR-PLAN-01.8)', () => {
  it('[1] 일반 공고: 왼쪽 칩 없음, 오른쪽에 D-day 칩', () => {
    const wrapper = mountCard()

    expect(leftChips(wrapper)).toStrictEqual([])
    expect(dday(wrapper).text()).toBe('D-2')
  })

  it('[1] 마감 지남: 왼쪽 「마감 지남」(error 테두리 칩), 오른쪽 「마감」', () => {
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

  it('[1] 「…」 버튼이 있고 본체(role=button)의 안이 아니라 형제다', () => {
    const wrapper = mountCard()
    const menuButton = wrapper.find('button[aria-label="카드 메뉴"]')

    expect(menuButton.exists()).toBe(true)
    expect(wrapper.find('[role="button"]').element.contains(menuButton.element)).toBe(false)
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

  it('[3] 제목은 그대로(「(사전규격)」을 붙이지 않음)이고 기관명이 보인다', () => {
    const wrapper = mountCard(preSpecCard)

    expect(wrapper.find('[data-testid="plan-title"]').text()).toBe(preSpecCard.title)
    expect(wrapper.text()).not.toContain('(사전규격)')
    expect(wrapper.find('[data-testid="plan-agency"]').text()).toBe('○○광역시 ○○구')
  })

  it('[3] 긴 제목은 줄바꿈되도록 text-break 클래스를 가진다', () => {
    const wrapper = mountCard({ ...bidCard, title: '가'.repeat(200) })

    expect(wrapper.find('[data-testid="plan-title"]').classes()).toContain('text-break')
  })

  it('[3] demandAgencyName이 null이면 기관명 줄이 없다', () => {
    const wrapper = mountCard({ ...bidCard, demandAgencyName: null })

    expect(wrapper.find('[data-testid="plan-agency"]').exists()).toBe(false)
  })

  it('[3] 항목이 있으면 「체크리스트 2/4」와 값 50의 진행 바(aria-label 「체크리스트 진행률」)', () => {
    const wrapper = mountCard()
    const bar = barOf(wrapper)

    expect(wrapper.find('[data-testid="plan-checklist"]').text()).toBe('체크리스트 2/4')
    expect(bar.exists()).toBe(true)
    expect(Number(bar.attributes('aria-valuenow'))).toBe(50)
  })

  it('[3] 3개 중 1개 완료면 바 값은 반올림하지 않은 비율×100이다', () => {
    const wrapper = mountCard({ ...bidCard, checklistDone: 1, checklistTotal: 3 })

    expect(Number(barOf(wrapper).attributes('aria-valuenow'))).toBeCloseTo(100 / 3, 5)
  })

  it('[3] 항목이 0개면 「체크리스트 없음」을 연한 글자로 쓰고 바를 그리지 않는다', () => {
    const wrapper = mountCard({ ...bidCard, checklistDone: 0, checklistTotal: 0 })
    const line = wrapper.find('[data-testid="plan-checklist"]')

    expect(line.text()).toBe('체크리스트 없음')
    expect(line.classes()).toContain('text-medium-emphasis')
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
