// FR-BID-03.13 (디자인 시안 v2): 상세 화면 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter, createWebHistory } from 'vue-router'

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
      { path: '/pre-specs/:preSpecNo', component: { template: '<div />' } },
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

// FR-BID-03.26 (#1696): 협상 칩이 UiChip이 되어 선택자를 넓힘 (기대값 그대로)
const badgeTexts = (wrapper) =>
  wrapper
    .findAll('.bid-detail-header__badges .v-chip, .bid-detail-header__badges .ui-chip')
    .map((chip) => chip.text())

describe('BidDetailHeader', () => {
  // FR-BID-03.13 (디자인 시안 v2 B3): 경로 줄 글자가 「공고 검색 > 공고 상세」에서 「‹ 전체 공고」로 바뀌어 고침.
  // BUG-1769: 늘 /bids로 가던 링크 「전체 공고」가 들어온 화면으로 돌아가는 「뒤로」 버튼으로 바뀌어 고침 (「공고 상세」 확인은 그대로).
  it('경로 줄: 링크 없이 「뒤로」 버튼 하나이고 「공고 상세」는 화면 읽기용 글자다', () => {
    const wrapper = mountHeader()

    const nav = wrapper.find('nav[aria-label="경로"]')
    expect(nav.findAll('a')).toHaveLength(0)
    const buttons = nav.findAll('button')
    expect(buttons).toHaveLength(1)
    expect(buttons[0].text()).toBe('뒤로')
    const current = nav.get('[aria-current="page"]')
    expect(current.text()).toBe('공고 상세')
    expect(current.classes()).toContain('d-sr-only')
  })

  // FR-BID-03.19 3번(배포 검수 43): 배지 이름을 뜻이 바로 보이게 바꿔 아래 네 검사의 기대 글자만 새 이름으로 고쳤다
  // 12/10 예진 결정 4: 변경공고 · 등록공고 · 차수 배지를 빼서 기대 배지 목록에서 그 글자를 뺐다
  // FR-BID-03.24 (#1588): 변경공고는 「변경된 공고」로 다시 보이고, 협상은 「협상 계약」으로 바뀌어 기대 글자를 고쳤다
  it('배지는 변경된 공고 · 협상 계약이다 (차수 배지는 없다)', () => {
    expect(badgeTexts(mountHeader())).toEqual(['변경된 공고', '협상 계약'])
  })

  it('noticeKind가 null이면 그 칩이 없고, isNegotiation이 false면 「협상」이 없다', () => {
    expect(badgeTexts(mountHeader({ noticeKind: null }))).toEqual(['협상 계약'])
    expect(badgeTexts(mountHeader({ noticeKind: '재공고', isNegotiation: false }))).toEqual([
      '다시 낸 공고',
    ])
  })

  it('CANCELED면 맨 앞에 빨간 「취소됨」이 있고, ACTIVE·그 밖의 값이면 없다', () => {
    const canceled = mountHeader({ status: 'CANCELED' })
    expect(badgeTexts(canceled)[0]).toBe('취소된 공고')
    expect(canceled.find('.bid-detail-header__badges .v-chip').classes()).toContain('bg-error')

    expect(badgeTexts(mountHeader({ status: 'ACTIVE' }))).not.toContain('취소된 공고')
    expect(badgeTexts(mountHeader({ status: 'UNKNOWN' }))).not.toContain('취소된 공고')
  })

  it('제목은 h1에 그대로, 그 아래 수요기관이 보이고 null이면 그 줄이 없다', () => {
    const wrapper = mountHeader()
    expect(wrapper.find('h1').text()).toBe('국세청 AI 시스템 구축 ISMP 수립')
    expect(wrapper.find('.bid-detail-header__agency').text()).toBe('국세청')

    const noAgency = mountHeader({ demandAgencyName: null })
    expect(noAgency.find('.bid-detail-header__agency').exists()).toBe(false)
  })

  it('changedAt이 있으면 「변경됨 MM/DD」 칩이 있고 null이면 없다 (FR-BID-05)', () => {
    const header = (changedAt) =>
      mount(BidDetailHeader, {
        props: { bid: BID_DETAIL_MOCK, changedAt },
        global: { plugins: [router] },
      }).find('.bid-detail-header__changed')
    expect(header('2026-12-03T10:00:00+09:00').text()).toBe('12/03 내용 변경')
    expect(header(null).exists()).toBe(false)
  })

  it('공고 종류는 뜻이 보이는 이름이고, 표에 없는 값은 그대로다. 취소면 「취소된 공고」 하나만 (FR-BID-03.19)', () => {
    // 12/10 예진 결정 4: 등록공고 · 변경공고는 배지가 없고 차수 배지도 없다
    // FR-BID-03.24 (#1588): 변경공고는 「변경된 공고」 배지가 다시 있다 (등록공고는 그대로 없음)
    expect(badgeTexts(mountHeader({ noticeKind: '등록공고', isNegotiation: false }))).toEqual([])
    expect(badgeTexts(mountHeader({ noticeKind: '변경공고', isNegotiation: false }))).toEqual([
      '변경된 공고',
    ])
    expect(badgeTexts(mountHeader({ noticeKind: '재공고', isNegotiation: false }))[0]).toBe(
      '다시 낸 공고',
    )
    expect(badgeTexts(mountHeader({ noticeKind: '긴급공고', isNegotiation: false }))[0]).toBe(
      '긴급공고',
    )
    const canceled = badgeTexts(mountHeader({ status: 'CANCELED', noticeKind: '취소공고' }))
    expect(canceled.filter((text) => text === '취소된 공고')).toHaveLength(1)
  })

  it('찜 하트는 「AI 분석」 자리 왼쪽(같은 묶음)에 있다 (FR-BID-03.19)', () => {
    const wrapper = mount(BidDetailHeader, {
      props: { bid: BID_DETAIL_MOCK },
      slots: { ai: '<button class="ai-slot">AI</button>' },
      global: { plugins: [router] },
    })
    const actions = wrapper.find('.bid-detail-header__actions').element.children
    expect(actions[0].classList.contains('bid-detail-header__watch')).toBe(true)
    expect(actions[1].classList.contains('ai-slot')).toBe(true)
  })

  // FR-BID-03.14 (디자이너 검수 12/08): 머리의 기준 시각 글자를 뺐다 (자격 검사 · 변경 내역 아래 글에 남는다)
  it('머리에는 collectedAt이 있어도 기준 시각 글자가 없다', () => {
    const wrapper = mountHeader()
    expect(wrapper.find('.bid-detail-header__collected').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('10:00 기준')
  })

  it('watched false면 빈 하트·「찜하기」, true면 찬 하트·「찜함」이다', () => {
    const off = mountHeader({ watched: false }).find('.bid-detail-header__watch')
    expect(off.text()).toBe('찜하기')
    expect(off.find('svg.lucide-heart[fill="none"]').exists()).toBe(true)
    expect(off.find('svg.lucide-heart[fill="currentColor"]').exists()).toBe(false)

    const on = mountHeader({ watched: true }).find('.bid-detail-header__watch')
    expect(on.text()).toBe('찜함')
    expect(on.find('svg.lucide-heart[fill="currentColor"]').exists()).toBe(true)
    expect(on.find('svg.lucide-heart[fill="none"]').exists()).toBe(false)
  })

  it('찜을 누르면 toggle-watch가 공고번호와 함께 한 번 올라오고 경로는 그대로다', async () => {
    const wrapper = mountHeader()

    await wrapper.find('.bid-detail-header__watch').trigger('click')
    await flushPromises()

    expect(wrapper.emitted('toggle-watch')).toEqual([['R26BK01736987']])
    expect(router.currentRoute.value.path).toBe('/bids/R26BK01736987')
  })

  // FR-BID-03.22 3번: 기관 카드가 그려지는 공고(수요기관 코드 있음)는 제목 아래 「기관명 · 공고번호」 줄이 없다 (기관 링크 · 공고번호는 카드에 있다)
  it('수요기관 코드가 있으면 제목 아래 기관명 · 공고번호 줄이 없다', () => {
    const wrapper = mountHeader({ demandAgencyCode: '1230000' })
    expect(wrapper.find('[data-testid="bid-header-meta"]').exists()).toBe(false)
    expect(wrapper.find('.bid-detail-header__agency').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('공고번호')
    // 4번: 「나라장터 원문」 버튼은 요약 카드로 옮겨 머리에는 없다 (BidDetailSummary.spec.js)
    expect(wrapper.find('.bid-detail-header__source').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('나라장터 원문')
  })

  it('수요기관 코드가 없으면 기관명 글자 + 공고번호 줄이 그대로다', () => {
    const wrapper = mountHeader({ demandAgencyCode: undefined })
    const meta = wrapper.find('[data-testid="bid-header-meta"]')
    expect(meta.exists()).toBe(true)
    expect(meta.find('.bid-detail-header__agency').text()).toBe('국세청')
    expect(meta.find('a').exists()).toBe(false)
    expect(meta.text()).toContain('공고번호 R26BK01736987')
  })
})

// FR-WATCH-01.7 찜 버튼 표시 props (watched·watchBusy·watchMessage). 동작은 부모(상세 화면)가 한다.
describe('FR-WATCH-01.7 BidDetailHeader 찜 표시', () => {
  const mountWith = (bidOverrides = {}, props = {}) =>
    mount(BidDetailHeader, {
      props: { bid: { ...BID_DETAIL_MOCK, ...bidOverrides }, ...props },
      global: { plugins: [router] },
    })
  const place = (wrapper) => wrapper.find('[data-testid="watch-message"]')
  // 자리가 없으면 (기능 미구현) 빈 래퍼 오류 대신 이유가 드러나게 실패한다
  const placed = (wrapper) => {
    expect(
      place(wrapper).exists(),
      '하트 옆 문구 자리(data-testid="watch-message")가 있어야 한다',
    ).toBe(true)
    return place(wrapper)
  }
  const watchButton = (wrapper) => wrapper.find('.bid-detail-header__watch')

  it('[3] watched prop이 true면 bid.watched가 false여도 찬 하트·「찜함」으로 그린다', () => {
    const wrapper = mountWith({ watched: false }, { watched: true })

    const button = watchButton(wrapper)
    expect(button.text()).toBe('찜함')
    expect(button.find('svg.lucide-heart[fill="currentColor"]').exists()).toBe(true)
    expect(button.find('svg.lucide-heart[fill="none"]').exists()).toBe(false)
  })

  it('[3] watched prop이 false면 bid.watched가 true여도 빈 하트·「찜하기」로 그린다', () => {
    const wrapper = mountWith({ watched: true }, { watched: false })

    const button = watchButton(wrapper)
    expect(button.text()).toBe('찜하기')
    expect(button.find('svg.lucide-heart[fill="none"]').exists()).toBe(true)
    expect(button.find('svg.lucide-heart[fill="currentColor"]').exists()).toBe(false)
  })

  it('[3] watched prop을 주지 않으면 bid.watched를 따른다 (true)', () => {
    const wrapper = mountWith({ watched: true })

    expect(watchButton(wrapper).text()).toBe('찜함')
  })

  it('[7] watchBusy가 true면 찜 버튼이 aria-busy="true"다', () => {
    const wrapper = mountWith({}, { watchBusy: true })

    expect(watchButton(wrapper).attributes('aria-busy')).toBe('true')
  })

  it('[7] watchBusy를 주지 않으면 찜 버튼은 aria-busy="true"가 아니다', () => {
    const wrapper = mountWith()

    expect(watchButton(wrapper).attributes('aria-busy')).not.toBe('true')
  })

  it('[6] 문구가 없어도 aria-live="polite" 자리가 찜 버튼 옆에 늘 있고 비어 있다', () => {
    const wrapper = mountWith()

    expect(place(wrapper).exists()).toBe(true)
    expect(place(wrapper).attributes('aria-live')).toBe('polite')
    expect(place(wrapper).text()).toBe('')
  })

  it('[6] watchMessage가 null이어도 자리는 있고 비어 있다', () => {
    const wrapper = mountWith({}, { watchMessage: null })

    expect(placed(wrapper).attributes('aria-live')).toBe('polite')
    expect(placed(wrapper).text()).toBe('')
  })

  it('[4] watchMessage를 주면 그 자리에 문구가 보인다', () => {
    const wrapper = mountWith({}, { watchMessage: '찜을 해제하지 못했어요' })

    expect(placed(wrapper).text()).toBe('찜을 해제하지 못했어요')
    expect(placed(wrapper).attributes('aria-live')).toBe('polite')
  })

  it('[4] watchMessage가 null로 바뀌면 문구가 사라지고 자리는 남는다', async () => {
    const wrapper = mountWith({}, { watchMessage: '찜하지 못했어요' })

    await wrapper.setProps({ watchMessage: null })

    expect(placed(wrapper).exists()).toBe(true)
    expect(placed(wrapper).text()).toBe('')
  })
})

describe('FR-BID-03.24 칩 이름 「변경된 공고」 · 「협상 계약」 (#1588)', () => {
  it('[1] 변경공고 + 협상이면 「변경된 공고」 · 「협상 계약」 두 칩이고, 옛 이름은 없다', () => {
    const texts = badgeTexts(mountHeader({ noticeKind: '변경공고', isNegotiation: true }))

    expect(texts).toEqual(['변경된 공고', '협상 계약'])
    expect(texts).not.toContain('협상으로 계약')
    expect(texts).not.toContain('변경공고')
  })

  it('[2] 해당하지 않으면 칩이 없다: 등록공고 · 협상 아님 → 칩 없음', () => {
    expect(badgeTexts(mountHeader({ noticeKind: '등록공고', isNegotiation: false }))).toEqual([])
  })

  it('[3] 「MM/DD 내용 변경」은 「변경된 공고」와 함께 그대로 있다', () => {
    const wrapper = mount(BidDetailHeader, {
      props: {
        bid: { ...BID_DETAIL_MOCK, isNegotiation: false },
        changedAt: '2026-12-03T10:00:00+09:00',
      },
      global: { plugins: [router] },
    })

    expect(badgeTexts(wrapper)).toEqual(['변경된 공고', '12/03 내용 변경'])
  })
})

// FR-BID-03.26 (#1696): 「협상 계약」 배지는 게시판 분류 배지와 같은 UiChip soft다
describe('FR-BID-03.26 상세 머리 협상 배지 모양 (#1696)', () => {
  it('[5] 협상이면 「협상 계약」이 .ui-chip.ui-chip--soft이고 .v-chip이 아니다', () => {
    const wrapper = mountHeader({ isNegotiation: true })

    const badges = wrapper.find('.bid-detail-header__badges')
    const chip = badges.findAll('.ui-chip').find((el) => el.text() === '협상 계약')
    expect(chip).toBeDefined()
    expect(chip.classes()).toContain('ui-chip--soft')
    expect(badges.findAll('.v-chip').map((el) => el.text())).not.toContain('협상 계약')
  })
})

// FR-BID-03.26 (#1696): 종류 · 내용 변경은 보조 배지, 사전규격 링크는 테두리 없는 연한 청록 링크, 순서는 수용 기준 4번
describe('FR-BID-03.26 상세 머리 배지 모양 · 순서 (#1696)', () => {
  const full = {
    status: 'CANCELED',
    noticeKind: '변경공고',
    isNegotiation: true,
    preSpecNo: 'PS1',
    preSpecLeadDays: 9,
  }
  const mountFull = () =>
    mount(BidDetailHeader, {
      props: { bid: { ...BID_DETAIL_MOCK, ...full }, changedAt: '2026-12-03T10:00:00+09:00' },
      global: { plugins: [router] },
    })

  it('[b] 종류 칩과 「MM/DD 내용 변경」이 .ui-chip.ui-chip--soft이고 .v-chip이 아니다', () => {
    const badges = mountFull().find('.bid-detail-header__badges')

    for (const text of ['변경된 공고', '12/03 내용 변경']) {
      const chip = badges.findAll('.ui-chip').find((el) => el.text() === text)
      expect(chip).toBeDefined()
      expect(chip.classes()).toContain('ui-chip--soft')
      expect(badges.findAll('.v-chip').map((el) => el.text())).not.toContain(text)
    }
    expect(badges.get('.bid-detail-header__changed').classes()).toContain('ui-chip--soft')
  })

  it('[c] 사전규격 링크는 /pre-specs/<번호>로 가는 링크이고, 칩이 아닌 테두리 없는 청록 링크 클래스다', () => {
    const link = mountFull().get('.bid-detail-header__pre-spec')

    expect(link.element.tagName).toBe('A')
    expect(link.attributes('href')).toBe('/pre-specs/PS1')
    expect(link.text()).toBe('사전규격 9일 먼저 공개')
    expect(link.classes()).not.toContain('v-chip')
    expect(link.get('.v-icon').attributes('aria-hidden')).toBe('true')
  })

  it('[d] 순서: 취소된 공고 → 사전규격 링크 → 공고 종류 → 협상 계약 → MM/DD 내용 변경', () => {
    const children = [...mountFull().get('.bid-detail-header__badges').element.children]

    expect(children.map((el) => el.textContent.trim())).toEqual([
      '취소된 공고',
      '사전규격 9일 먼저 공개',
      '변경된 공고',
      '협상 계약',
      '12/03 내용 변경',
    ])
  })
})

// BUG-1769: 「뒤로」는 사이트 안에서 들어왔으면 들어온 화면으로, 주소로 바로 들어왔으면 /bids로 간다.
// 공통 버튼은 window.history.state를 보므로 메모리 기록이 아니라 실제 브라우저 기록(jsdom)으로 옮겨 다닌다.
describe('BUG-1769 상세 머리 「뒤로」', () => {
  const DETAIL = '/bids/R26BK01736987'
  let history
  let webRouter
  let wrapper

  // 앞 기록이 없는 새 탭 상태에서 시작한다
  beforeEach(() => {
    window.history.replaceState(null, '', '/')
    history = createWebHistory()
    const stub = { template: '<div />' }
    webRouter = createRouter({
      history,
      routes: [
        { path: '/', component: stub },
        { path: '/bids', component: stub },
        { path: '/bids/:bidNo', component: stub },
        { path: '/posts/:postId', component: stub },
      ],
    })
  })

  afterEach(() => {
    wrapper?.unmount()
    history.destroy()
    window.history.replaceState(null, '', '/')
  })

  async function clickBack() {
    wrapper = mount(BidDetailHeader, {
      props: { bid: BID_DETAIL_MOCK },
      global: { plugins: [webRouter] },
    })
    const button = wrapper.find('nav[aria-label="경로"] button')
    expect(button.exists(), '경로 줄에 「뒤로」 버튼이 있어야 한다').toBe(true)
    await button.trigger('click')
    await flushPromises()
  }

  it.each([
    [
      '조건이 든 전체 공고 목록',
      '/bids?keyword=데이터&page=2',
      '/bids',
      { keyword: '데이터', page: '2' },
    ],
    ['게시판 글', '/posts/7', '/posts/7', {}],
  ])(
    '%s에서 들어왔으면 「뒤로」가 그 주소(%s) 그대로 돌아간다',
    async (_from, address, path, query) => {
      await webRouter.push(address)
      await webRouter.push(DETAIL)

      await clickBack()

      // 뒤로 간 뒤의 fullPath는 한글이 인코딩돼 있어 경로와 조건을 따로 견준다
      await vi.waitFor(() => expect(webRouter.currentRoute.value.path).toBe(path))
      expect(webRouter.currentRoute.value.query).toEqual(query)
    },
  )

  it('주소로 바로 들어와 앞 화면이 없으면 「뒤로」가 /bids로 간다', async () => {
    await webRouter.push(DETAIL)

    await clickBack()

    await vi.waitFor(() => expect(webRouter.currentRoute.value.fullPath).toBe('/bids'))
  })
})
