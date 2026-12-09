// FR-USER-02.11 (디자인 시안 v2): 빈 · 오류 안내 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import HomeSections from '@/components/HomeSections.vue'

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
  collectedAt,
} = {}) {
  return {
    collectedAt: collectedAt === undefined ? '2026-12-03T10:00:00+09:00' : collectedAt,
    closingSoon: { totalCount: closing.length, items: closing },
    today: { totalCount, items: today },
  }
}

let router
let wrapper

beforeEach(async () => {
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
const rangeTitles = (from, to) =>
  Array.from({ length: to - from + 1 }, (_, i) => `테스트 공고 ${from + i}`)
const button = (root, label) =>
  root.findAll('button').find((b) => b.attributes('aria-label') === label)
const retryButtons = (w) => w.findAll('button').filter((b) => b.text() === RETRY_TEXT)

describe('HomeSections', () => {
  it('[1] 마감 임박 머리: 제목 「마감 임박 · D-3 이내」와 기준 시각이 붙은 소제목', () => {
    const w = mountHome({ data: homeData() })

    expect(closing(w).find('h2').text()).toBe('마감 임박 · D-3 이내')
    expect(closing(w).text()).toContain(
      '마감이 가까운 공고부터 보여 드립니다 · 12월 3일 10:00 기준',
    )
  })

  it('[1] collectedAt이 null이면 소제목에 기준 시각이 없다', () => {
    const w = mountHome({ data: homeData({ collectedAt: null }) })

    const text = closing(w).text()
    expect(text).toContain('마감이 가까운 공고부터 보여 드립니다')
    expect(text).not.toContain('기준')
    expect(text).not.toMatch(/보여 드립니다 ·/)
  })

  it('[2] 6장: 「01 / 02」와 1~3번째 카드, 첫 쪽 ‹ 막힘, › 누르면 4~6번째와 「02 / 02」, 마지막 쪽 › 막힘', async () => {
    const w = mountHome({ data: homeData() })
    const sec = closing(w)

    expect(sec.text()).toContain('01 / 02')
    expect(titlesIn(sec)).toEqual(rangeTitles(1, 3))
    expect(button(sec, '이전 공고').attributes('disabled')).toBeDefined()
    expect(button(sec, '다음 공고').attributes('disabled')).toBeUndefined()

    await button(sec, '다음 공고').trigger('click')

    expect(sec.text()).toContain('02 / 02')
    expect(titlesIn(sec)).toEqual(rangeTitles(4, 6))
    expect(button(sec, '다음 공고').attributes('disabled')).toBeDefined()
    expect(button(sec, '이전 공고').attributes('disabled')).toBeUndefined()

    await button(sec, '이전 공고').trigger('click')
    expect(titlesIn(sec)).toEqual(rangeTitles(1, 3))
  })

  it('[2] ‹ › 버튼은 읽기 프로그램용 이름(「이전 공고」·「다음 공고」)을 가진다', () => {
    const w = mountHome({ data: homeData() })

    expect(button(closing(w), '이전 공고')).toBeDefined()
    expect(button(closing(w), '다음 공고')).toBeDefined()
  })

  it('[3] 4장이면 둘째 쪽에 1장이다', async () => {
    const w = mountHome({ data: homeData({ closing: bids(1, 4) }) })
    const sec = closing(w)

    expect(sec.text()).toContain('01 / 02')
    expect(titlesIn(sec)).toEqual(rangeTitles(1, 3))

    await button(sec, '다음 공고').trigger('click')

    expect(sec.text()).toContain('02 / 02')
    expect(titlesIn(sec)).toEqual(rangeTitles(4, 4))
  })

  it.each([1, 2, 3])('[3] %i장이면 넘기기 버튼과 쪽 번호가 없다', (count) => {
    const w = mountHome({ data: homeData({ closing: bids(1, count) }) })
    const sec = closing(w)

    expect(titlesIn(sec)).toHaveLength(count)
    expect(button(sec, '이전 공고')).toBeUndefined()
    expect(button(sec, '다음 공고')).toBeUndefined()
    expect(sec.text()).not.toMatch(/\d\d \/ \d\d/)
  })

  it('[3] 8장이 오면 앞 6장만, 2쪽이다', async () => {
    const w = mountHome({ data: homeData({ closing: bids(1, 8) }) })
    const sec = closing(w)

    expect(sec.text()).toContain('01 / 02')
    await button(sec, '다음 공고').trigger('click')

    expect(titlesIn(sec)).toEqual(rangeTitles(4, 6))
    expect(sec.text()).toContain('02 / 02')
    expect(button(sec, '다음 공고').attributes('disabled')).toBeDefined()
  })

  it('[3] data가 바뀌면 첫 쪽으로 돌아간다', async () => {
    const w = mountHome({ data: homeData() })
    await button(closing(w), '다음 공고').trigger('click')
    expect(closing(w).text()).toContain('02 / 02')

    await w.setProps({ data: homeData({ closing: bids(201, 6) }) })

    expect(closing(w).text()).toContain('01 / 02')
    expect(titlesIn(closing(w))).toEqual(rangeTitles(201, 203))
  })

  it('[4] 오늘 구역: 제목에 totalCount, 소제목, 받은 순서 그대로 최대 6장, 넘기기 없음, 「전체 공고 보기 →」는 /bids', () => {
    const w = mountHome({ data: homeData({ today: bids(101, 6), totalCount: 48 }) })
    const sec = today(w)

    expect(sec.find('h2').text()).toBe('오늘 올라온 공고 · 48건')
    expect(sec.text()).toContain('오늘 나라장터에 올라온 용역 공고입니다')
    expect(titlesIn(sec)).toEqual(rangeTitles(101, 106))
    expect(button(sec, '이전 공고')).toBeUndefined()
    expect(button(sec, '다음 공고')).toBeUndefined()
    expect(sec.text()).not.toMatch(/\d\d \/ \d\d/)

    const link = sec.findAll('a').find((a) => a.text() === '전체 공고 보기 →')
    expect(link.attributes('href')).toBe('/bids')
  })

  it('[4] 오늘 구역에 7장 넘게 오면 앞 6장만 보인다', () => {
    const w = mountHome({ data: homeData({ today: bids(101, 8) }) })

    expect(titlesIn(today(w))).toEqual(rangeTitles(101, 106))
  })

  it('[5] 같은 공고가 두 구역에 있으면 두 곳 모두 카드가 보인다', () => {
    const same = bid(7, { title: '두 구역에 모두 있는 공고' })
    const w = mountHome({
      data: homeData({ closing: [same, ...bids(1, 2)], today: [same, ...bids(101, 2)] }),
    })

    expect(titlesIn(closing(w))).toContain('두 구역에 모두 있는 공고')
    expect(titlesIn(today(w))).toContain('두 구역에 모두 있는 공고')
  })

  it('[6] 마감 임박이 비면 문구를 보이고 제목·넘기기 없음, 오늘 구역은 그대로다', () => {
    const w = mountHome({ data: homeData({ closing: [] }) })

    expect(closing(w).find('h2').text()).toBe('마감 임박 · D-3 이내')
    expect(closing(w).text()).toContain('3일 안에 마감되는 공고가 없습니다')
    expect(titlesIn(closing(w))).toHaveLength(0)
    expect(button(closing(w), '다음 공고')).toBeUndefined()
    expect(titlesIn(today(w))).toHaveLength(6)
    expect(today(w).text()).not.toContain('오늘 올라온 공고가 아직 없습니다')
  })

  it('[6] 오늘 구역이 비면 문구를 보이고 「전체 공고 보기 →」는 그대로다', () => {
    const w = mountHome({ data: homeData({ today: [], totalCount: 0 }) })

    expect(today(w).text()).toContain('오늘 올라온 공고가 아직 없습니다')
    expect(titlesIn(today(w))).toHaveLength(0)
    expect(
      today(w)
        .findAll('a')
        .some((a) => a.text() === '전체 공고 보기 →'),
    ).toBe(true)
    expect(closing(w).text()).not.toContain('3일 안에 마감되는 공고가 없습니다')
  })

  it('[6] 둘 다 비어도 각각 문구가 보인다', () => {
    const w = mountHome({ data: homeData({ closing: [], today: [], totalCount: 0 }) })

    expect(closing(w).text()).toContain('3일 안에 마감되는 공고가 없습니다')
    expect(today(w).text()).toContain('오늘 올라온 공고가 아직 없습니다')
    expect(
      today(w)
        .findAll('a')
        .some((a) => a.text() === '전체 공고 보기 →'),
    ).toBe(true)
  })

  it('[7] 로딩: 두 제목(건수·기준 시각 없이), 스켈레톤 마감 임박 3장·오늘 6장, 카드·버튼 없음', () => {
    const w = mountHome({ status: 'loading', data: null })

    expect(closing(w).find('h2').text()).toBe('마감 임박 · D-3 이내')
    expect(closing(w).text()).toContain('마감이 가까운 공고부터 보여 드립니다')
    expect(closing(w).text()).not.toContain('기준')
    expect(today(w).find('h2').text()).toBe('오늘 올라온 공고')
    expect(closing(w).findAll('.bid-card-skeleton')).toHaveLength(3)
    expect(today(w).findAll('.bid-card-skeleton')).toHaveLength(6)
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

    expect(w.findAll('.bid-card-skeleton')).toHaveLength(9)
    expect(w.findAll('[role="status"]')).toHaveLength(1)
  })

  it('[8] 실패: 두 제목(건수 없음), 구역마다 문구와 「다시 시도」, 카드·스켈레톤 없음', () => {
    const w = mountHome({ status: 'error', data: null })

    expect(closing(w).find('h2').text()).toBe('마감 임박 · D-3 이내')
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
  it('[9] BUG-604 오늘 올라온 공고는 카드 줄(v-row)이 아니라 줄 목록 6줄이다', () => {
    const w = mountHome({ data: homeData({ closing: bids(1, 2) }) })

    expect(cardRowIn(today(w))).toBeUndefined()
    const rows = today(w).findAll('.home-sections__list .bid-row')
    expect(rows).toHaveLength(6)
    expect(rows.map((row) => row.find('h3').text())).toEqual(rangeTitles(101, 106))
  })
})

// FR-BID-01.17 (디자이너 검수 2차, 시안 377:10612): 가운데 3장 + 양옆에 살짝 보이는 카드 + 가장자리 그라데이션.
// 양옆 카드는 꾸밈(aria-hidden · inert, 제목은 h3가 아님)이고 4건 이상일 때 앞 · 뒤 쪽 공고를 돌려 보인다.
describe('마감 임박 양옆 카드 (FR-BID-01.17)', () => {
  const peek = (w, side) => closing(w).find(`[data-testid="closing-peek-${side}"]`)

  it('6장 첫 쪽: 왼쪽은 6번째, 오른쪽은 4번째 공고이고 누를 수 없는 꾸밈이다', () => {
    const w = mountHome({ data: homeData({ closing: bids(1, 6) }) })

    expect(peek(w, 'left').text()).toContain(rangeTitles(6, 6)[0])
    expect(peek(w, 'right').text()).toContain(rangeTitles(4, 4)[0])
    for (const side of ['left', 'right']) {
      expect(peek(w, side).attributes('aria-hidden')).toBe('true')
      expect(peek(w, side).attributes('inert')).toBeDefined()
      expect(peek(w, side).find('a, button, h3').exists()).toBe(false)
    }
    expect(titlesIn(closing(w))).toEqual(rangeTitles(1, 3))
    expect(closing(w).findAll('.home-sections__fade')).toHaveLength(2)
  })

  it('다음 쪽으로 넘기면 양옆 카드도 그 쪽의 앞 · 뒤로 바뀐다', async () => {
    const w = mountHome({ data: homeData({ closing: bids(1, 6) }) })

    await button(closing(w), '다음 공고').trigger('click')
    expect(peek(w, 'left').text()).toContain(rangeTitles(3, 3)[0])
    expect(peek(w, 'right').text()).toContain(rangeTitles(1, 1)[0])
  })

  // PR #1102 리뷰: 3의 배수가 아니면 마지막 쪽 오른쪽이 첫 공고가 아니었다 (4건은 양옆에 같은 공고).
  it.each([
    [4, 3],
    [5, 3],
  ])('%i장 마지막 쪽: 왼쪽은 %i번째, 오른쪽은 첫 공고다', async (count, leftNo) => {
    const w = mountHome({ data: homeData({ closing: bids(1, count) }) })

    await button(closing(w), '다음 공고').trigger('click')
    expect(titlesIn(closing(w))).toEqual(rangeTitles(4, count))
    expect(peek(w, 'left').text()).toContain(rangeTitles(leftNo, leftNo)[0])
    expect(peek(w, 'right').text()).toContain(rangeTitles(1, 1)[0])
    expect(peek(w, 'right').text()).not.toContain(rangeTitles(2, 2)[0])
    expect(peek(w, 'right').text()).not.toContain(rangeTitles(3, 3)[0])
  })

  it('3장 이하이면 양옆 카드가 없다 (없는 공고를 만들지 않는다)', () => {
    const w = mountHome({ data: homeData({ closing: bids(1, 3) }) })

    expect(peek(w, 'left').exists()).toBe(false)
    expect(peek(w, 'right').exists()).toBe(false)
  })
})

// FR-BID-01.19 로그인 메인 목록 줄이기 (BID.md 1 · 3 · 4번)
describe('HomeSections 로그인 메인(member) (FR-BID-01.19)', () => {
  it('[1] 오늘 올라온 공고는 앞 3개만, 제목의 전체 건수와 「전체 공고 보기 →」는 그대로', () => {
    const w = mountHome({ member: true, data: homeData({ today: bids(101, 6), totalCount: 48 }) })

    expect(titlesIn(today(w))).toEqual(rangeTitles(101, 103))
    expect(today(w).find('h2').text()).toBe('오늘 올라온 공고 · 48건')
    expect(today(w).find('a[href="/bids"]').text()).toBe('전체 공고 보기 →')
  })

  it('[1] 불러오는 중 자리도 3줄이다 (로그인 전은 6줄 그대로)', () => {
    const member = mountHome({ member: true, status: 'loading' })
    expect(today(member).findAll('.home-sections__row-skeleton')).toHaveLength(3)
    member.unmount()

    const guest = mountHome({ status: 'loading' })
    expect(today(guest).findAll('.home-sections__row-skeleton')).toHaveLength(6)
  })

  it('[3] 오늘 구역은 멈춤 · 한 화면 높이(home-snap)가 없고, 마감 임박은 그대로 있다', () => {
    const w = mountHome({ member: true, data: homeData() })

    expect(today(w).classes()).not.toContain('home-snap')
    expect(closing(w).classes()).toContain('home-snap')
  })

  it('[4] 로그인 전은 그대로: 오늘 구역 최대 6개 · home-snap', () => {
    const w = mountHome({ data: homeData({ today: bids(101, 8) }) })

    expect(titlesIn(today(w))).toEqual(rangeTitles(101, 106))
    expect(today(w).classes()).toContain('home-snap')
  })

  it('[3] 마감 임박은 로그인 메인에서도 6장 · 3장씩 넘기기 그대로', () => {
    const w = mountHome({ member: true, data: homeData({ closing: bids(1, 8) }) })

    expect(titlesIn(closing(w))).toEqual(rangeTitles(1, 3))
    expect(closing(w).text()).toContain('01 / 02')
  })
})
