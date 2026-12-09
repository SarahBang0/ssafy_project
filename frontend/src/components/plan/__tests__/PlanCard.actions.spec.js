import { vi, describe, expect, it, afterEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import PlanCard from '@/components/plan/PlanCard.vue'

// FR-PLAN-01.8 보드 카드 동작 (열기·전파 막기·메뉴·공고 상세·360 선택: 체크리스트 4~8번)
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
  targetType: 'PRE_SPEC',
  bidNoticeNo: null,
  preSpecNo: 'R26BD00271700',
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
  return wrapper
}
afterEach(() => {
  while (wrappers.length) wrappers.pop().wrapper.unmount()
  document.body.innerHTML = ''
})

const body = (wrapper) => wrapper.find('[role="button"]')
const menuButton = (wrapper) => wrapper.find('button[aria-label="카드 메뉴"]')
const activeItems = () => [...document.body.querySelectorAll('.v-overlay--active .v-list-item')]
const activeSubheaders = () => [
  ...document.body.querySelectorAll('.v-overlay--active .v-list-subheader'),
]
const itemByText = (text) => activeItems().find((el) => el.textContent.trim() === text)

async function openMenu(wrapper) {
  await menuButton(wrapper).trigger('click')
  await vi.waitFor(() => expect(activeItems().length).toBeGreaterThan(0))
}

describe('PlanCard 열기·전파 (FR-PLAN-01.8 4·5)', () => {
  it('[4] 본체를 클릭하면 open(card)를 올린다', async () => {
    const wrapper = mountCard()

    await body(wrapper).trigger('click')

    expect(wrapper.emitted('open')).toHaveLength(1)
    expect(wrapper.emitted('open')[0]).toStrictEqual([bidCard])
  })

  it('[4] 본체는 role="button"·tabindex="0"이고 접근 이름(글자)에 제목이 들어 있다', () => {
    const wrapper = mountCard()

    expect(body(wrapper).attributes('tabindex')).toBe('0')
    expect(body(wrapper).text()).toContain(bidCard.title)
  })

  it('[4] Enter로 열린다', async () => {
    const wrapper = mountCard()

    await body(wrapper).trigger('keydown', { key: 'Enter' })

    expect(wrapper.emitted('open')[0]).toStrictEqual([bidCard])
  })

  it('[4] Space로 열리고 페이지 스크롤(기본 동작)은 막는다', async () => {
    const wrapper = mountCard()
    const event = new KeyboardEvent('keydown', { key: ' ', bubbles: true, cancelable: true })

    body(wrapper).element.dispatchEvent(event)

    expect(wrapper.emitted('open')[0]).toStrictEqual([bidCard])
    expect(event.defaultPrevented).toBe(true)
  })

  it('[5] 「…」 버튼을 눌러도 open을 올리지 않는다', async () => {
    const wrapper = mountCard()

    await openMenu(wrapper)

    expect(wrapper.emitted('open')).toBeUndefined()
  })

  it('[5] 메뉴 항목을 골라도 open을 올리지 않는다', async () => {
    const wrapper = mountCard()
    await openMenu(wrapper)

    itemByText('투찰').click()
    await wrapper.vm.$nextTick()

    expect(wrapper.emitted('move')).toHaveLength(1)
    expect(wrapper.emitted('open')).toBeUndefined()
  })

  it('[5] 360 선택을 바꿔도 open을 올리지 않고, 선택은 본체 밖 형제다', async () => {
    const wrapper = mountCard()
    const vselect = wrapper.findComponent({ name: 'VSelect' })

    vselect.vm.$emit('update:modelValue', 'BID')
    await wrapper.vm.$nextTick()
    await vselect.find('.v-field').trigger('click')
    await vselect.find('input').trigger('keydown', { key: 'Enter' })

    expect(wrapper.emitted('open')).toBeUndefined()
    expect(body(wrapper).element.contains(vselect.element)).toBe(false)
  })

  it('[5] 「…」 버튼에서 누른 키(Enter·Space)도 본체의 open으로 번지지 않는다', async () => {
    const wrapper = mountCard()

    await menuButton(wrapper).trigger('keydown', { key: 'Enter' })
    await menuButton(wrapper).trigger('keydown', { key: ' ' })

    expect(wrapper.emitted('open')).toBeUndefined()
  })
})

describe('PlanCard 「…」 메뉴 (FR-PLAN-01.8 6·7)', () => {
  it('[6] 「단계 옮기기」 제목(고를 수 없음) 아래 지금 칸(준비)을 뺀 4칸이 이름만 보인다', async () => {
    const wrapper = mountCard()
    await openMenu(wrapper)

    expect(activeSubheaders().map((el) => el.textContent.trim())).toStrictEqual(['단계 옮기기'])
    const names = activeItems().map((el) => el.textContent.trim())
    expect(names.slice(0, 4)).toStrictEqual(['사전규격', '공고', '투찰', '결과'])
    expect(names).not.toContain('준비')
  })

  it('[6] 단계를 고르면 move(card, 그 단계)를 올린다', async () => {
    const wrapper = mountCard()
    await openMenu(wrapper)

    itemByText('투찰').click()
    await wrapper.vm.$nextTick()

    expect(wrapper.emitted('move')[0]).toStrictEqual([bidCard, 'BID'])
  })

  it('[6] 「포기」는 text-error이고 고르면 give-up(card)를 올린다', async () => {
    const wrapper = mountCard()
    await openMenu(wrapper)
    const giveUp = itemByText('포기')

    expect(giveUp.classList.contains('text-error')).toBe(true)
    giveUp.click()
    await wrapper.vm.$nextTick()

    expect(wrapper.emitted('give-up')[0]).toStrictEqual([bidCard])
  })

  it('[7] 공고 찜: 「공고 상세 보기」가 /bids/{공고번호} 링크다', async () => {
    const wrapper = mountCard()
    await openMenu(wrapper)
    const detail = itemByText('공고 상세 보기')

    expect(detail).toBeTruthy()
    expect(detail.getAttribute('href')).toBe('/bids/R26BK01774739')
  })

  it('[7] 사전규격 찜: 「공고 상세 보기」가 없다 (사전규격·포기 등은 그대로)', async () => {
    const wrapper = mountCard(preSpecCard)
    await openMenu(wrapper)

    expect(itemByText('공고 상세 보기')).toBeUndefined()
    expect(itemByText('포기')).toBeTruthy()
  })
})

describe('PlanCard 360 단계 선택 (FR-PLAN-01.8 8)', () => {
  const selectOf = (wrapper) => wrapper.findComponent({ name: 'VSelect' })

  it('[8] 5칸이고 지금 칸이 선택된 값이며 보이는 글자가 「단계 옮기기: 준비」다', () => {
    const wrapper = mountCard()
    const vselect = selectOf(wrapper)

    expect(vselect.props('items').map((item) => item.title)).toStrictEqual([
      '사전규격',
      '공고',
      '준비',
      '투찰',
      '결과',
    ])
    expect(vselect.props('modelValue')).toBe('PREP')
    expect(vselect.text()).toContain('단계 옮기기: 준비')
    expect(vselect.find('input').attributes('aria-label')).toBe('단계 옮기기')
  })

  // FR-MYPAGE-01.12 (디자이너 검수): 글자 크기를 본문(--fs-body)에 맞추는 칸 클래스가 있다
  it('단계 선택 칸에 본문 크기 클래스(plan-card__move)가 붙는다', () => {
    expect(selectOf(mountCard()).classes()).toContain('plan-card__move')
  })

  it('[8] 다른 칸을 고르면 move(card, 단계)를 올린다', async () => {
    const wrapper = mountCard()

    selectOf(wrapper).vm.$emit('update:modelValue', 'BID')
    await wrapper.vm.$nextTick()

    expect(wrapper.emitted('move')[0]).toStrictEqual([bidCard, 'BID'])
  })

  it('[8] 같은 칸을 고르면 move를 올리지 않는다', async () => {
    const wrapper = mountCard()

    selectOf(wrapper).vm.$emit('update:modelValue', 'PREP')
    await wrapper.vm.$nextTick()

    expect(wrapper.emitted('move')).toBeUndefined()
  })

  it('[8] 선택 값은 card.stage를 따라간다 (부모가 바꾸지 않으면 그대로, 바꾸면 따라 바뀜)', async () => {
    const wrapper = mountCard()

    selectOf(wrapper).vm.$emit('update:modelValue', 'BID')
    await wrapper.vm.$nextTick()
    expect(selectOf(wrapper).props('modelValue')).toBe('PREP')

    await wrapper.setProps({ card: { ...bidCard, stage: 'BID' } })
    expect(selectOf(wrapper).props('modelValue')).toBe('BID')
    expect(selectOf(wrapper).text()).toContain('단계 옮기기: 투찰')
  })

  it('[8] 선택을 감싼 요소에 d-md-none이 있다 (md 이상에서 숨김)', () => {
    const wrapper = mountCard()
    const holder = selectOf(wrapper).element.closest('.d-md-none')

    expect(holder).not.toBeNull()
    expect(body(wrapper).element.contains(holder)).toBe(false)
  })
})
