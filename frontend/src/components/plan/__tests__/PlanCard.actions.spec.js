import { vi, describe, expect, it, afterEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import PlanCard from '@/components/plan/PlanCard.vue'

// FR-PLAN-01.8 보드 카드 동작 → FR-PLAN-01.13(3차 시안 C-1)에서 줄 모양으로 바뀌어 기대값을 고쳤다.
// 바뀐 것: 본체 누르기(open)·Enter·Space는 제목 링크(줄 전체 stretched link)로 상세에 가는 것으로, 「…」 메뉴는 「메모」(open)·「포기」(give-up) 둘,
// 360 선택(v-select)과 「단계 옮기기」 소제목은 줄 오른쪽 「진행 단계」 드롭다운(UiSelect 테두리형, 5개 단계)으로 바뀌었다.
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

// jsdom에는 visualViewport가 없다. v-menu가 열릴 때 위치를 계산하며 쓰므로 빈 구현으로 채운다 (SearchFilterPanel 테스트와 같다).
vi.stubGlobal('visualViewport', {
  width: window.innerWidth,
  height: window.innerHeight,
  offsetLeft: 0,
  offsetTop: 0,
  scale: 1,
  addEventListener() {},
  removeEventListener() {},
})

const wrappers = []
function mountCard(card = bidCard) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:p(.*)*', component: { template: '<i />' } }],
  })
  const wrapper = mount(PlanCard, {
    props: { card, now: NOW },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  wrappers.push({ wrapper, router })
  return { wrapper, router }
}
afterEach(() => {
  while (wrappers.length) wrappers.pop().wrapper.unmount()
  document.body.innerHTML = ''
})

const menuButton = (wrapper) => wrapper.find('button[aria-label="카드 메뉴"]')
const stageField = (wrapper) => wrapper.find('button[aria-haspopup="listbox"]')
const activeItems = () => [...document.body.querySelectorAll('.v-overlay--active .v-list-item')]
const itemByText = (text) => activeItems().find((el) => el.textContent.trim() === text)

async function openMenu(wrapper) {
  await menuButton(wrapper).trigger('click')
  await vi.waitFor(() => expect(activeItems().length).toBeGreaterThan(0))
}

describe('PlanCard 줄 누르기 · 드롭다운 · 「⋯」 (FR-PLAN-01.13 3)', () => {
  it('[3] 제목 링크를 누르면 공고 상세 주소로 가고 open은 올리지 않는다', async () => {
    const { wrapper, router } = mountCard()

    await wrapper.find('[data-testid="plan-title"] a').trigger('click')
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/bids/R26BK01774739'))

    expect(wrapper.emitted('open')).toBeUndefined()
  })

  it('[3] 드롭다운 · 「⋯」은 제목 링크 밖의 형제이고, 눌러도 이동하지 않는다', async () => {
    const { wrapper, router } = mountCard()
    const link = wrapper.find('[data-testid="plan-title"] a').element

    expect(link.contains(stageField(wrapper).element)).toBe(false)
    expect(link.contains(menuButton(wrapper).element)).toBe(false)
    await stageField(wrapper).trigger('click')
    await openMenu(wrapper)

    expect(router.currentRoute.value.path).toBe('/')
  })

  it('[3] 「⋯」 메뉴는 「메모 · 체크리스트」와 「포기」 둘이고(지은 리뷰 #1577 참고), 「메모 · 체크리스트」는 open(card), 「포기」(text-error)는 give-up(card)를 올린다', async () => {
    const { wrapper } = mountCard()
    await openMenu(wrapper)

    expect(activeItems().map((el) => el.textContent.trim())).toStrictEqual([
      '메모 · 체크리스트',
      '포기',
    ])
    expect(itemByText('포기').classList.contains('text-error')).toBe(true)

    itemByText('메모 · 체크리스트').click()
    await wrapper.vm.$nextTick()
    expect(wrapper.emitted('open')[0]).toStrictEqual([bidCard])
    expect(wrapper.emitted('give-up')).toBeUndefined()

    await openMenu(wrapper)
    itemByText('포기').click()
    await wrapper.vm.$nextTick()
    expect(wrapper.emitted('give-up')[0]).toStrictEqual([bidCard])
    expect(wrapper.emitted('move')).toBeUndefined()
  })
})

describe('PlanCard 「진행 단계」 드롭다운 (FR-PLAN-01.13 2·4)', () => {
  const optionsOf = () => [...document.body.querySelectorAll('[role="option"]')]

  it('[2] 위에 작은 라벨 「진행 단계」, 칸은 테두리형이고 지금 단계(준비)가 보이며, 항목은 사전규격 · 공고 · 준비 · 투찰 · 결과다', async () => {
    const { wrapper } = mountCard()

    expect(wrapper.find('.plan-card__stage-label').text()).toBe('진행 단계')
    expect(wrapper.find('.plan-card__stage-label').attributes('aria-hidden')).toBe('true')
    expect(wrapper.find('.ui-select--outlined').exists()).toBe(true)
    expect(stageField(wrapper).attributes('aria-label')).toMatch(/^진행 단계/)
    expect(stageField(wrapper).text()).toBe('준비')

    await stageField(wrapper).trigger('click')

    expect(optionsOf().map((el) => el.textContent.trim())).toStrictEqual([
      '사전규격',
      '공고',
      '준비',
      '투찰',
      '결과',
    ])
  })

  it('[4] 다른 단계를 고르면 move(card, 단계)를 올리고, 같은 단계를 고르면 올리지 않는다', async () => {
    const { wrapper } = mountCard()

    await stageField(wrapper).trigger('click')
    optionsOf()[3].click()
    await wrapper.vm.$nextTick()
    expect(wrapper.emitted('move')[0]).toStrictEqual([bidCard, 'BID'])

    await stageField(wrapper).trigger('click')
    optionsOf()[2].click()
    await wrapper.vm.$nextTick()
    expect(wrapper.emitted('move')).toHaveLength(1)
  })

  it('[4] 고른 값은 card.stage를 따라간다 (부모가 바꾸지 않으면 그대로, 바꾸면 따라 바뀜)', async () => {
    const { wrapper } = mountCard()

    await stageField(wrapper).trigger('click')
    optionsOf()[3].click()
    await wrapper.vm.$nextTick()
    expect(stageField(wrapper).text()).toBe('준비')

    await wrapper.setProps({ card: { ...bidCard, stage: 'BID' } })
    expect(stageField(wrapper).text()).toBe('투찰')
  })
})
