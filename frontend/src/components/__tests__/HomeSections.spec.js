// FR-USER-02.11 (디자인 시안 v2): 빈 · 오류 안내 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-BID-01.20 (A6 · A8): 마감 임박은 ‹ › 버튼 · 3장씩 쪽 넘기기 대신 6장이 한 줄에 모두 있는 카드 줄(UiCardRail)이고, 오늘 올라온 공고는 두 홈 모두 3줄이다.
// 그래서 쪽 단위 · 양옆 카드 · 6줄 기대값을 새 규칙으로 고쳤다 (검사는 줄이지 않고 같은 자리에서 새 모양을 본다).
// FR-BID-01.33 (배포 검수 4 · 8 · 9): 마감 임박 소제목 · 오늘 안내 문구 · 아래 「전체 공고 보기」를 없애서, 그 글자가 「있다」던 기대를 「없다」로 고쳤다.
// 오늘 구역 분야 카드는 분류 목록을 받아야 보이므로, 기존 검사는 분류 목록 실패(오늘 3줄 그대로)로 두고 분야 카드는 아래 새 검사로 본다.
// 분류 목록을 불러오는 동안은 분야 카드 · 줄 뼈대라, 오늘 3줄을 보는 기존 검사는 마운트 뒤 응답(실패)을 기다리는 줄(await flushPromises)만 더했다.
// FR-BID-01.36 (배포 검수 1.5차 H2 · H3): 마감 임박 제목이 「마감 임박 · D-3」, 오늘 분야 줄이 5 → 4줄, 자동 넘김이 5 → 3.5초로 바뀌어
// 제목 글자 · size · 줄 범위 · 뼈대 수(3+4) · 타이머 기대값을 고쳤다. 3.5초 직전(3499ms)에는 넘어가지 않는 검사를 더했다.
// FR-BID-01.42 (2차 추가 지시 X1): 자동 넘김이 3.5 → 3초로 바뀌어 타이머 기대값(3500 → 3000, 직전 3499 → 2999)을 고치고 안내 문구 검사를 더했다.
// BUG-1349 (요구사항 변경): 오늘 분야 카드가 분류 목록 · 검색 API 대신 홈 응답 today.fields(이름 · 건수 · 그 분야 오늘 최신 items)를 그대로 쓴다.
// 그래서 분야 카드를 보는 기대(건수 · 줄 · 호출)를 today.fields 기반으로 고쳤고(검사는 줄이지 않고 같은 자리에서 새 근거를 본다),
// 분류 목록을 따로 받지 않으니 「분류 목록 불러오는 중 뼈대 7개」 검사는 홈 데이터 로딩 중 오늘 3줄 뼈대 검사로 바꿨다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import { searchBids } from '@/api/bids'
import { getCategories } from '@/api/categories'
import HomeSections from '@/components/HomeSections.vue'

vi.mock('@/api/categories', () => ({ getCategories: vi.fn() }))
vi.mock('@/api/bids', async (importOriginal) => ({
  ...(await importOriginal()),
  searchBids: vi.fn(),
}))

// FR-BID-01.10 두 구역 (체크리스트 1~8, 10번은 사람이 화면으로 확인). 07 홈 응답 모양의 목 데이터.

const ERROR_TEXT = '공고를 불러오지 못했습니다'
const RETRY_TEXT = '다시 시도'

// 07 BidSummary 모양. 공고명으로 BidCard가 그린 카드를 센다.
function bid(n, overrides = {}) {
  return {
    bidNoticeNo: `R26BK${String(n).padStart(8, '0')}`,
    bidNoticeOrd: '000',
    title: `테스트 공고 ${n}`,
    demandAgencyName: '○○광역시 ○○구',
    estimatedPrice: 120000000,
    budgetAmount: null,
    closeAt: '2026-12-04T10:00:00+09:00',
    noticeKind: '등록공고',
    isNegotiation: false,
    watched: false,
    ...overrides,
  }
}

const bids = (from, count) => Array.from({ length: count }, (_, i) => bid(from + i))

function homeData({
  closing = bids(1, 6),
  today = bids(101, 6),
  totalCount = 48,
  fields = [],
  collectedAt,
} = {}) {
  return {
    collectedAt: collectedAt === undefined ? '2026-12-03T10:00:00+09:00' : collectedAt,
    closingSoon: { totalCount: closing.length, items: closing },
    today: { totalCount, items: today, fields },
  }
}

// 07 today.fields 모양: 오늘 건수 많은 중분류 순서, items는 분야마다 오늘 최신순 BidSummary 최대 5개
const todayFields = () => [
  { name: 'ICT 서비스', count: 7, items: bids(301, 5) },
  { name: '시설관리', count: 3, items: bids(401, 3) },
  { name: '학술연구', count: 2, items: bids(501, 2) },
]

let router
let wrapper

beforeEach(async () => {
  vi.mocked(getCategories).mockReset().mockRejectedValue(new Error('mock'))
  vi.mocked(searchBids).mockReset().mockRejectedValue(new Error('mock'))
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids', component: { template: '<div />' } },
      { path: '/bids/:bidNo', component: { template: '<div />' } },
    ],
  })
  router.push('/')
  await router.isReady()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

function mountHome(props) {
  wrapper = mount(HomeSections, {
    props: { data: null, status: 'ready', ...props },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  return wrapper
}

const closing = (w) => w.find('.home-sections__closing')
const today = (w) => w.find('.home-sections__today')
const titlesIn = (section) => section.findAll('h3').map((h) => h.text())
// BUG-1707: 분야 카드가 있으면 분야마다 rows를 모두 그리고 안 고른 분야는 inert라, 눈에 보이는(inert 조상이 없는) 제목만 센다
const visibleTitlesIn = (section) =>
  section
    .findAll('h3')
    .filter((h) => !h.element.closest('[inert]'))
    .map((h) => h.text())
const rangeTitles = (from, to) =>
  Array.from({ length: to - from + 1 }, (_, i) => `테스트 공고 ${from + i}`)
const button = (root, label) =>
  root.findAll('button').find((b) => b.attributes('aria-label') === label)
// FR-BID-01.45: 「01 / 02」 쪽 글자 대신 선(slider)의 값 글자. 줄 크기를 못 재는 jsdom에서는 보이는 3장으로 보고 칸 수는 카드 수 − 2다
const dots = (section) => section.find('[role="slider"]').attributes('aria-valuetext')
const retryButtons = (w) => w.findAll('button').filter((b) => b.text() === RETRY_TEXT)

describe('HomeSections', () => {
  it('[1] 마감 임박 머리: 제목 「마감 임박 · D-3」만 있고 소제목(안내 · 기준 시각)은 없다 (01.33 4번)', () => {
    const w = mountHome({ data: homeData() })

    expect(closing(w).find('h2').text()).toBe('마감 임박 · D-3')
    expect(closing(w).text()).not.toContain('마감이 가까운 공고부터 보여 드립니다')
    expect(closing(w).text()).not.toContain('12월 3일 10:00 기준')
  })

  it('[1] collectedAt이 null이어도 소제목이 없다', () => {
    const w = mountHome({ data: homeData({ collectedAt: null }) })

    const text = closing(w).text()
    expect(text).not.toContain('마감이 가까운 공고부터 보여 드립니다')
    expect(text).not.toContain('기준')
  })

  it('[2] 6장: 6장이 한 줄에 모두 있고 선 · 원(멈춤 버튼)이 보이며(slider 「1 / 4」) ‹ › 버튼은 없다', () => {
    const w = mountHome({ data: homeData() })
    const sec = closing(w)

    expect(titlesIn(sec)).toEqual(rangeTitles(1, 6))
    expect(dots(sec)).toBe('1 / 4')
    expect(sec.find('.ui-rail-dots').exists()).toBe(true)
    expect(button(sec, '자동 넘김 멈춤')).toBeDefined()
    expect(button(sec, '이전 공고')).toBeUndefined()
    expect(button(sec, '다음 공고')).toBeUndefined()
    expect(sec.find('.lucide-arrow-left, .lucide-arrow-right').exists()).toBe(false)
  })

  // FR-BID-01.50 4: 낭독기가 두 막대를 구별하도록 마감 임박 막대에 이름을 붙인다
  it('[2] 마감 임박 진행 막대 이름은 「마감 임박 카드 위치」다', () => {
    const w = mountHome({ data: homeData() })

    expect(closing(w).find('[role="slider"]').attributes('aria-label')).toBe('마감 임박 카드 위치')
  })

  it('[2] 카드 줄은 이름이 있는 묶음(group)이고 키보드 초점을 받는다', () => {
    const w = mountHome({ data: homeData() })

    const rail = closing(w).find('[role="group"]')
    expect(rail.attributes('aria-label')).toBe('마감 임박 공고')
    expect(rail.attributes('tabindex')).toBe('0')
  })

  it('[3] 4장이면 4장이 모두 줄에 있고 slider 「1 / 2」이다', () => {
    const w = mountHome({ data: homeData({ closing: bids(1, 4) }) })
    const sec = closing(w)

    expect(dots(sec)).toBe('1 / 2')
    expect(titlesIn(sec)).toEqual(rangeTitles(1, 4))
  })

  it.each([1, 2, 3])('[3] %i장이면 넘기기 버튼과 쪽 번호가 없다', (count) => {
    const w = mountHome({ data: homeData({ closing: bids(1, count) }) })
    const sec = closing(w)

    expect(titlesIn(sec)).toHaveLength(count)
    expect(button(sec, '이전 공고')).toBeUndefined()
    expect(button(sec, '다음 공고')).toBeUndefined()
    expect(button(sec, '자동 넘김 멈춤')).toBeUndefined()
    expect(sec.find('[role="slider"]').exists()).toBe(false)
  })

  it('[3] 8장이 오면 앞 6장만 줄에 있고 slider 「1 / 4」이다', () => {
    const w = mountHome({ data: homeData({ closing: bids(1, 8) }) })
    const sec = closing(w)

    expect(dots(sec)).toBe('1 / 4')
    expect(titlesIn(sec)).toEqual(rangeTitles(1, 6))
  })

  it('[3] data가 바뀌면 카드 줄을 새로 그린다 (처음 카드부터)', async () => {
    const w = mountHome({ data: homeData() })
    const before = closing(w).find('.ui-card-rail').element

    await w.setProps({ data: homeData({ closing: bids(201, 6) }) })

    expect(closing(w).find('.ui-card-rail').element).not.toBe(before)
    expect(dots(closing(w))).toBe('1 / 4')
    expect(titlesIn(closing(w))).toEqual(rangeTitles(201, 206))
  })

  it('[4] 오늘 구역: 제목에 totalCount, 안내 문구 없음, 받은 순서 그대로 3줄, 넘기기 없음, 「전체 공고 보기 →」는 제목 줄 한 곳만 /bids (01.33 4번)', async () => {
    const w = mountHome({ data: homeData({ today: bids(101, 6), totalCount: 48 }) })
    await flushPromises() // 분야 목록(실패)을 받은 뒤 오늘 3줄 (01.33)
    const sec = today(w)

    expect(sec.find('h2').text()).toBe('오늘 올라온 공고 · 48건')
    expect(sec.text()).not.toContain('오늘 나라장터에 올라온 용역 공고입니다')
    expect(titlesIn(sec)).toEqual(rangeTitles(101, 103))
    expect(button(sec, '이전 공고')).toBeUndefined()
    expect(button(sec, '다음 공고')).toBeUndefined()
    expect(sec.text()).not.toMatch(/\d\d \/ \d\d/)

    const links = sec.findAll('a').filter((a) => a.text() === '전체 공고 보기 →')
    expect(links).toHaveLength(1)
    expect(links[0].attributes('href')).toBe('/bids')
    // 링크는 제목과 같은 머리 줄에 있고, 목록 아래 링크는 없다
    expect(sec.find('.home-sections__head [data-testid="today-all"]').exists()).toBe(true)
    expect(sec.find('[data-testid="today-all-bottom"]').exists()).toBe(false)
  })

  it('[4] 오늘 구역에 4개 넘게 오면 앞 3개만 보인다', async () => {
    const w = mountHome({ data: homeData({ today: bids(101, 8) }) })
    await flushPromises() // 분야 목록(실패)을 받은 뒤 오늘 3줄 (01.33)

    expect(titlesIn(today(w))).toEqual(rangeTitles(101, 103))
  })

  it('[5] 같은 공고가 두 구역에 있으면 두 곳 모두 카드가 보인다', async () => {
    const same = bid(7, { title: '두 구역에 모두 있는 공고' })
    const w = mountHome({
      data: homeData({ closing: [same, ...bids(1, 2)], today: [same, ...bids(101, 2)] }),
    })
    await flushPromises() // 분야 목록(실패)을 받은 뒤 오늘 3줄 (01.33)

    expect(titlesIn(closing(w))).toContain('두 구역에 모두 있는 공고')
    expect(titlesIn(today(w))).toContain('두 구역에 모두 있는 공고')
  })

  it('[6] 마감 임박이 비면 문구를 보이고 제목·넘기기 없음, 오늘 구역은 그대로다', async () => {
    const w = mountHome({ data: homeData({ closing: [] }) })
    await flushPromises() // 분야 목록(실패)을 받은 뒤 오늘 3줄 (01.33)

    expect(closing(w).find('h2').text()).toBe('마감 임박 · D-3')
    expect(closing(w).text()).toContain('3일 안에 마감되는 공고가 없습니다')
    expect(titlesIn(closing(w))).toHaveLength(0)
    expect(button(closing(w), '다음 공고')).toBeUndefined()
    expect(titlesIn(today(w))).toHaveLength(3)
    expect(today(w).text()).not.toContain('오늘 올라온 공고가 아직 없습니다')
  })

  it('[6] 오늘 구역이 비면 문구를 보이고 「전체 공고 보기 →」는 그대로다', async () => {
    const w = mountHome({ data: homeData({ today: [], totalCount: 0 }) })
    await flushPromises() // 분야 목록(실패)을 받은 뒤 오늘 3줄 (01.33)

    expect(today(w).text()).toContain('오늘 올라온 공고가 아직 없습니다')
    expect(titlesIn(today(w))).toHaveLength(0)
    expect(
      today(w)
        .findAll('a')
        .some((a) => a.text() === '전체 공고 보기 →'),
    ).toBe(true)
    expect(closing(w).text()).not.toContain('3일 안에 마감되는 공고가 없습니다')
  })

  it('[6] 둘 다 비어도 각각 문구가 보인다', async () => {
    const w = mountHome({ data: homeData({ closing: [], today: [], totalCount: 0 }) })
    await flushPromises() // 분야 목록(실패)을 받은 뒤 오늘 3줄 (01.33)

    expect(closing(w).text()).toContain('3일 안에 마감되는 공고가 없습니다')
    expect(today(w).text()).toContain('오늘 올라온 공고가 아직 없습니다')
    expect(
      today(w)
        .findAll('a')
        .some((a) => a.text() === '전체 공고 보기 →'),
    ).toBe(true)
  })

  it('[7] 로딩: 두 제목(건수·기준 시각 없이), 스켈레톤 마감 임박 3장·오늘 3줄, 카드·버튼 없음', () => {
    const w = mountHome({ status: 'loading', data: null })

    expect(closing(w).find('h2').text()).toBe('마감 임박 · D-3')
    expect(closing(w).text()).not.toContain('마감이 가까운 공고부터 보여 드립니다')
    expect(closing(w).text()).not.toContain('기준')
    expect(today(w).find('h2').text()).toBe('오늘 올라온 공고')
    expect(closing(w).findAll('.bid-card-skeleton')).toHaveLength(3)
    expect(today(w).findAll('.bid-card-skeleton')).toHaveLength(3)
    expect(w.findAll('h3')).toHaveLength(0)
    expect(w.text()).not.toContain(ERROR_TEXT)
    expect(retryButtons(w)).toHaveLength(0)
  })

  it('[7] 로딩 알림은 한 번: role="status" 하나, 스켈레톤은 aria-hidden, role="alert" 없음', () => {
    const w = mountHome({ status: 'loading', data: null })

    const statuses = w.findAll('[role="status"]')
    expect(statuses).toHaveLength(1)
    expect(statuses[0].text()).toBe('공고를 불러오는 중입니다')
    expect(w.findAll('[role="alert"]')).toHaveLength(0)
    expect(w.findAll('[aria-live]')).toHaveLength(0)
    for (const skeleton of w.findAll('.bid-card-skeleton')) {
      expect(skeleton.element.closest('[aria-hidden="true"]')).not.toBeNull()
    }
    expect(statuses[0].element.closest('[aria-hidden="true"]')).toBeNull()
  })

  it('[7] status가 ready여도 data가 null이면 로딩으로 보인다', () => {
    const w = mountHome({ status: 'ready', data: null })

    expect(w.findAll('.bid-card-skeleton')).toHaveLength(6)
    expect(w.findAll('[role="status"]')).toHaveLength(1)
  })

  it('[8] 실패: 두 제목(건수 없음), 구역마다 문구와 「다시 시도」, 카드·스켈레톤 없음', () => {
    const w = mountHome({ status: 'error', data: null })

    expect(closing(w).find('h2').text()).toBe('마감 임박 · D-3')
    expect(today(w).find('h2').text()).toBe('오늘 올라온 공고')
    for (const sec of [closing(w), today(w)]) {
      expect(sec.text()).toContain(ERROR_TEXT)
      expect(retryButtons(sec)).toHaveLength(1)
    }
    expect(w.findAll('h3')).toHaveLength(0)
    expect(w.find('.bid-card-skeleton').exists()).toBe(false)
  })

  it('[8] 실패 알림은 한 번: 두 구역이 모두 실패해도 role="alert"는 하나다', () => {
    const w = mountHome({ status: 'error', data: null })

    const alerts = w.findAll('[role="alert"]')
    expect(alerts).toHaveLength(1)
    expect(alerts[0].text()).toBe(ERROR_TEXT)
    expect(w.findAll('[role="status"]')).toHaveLength(0)
  })

  it.each([
    ['마감 임박', closing],
    ['오늘 올라온', today],
  ])('[8] %s 구역 「다시 시도」를 눌러도 retry는 한 번이다', async (_name, pick) => {
    const w = mountHome({ status: 'error', data: null })

    await retryButtons(pick(w))[0].trigger('click')

    expect(w.emitted('retry')).toHaveLength(1)
  })

  it('[8] retrying이면 두 버튼 모두 막히고 눌러도 retry가 없다', async () => {
    const w = mountHome({ status: 'error', data: null, retrying: true })

    const buttons = retryButtons(w)
    expect(buttons).toHaveLength(2)
    for (const b of buttons) {
      expect(b.attributes('disabled')).toBeDefined()
      await b.trigger('click')
    }

    expect(w.emitted('retry')).toBeUndefined()
  })

  // BUG-604: 카드가 1~2장이면 왼쪽에 붙고 오른쪽 열이 비던 문제. 마감 임박 카드 줄만 가운데로 모은다.
  // 카드(h3)를 품은 .v-row를 찾는다 (스켈레톤 줄·인덱스 추측 아님).
  const cardRowIn = (section) =>
    section.findAll('.v-row').find((row) => row.findAll('h3').length > 0)

  it('[9] BUG-604 마감 임박 카드가 2장이면 카드 줄이 가운데 정렬(justify-center)이다', () => {
    const w = mountHome({ data: homeData({ closing: bids(1, 2) }) })

    const row = cardRowIn(closing(w))
    expect(row).toBeDefined()
    expect(row.findAll('h3')).toHaveLength(2)
    expect(row.classes()).toContain('justify-center')
  })

  // FR-BID-01.14 (디자인 시안 v2 F1 377:10715): 오늘 올라온 공고는 3열 카드 그리드에서 줄 목록으로 바뀌었다.
  // 가운데로 모이는 카드 줄이 없다는 BUG-604의 뜻은 그대로 본다 (줄은 본문 폭 전체).
  it('[9] BUG-604 오늘 올라온 공고는 카드 줄(v-row)이 아니라 줄 목록 3줄이다', async () => {
    const w = mountHome({ data: homeData({ closing: bids(1, 2) }) })
    await flushPromises() // 분야 목록(실패)을 받은 뒤 오늘 3줄 (01.33)

    expect(cardRowIn(today(w))).toBeUndefined()
    const rows = today(w).findAll('.home-sections__list .bid-row')
    expect(rows).toHaveLength(3)
    expect(rows.map((row) => row.find('h3').text())).toEqual(rangeTitles(101, 103))
  })
})

// FR-BID-01.17의 양옆 꾸밈 카드 · 가장자리 그라데이션은 카드 줄이 실제로 옆으로 넘어가면서(FR-BID-01.20 A6) 없앴다.
describe('마감 임박 카드 줄 (FR-BID-01.20 A6)', () => {
  it('양옆 꾸밈 카드 · 가장자리 그라데이션 · 진행 가로선이 없다', () => {
    const w = mountHome({ data: homeData({ closing: bids(1, 6) }) })

    expect(closing(w).find('[data-testid="closing-peek-left"]').exists()).toBe(false)
    expect(closing(w).find('[data-testid="closing-peek-right"]').exists()).toBe(false)
    expect(closing(w).find('.home-sections__fade').exists()).toBe(false)
    expect(closing(w).find('.home-sections__progress').exists()).toBe(false)
  })
})

// FR-BID-01.19 로그인 메인 목록 줄이기를 FR-BID-01.20 A3 · A8이 두 홈 공통으로 바꿨다 (오늘 올라온 공고 3줄 · 모든 구역 멈춤)
describe('HomeSections 오늘 올라온 공고 3줄 · 구역 멈춤 (FR-BID-01.20)', () => {
  it('[1] 오늘 올라온 공고는 앞 3개만, 제목의 전체 건수와 「전체 공고 보기 →」는 그대로', async () => {
    const w = mountHome({ data: homeData({ today: bids(101, 6), totalCount: 48 }) })
    await flushPromises() // 분야 목록(실패)을 받은 뒤 오늘 3줄 (01.33)

    expect(titlesIn(today(w))).toEqual(rangeTitles(101, 103))
    expect(today(w).find('h2').text()).toBe('오늘 올라온 공고 · 48건')
    expect(today(w).find('a[href="/bids"]').text()).toBe('전체 공고 보기 →')
  })

  it('[1] 불러오는 중 자리도 3줄이다', () => {
    const w = mountHome({ status: 'loading' })

    expect(today(w).findAll('.home-sections__row-skeleton')).toHaveLength(3)
  })

  // FR-BID-01.53 (요구사항 변경, D-111): 전에는 두 구역에 한 화면 높이 · 멈춤(home-snap)이 있다고 기대했다. 이제 멈춤 없이 같은 띠(band) 여백이다
  it('[3] 오늘 · 마감 임박 구역은 멈춤(home-snap) 없이 같은 띠(home-sections__band)다', () => {
    const w = mountHome({ data: homeData() })

    for (const section of [today(w), closing(w)]) {
      expect(section.classes()).not.toContain('home-snap')
      expect(section.classes()).toContain('home-sections__band')
    }
  })

  it('[4] 마감 임박은 6장이 한 줄에 모두 있고 slider 「1 / 4」이다', () => {
    const w = mountHome({ data: homeData({ closing: bids(1, 8) }) })

    expect(titlesIn(closing(w))).toEqual(rangeTitles(1, 6))
    expect(dots(closing(w))).toBe('1 / 4')
  })
})

// FR-BID-01.27: 1200 이상 · 4건 이상이면 양옆 카드(앞에 마지막 공고 · 뒤에 처음 공고들)가 꾸밈으로 붙는다
describe('HomeSections 마감 임박 양옆 카드 (FR-BID-01.27)', () => {
  const stubWidth = (wide) =>
    vi.stubGlobal(
      'matchMedia',
      vi.fn((query) => ({
        // 폭을 숫자로 흉내 내 min-width 값과 비교한다. 좁은 쪽은 1000px(960 이상 · 1200 미만, 지시 14-2)
        matches: Number(/min-width:\s*(\d+)/.exec(query)?.[1] ?? Infinity) <= (wide ? 1920 : 1000),
        addEventListener() {},
        removeEventListener() {},
      })),
    )

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  const clonesIn = (section) => section.findAll('[data-testid="rail-clone"]')

  it('6장: 앞에 5 · 6번째, 뒤에 1~5번째 공고가 누를 수 없는 꾸밈 카드로 붙고, 진짜 카드(h3)는 6장 그대로다', async () => {
    stubWidth(true)
    const w = mountHome({ data: homeData() })
    await flushPromises()
    const sec = closing(w)

    const clones = clonesIn(sec)
    expect(clones.map((c) => c.find('.bid-card__title').text())).toEqual([
      ...rangeTitles(5, 6),
      ...rangeTitles(1, 5),
    ])
    for (const clone of clones) {
      expect(clone.attributes('aria-hidden')).toBe('true')
      expect(clone.attributes('inert')).toBeDefined()
      expect(clone.find('h3, a').exists()).toBe(false)
    }
    expect(titlesIn(sec)).toEqual(rangeTitles(1, 6))
    expect(sec.find('.ui-card-rail').classes()).toContain('ui-card-rail--loop')
  })

  it.each([
    ['3장 이하', 3, true],
    // 12/09 지시 14-2: 기준을 960 → 1200으로 올려 1000px(전에는 양옆 카드)에서 없는지 본다
    ['1200 미만(1000px)', 6, false],
  ])('%s이면 양옆 카드가 없다', async (_, count, wide) => {
    stubWidth(wide)
    const w = mountHome({ data: homeData({ closing: bids(1, count) }) })
    await flushPromises()

    expect(clonesIn(closing(w))).toHaveLength(0)
    expect(titlesIn(closing(w))).toEqual(rangeTitles(1, count))
  })
})

// FR-BID-01.33 5번(배포 검수 7, 시안 377:10569): 오늘 구역 분야 카드
describe('HomeSections 오늘 분야 카드 (FR-BID-01.33)', () => {
  const tabs = (w) => today(w).findAll('[data-testid="today-field"]')
  const selectedName = (w) =>
    tabs(w)
      .find((t) => t.attributes('aria-selected') === 'true')
      .find('.today-fields__name')
      .text()
  const home = () => homeData({ totalCount: 12, fields: todayFields() })

  afterEach(() => vi.useRealTimers())

  // FR-BID-01.41 4 (요구사항 변경): 제목 옆 「전체 공고 보기 →」는 분야를 따라가지 않고 늘 /bids이고, 그 분야 검색은 목록 아래 「이 분야 전체 보기 →」가 한다 (전에는 제목 옆 링크가 그 분야 검색이라고 기대했다)
  // BUG-1349 (요구사항 변경): 카드 이름 · 건수와 줄은 분류 목록 · 검색 API가 아니라 today.fields에서 온다 (전에는 getCategories 150건 · searchBids 호출을 기대했다)
  it('today.fields의 분야 3장(이름 · 건수)과 첫 분야 줄 4개가 보이고, 「이 분야 전체 보기 →」는 그 분야 검색, 제목 옆은 늘 /bids다', async () => {
    const w = mountHome({ data: home() })
    await flushPromises()

    expect(tabs(w).map((t) => t.text())).toEqual(['ICT 서비스7건', '시설관리3건', '학술연구2건'])
    expect(today(w).find('[role="tablist"]').exists()).toBe(true)
    expect(selectedName(w)).toBe('ICT 서비스')
    expect(searchBids).not.toHaveBeenCalled()
    expect(visibleTitlesIn(today(w))).toEqual(rangeTitles(301, 304))
    expect(today(w).find('[data-testid="today-all"]').attributes('href')).toBe('/bids')
    const more = today(w).find('[data-testid="today-field-all"]')
    expect(more.text()).toBe('이 분야 전체 보기 →')
    expect(more.attributes('href')).toBe('/bids?category=ICT+%EC%84%9C%EB%B9%84%EC%8A%A4')
  })

  it('분야 카드를 누르면 그 분야 줄로 바뀌고, 3초 지나면 다음 분야(마지막 다음은 처음)로 넘어간다', async () => {
    vi.useFakeTimers()
    const w = mountHome({ data: home() })
    await flushPromises()

    await tabs(w)[2].trigger('click')
    await flushPromises()
    expect(selectedName(w)).toBe('학술연구')
    expect(visibleTitlesIn(today(w))).toEqual(rangeTitles(501, 502))

    expect(today(w).text()).toContain('3초마다 자동 전환 · 마우스를 올리면 멈춥니다')
    vi.advanceTimersByTime(2999)
    await flushPromises()
    expect(selectedName(w)).toBe('학술연구')
    vi.advanceTimersByTime(1)
    await flushPromises()
    expect(selectedName(w)).toBe('ICT 서비스')
    vi.advanceTimersByTime(3000)
    await flushPromises()
    expect(selectedName(w)).toBe('시설관리')
  })

  it('마우스가 구역 안에 있으면 넘어가지 않는다', async () => {
    vi.useFakeTimers()
    const w = mountHome({ data: home() })
    await flushPromises()

    await today(w).find('[data-testid="today-fields"]').trigger('pointerenter')
    vi.advanceTimersByTime(12000)
    await flushPromises()
    expect(selectedName(w)).toBe('ICT 서비스')
  })

  // BUG-1349 (요구사항 변경): 분류 목록을 따로 받지 않아 「분류 목록 불러오는 중 뼈대 7개」 상태가 없다.
  // 홈 데이터를 불러오는 중에는 오늘 3줄 뼈대만 있고, 데이터가 오면(분야 없음) 오늘 3줄이다.
  it('홈 데이터를 불러오는 중에는 오늘 3줄 뼈대만 있고(분야 뼈대 없음), 분야가 없는 데이터가 오면 오늘 공고 3줄이다', async () => {
    const w = mountHome({ status: 'loading' })
    await flushPromises()

    expect(today(w).findAll('.home-sections__row-skeleton')).toHaveLength(3)
    expect(today(w).find('[data-testid="today-fields-loading"]').exists()).toBe(false)
    expect(titlesIn(today(w))).toEqual([])

    await w.setProps({ status: 'ready', data: homeData({ today: bids(101, 6) }) })
    await flushPromises()
    expect(today(w).find('[data-testid="today-fields-loading"]').exists()).toBe(false)
    expect(titlesIn(today(w))).toEqual(rangeTitles(101, 103))
    expect(getCategories).not.toHaveBeenCalled()
  })

  it('today.fields가 비면 분야 카드 없이 오늘 공고 3줄이다', async () => {
    const w = mountHome({ data: homeData({ today: bids(101, 6), fields: [] }) })
    await flushPromises()

    expect(tabs(w)).toHaveLength(0)
    expect(titlesIn(today(w))).toEqual(rangeTitles(101, 103))
    expect(searchBids).not.toHaveBeenCalled()
  })
})

// BUG-1349: 분야 카드 건수가 「오늘 올라온 공고 · N건」보다 컸다 (분류 목록의 마감 전 전체 건수 · 검색 API 분야 최신 줄을 따로 불러서).
// 홈 응답 today.fields(07: 오늘 건수 많은 중분류 최대 3개 · items 분야마다 오늘 최신순 최대 5개)를 그대로 쓴다.
describe('HomeSections 오늘 분야 카드는 today.fields를 쓴다 (BUG-1349)', () => {
  const tabs = (w) => today(w).findAll('[data-testid="today-field"]')
  const selectedName = (w) =>
    tabs(w)
      .find((t) => t.attributes('aria-selected') === 'true')
      .find('.today-fields__name')
      .text()

  it('[재현] 분야 카드 이름 · 건수가 today.fields 그대로이고 각 건수는 오늘 올라온 공고 건수를 넘지 않는다', async () => {
    const w = mountHome({ data: homeData({ totalCount: 12, fields: todayFields() }) })
    await flushPromises()

    expect(tabs(w).map((t) => t.text())).toEqual(['ICT 서비스7건', '시설관리3건', '학술연구2건'])
    const counts = tabs(w).map((t) =>
      Number(t.find('.today-fields__count').text().replace('건', '')),
    )
    counts.forEach((count) => expect(count).toBeLessThanOrEqual(12))
    expect(today(w).find('h2').text()).toBe('오늘 올라온 공고 · 12건')
  })

  it('[재현] 첫 분야 줄은 그 분야 items 앞 4개이고(5번째는 없다), 분류 목록 · 검색 API는 부르지 않는다', async () => {
    const w = mountHome({ data: homeData({ totalCount: 12, fields: todayFields() }) })
    await flushPromises()

    expect(selectedName(w)).toBe('ICT 서비스')
    expect(visibleTitlesIn(today(w))).toEqual(rangeTitles(301, 304))
    expect(getCategories).not.toHaveBeenCalled()
    expect(searchBids).not.toHaveBeenCalled()
  })

  it('다른 분야 카드를 누르면 그 분야 items 줄로 바뀌고 API는 계속 부르지 않는다', async () => {
    const w = mountHome({ data: homeData({ totalCount: 12, fields: todayFields() }) })
    await flushPromises()

    await tabs(w)[1].trigger('click')
    await flushPromises()

    expect(selectedName(w)).toBe('시설관리')
    expect(visibleTitlesIn(today(w))).toEqual(rangeTitles(401, 403))
    expect(getCategories).not.toHaveBeenCalled()
    expect(searchBids).not.toHaveBeenCalled()
  })

  it('today.fields가 빈 배열이면 분야 카드 없이 오늘 공고 3줄이고 API는 부르지 않는다', async () => {
    const w = mountHome({ data: homeData({ today: bids(101, 6), totalCount: 6, fields: [] }) })
    await flushPromises()

    expect(tabs(w)).toHaveLength(0)
    expect(titlesIn(today(w))).toEqual(rangeTitles(101, 103))
    expect(getCategories).not.toHaveBeenCalled()
    expect(searchBids).not.toHaveBeenCalled()
  })

  it('today.fields가 없는 응답도 분야 카드 없이 오늘 공고 3줄이다', async () => {
    const data = homeData({ today: bids(101, 6), totalCount: 6 })
    delete data.today.fields
    const w = mountHome({ data })
    await flushPromises()

    expect(tabs(w)).toHaveLength(0)
    expect(titlesIn(today(w))).toEqual(rangeTitles(101, 103))
    expect(getCategories).not.toHaveBeenCalled()
    expect(searchBids).not.toHaveBeenCalled()
  })
})
