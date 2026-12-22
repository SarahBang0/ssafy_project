import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getBoard } from '@/api/plans'
import { getRecommendedBids } from '@/api/recommended'
import { getWatches } from '@/api/watches'
import HomeHeroVisual from '@/components/home/HomeHeroVisual.vue'
import HomeMain from '@/components/home/HomeMain.vue'
import HomePickCards from '@/components/home/HomePickCards.vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'
import { useNotificationStore } from '@/stores/notifications'

// 할 일 카드의 숫자 API는 이 파일에서 보지 않는다 (FR-BID-01.13 테스트가 본다). 늘 실패로 두어 기본 설명만 나온다.
vi.mock('@/api/plans', () => ({ getBoard: vi.fn(() => Promise.reject(new Error('mock'))) }))
vi.mock('@/api/recommended', () => ({
  getRecommendedBids: vi.fn(() => Promise.reject(new Error('mock'))),
}))
// FR-BID-01.41: 2구역 탭 「찜 진행 중」은 찜 목록을 부른다. 기본은 실패로 둔다
vi.mock('@/api/watches', async (importOriginal) => ({
  ...(await importOriginal()),
  getWatches: vi.fn(() => Promise.reject(new Error('mock'))),
}))

// FR-BID-01.12 로그인 메인 틀: 인사·제목·검색 (수용 기준 1·2)

let router
let wrapper

beforeEach(async () => {
  vi.mocked(getRecommendedBids).mockReset()
  vi.mocked(getRecommendedBids).mockRejectedValue(new Error('mock'))
  vi.mocked(getWatches).mockReset()
  vi.mocked(getWatches).mockRejectedValue(new Error('mock'))
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids', component: { template: '<div />' } },
    ],
  })
  await router.push('/')
  await router.isReady()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

function login(member) {
  useAuthStore().setLogin({ accessToken: 'access-token', member })
}

async function mountMain() {
  wrapper = mount(HomeMain, { global: { plugins: [router] }, attachTo: document.body })
  await flushPromises()
  return wrapper
}

async function search(w, text) {
  await w.find('input').setValue(text)
  await w.find('input').trigger('keydown', { key: 'Enter' })
  await flushPromises()
}

// FR-BID-01.37 L5로 기대값이 바뀜: 인사는 「{이름} 님,」만, 회사 이름은 큰 제목 가운데 줄 「{회사명}에 맞는 공고를」로 옮김
//   (회사명이 없으면 「우리 회사에 맞는 공고를」). 아래 [1] 두 개의 인사 · 제목 기대값만 바꿨다.
describe('HomeMain (FR-BID-01.12)', () => {
  it('[1] 「{이름} 님,」 인사와 회사명이 든 숫자 없는 제목, 공고명 검색 칸이 있다', async () => {
    login({ id: 1, name: '홍길동', companyName: '(주)한빛소프트' })
    const w = await mountMain()

    expect(w.find('[data-testid="home-main-greeting"]').text()).toBe('홍길동 님,')
    expect(w.find('h1').text()).toBe('오늘도 (주)한빛소프트에 맞는 공고를 찾아 드리겠습니다')
    expect(w.find('input').attributes('aria-label')).toBe('공고명 검색')
  })

  it('[1] 회사명이 없으면 인사는 「{이름} 님,」, 제목은 「우리 회사에 맞는 공고를」이다', async () => {
    login({ id: 1, name: '홍길동', companyName: null })
    const w = await mountMain()

    expect(w.find('[data-testid="home-main-greeting"]').text()).toBe('홍길동 님,')
    expect(w.find('h1').text()).toBe('오늘도 우리 회사에 맞는 공고를 찾아 드리겠습니다')
  })

  it('[2] 검색어를 쓰고 Enter를 누르면 앞뒤 공백을 뺀 검색어로 /bids?keyword=에 간다', async () => {
    login({ id: 1, name: '홍길동' })
    const w = await mountMain()

    await search(w, '  시스템 구축 ')

    expect(router.currentRoute.value.path).toBe('/bids')
    expect(router.currentRoute.value.query).toEqual({ keyword: '시스템 구축' })
  })

  it('[2] 검색어가 비어 있으면 「검색」을 눌러 /bids로 간다', async () => {
    login({ id: 1, name: '홍길동' })
    const w = await mountMain()

    await w
      .findAll('button')
      .find((b) => b.text() === '검색')
      .trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.fullPath).toBe('/bids')
  })
})

// FR-BID-01.15 (디자인 시안 v2 F2): 「AI에게 묻기」 상자(FR-AI-01.14)를 빼고(D-95), 오른쪽은 맞춤 공고 카드 묶음 + 찰떡 말풍선이다.
const PICKS = [1, 2, 3].map((n) => ({
  bidNoticeNo: `R26BK0000000${n}`,
  title: `맞춤 공고 ${n}`,
  demandAgencyName: '서울특별시교육청',
  estimatedPrice: 120000000,
  budgetAmount: null,
  closeAt: '2026-12-09T18:00:00+09:00',
}))

describe('HomeMain 맞춤 공고 카드 묶음 (FR-BID-01.15)', () => {
  // FR-MYPAGE-01.20: 비로그인 히어로 링크와 같은 모양 (밑줄 · 화살표 움직임은 공통 클래스)
  it('[01.20] 「맞춤 공고 전체 보기 →」는 ui-more-link이고 화살표는 aria-hidden 칸이다', async () => {
    const w = await mountMain()
    const link = w.find('.home-main__more')

    expect(link.text()).toBe('맞춤 공고 전체 보기 →')
    expect(link.classes()).toContain('ui-more-link')
    expect(link.find('.ui-more-link__arrow').attributes('aria-hidden')).toBe('true')
  })

  it('[4] AI 상자는 없다', async () => {
    login({ id: 1, name: '홍길동', companyName: '(주)한빛소프트' })
    const w = await mountMain()

    expect(w.find('[data-testid="home-ai"]').exists()).toBe(false)
  })

  it('[1] 맞춤 공고를 한 번 불러 앞 카드는 첫 건 제목 링크이고, 알약은 기준 시각 · 회사 맞춤 조건이다', async () => {
    vi.mocked(getRecommendedBids).mockResolvedValue({
      items: PICKS,
      totalCount: 12,
      collectedAt: '2026-12-05T09:00:00+09:00',
    })
    login({ id: 1, name: '홍길동', companyName: '(주)한빛소프트' })
    const w = await mountMain()

    // FR-BID-01.18: 2구역이 상위 5건을 같이 써서 size=5로 한 번 부르고 앞 3건을 카드 묶음에 쓴다 (지시로 바뀜)
    expect(getRecommendedBids).toHaveBeenCalledWith({ size: 5 })
    expect(getRecommendedBids).toHaveBeenCalledTimes(1)
    const pick = w.find('[data-testid="home-pick"]')
    const link = pick.find('article a')
    expect(link.text()).toBe('맞춤 공고 1')
    expect(link.attributes('href')).toBe('/bids/R26BK00000001')
    expect(w.find('[data-testid="home-main-pill"]').text()).toBe(
      '12월 5일 09:00 기준 · (주)한빛소프트 맞춤 조건',
    )
  })

  // FR-BID-01.69 (요구사항 변경): 말풍선 문구가 「이 공고, AI에게 물어보시겠습니까?」 → 「이 공고, AI에게 물어보기」
  it('[2][3] 말풍선은 「이 공고, AI에게 물어보기」이고 점수 글자 · 「오늘 새로」가 없다', async () => {
    vi.mocked(getRecommendedBids).mockResolvedValue({ items: PICKS, totalCount: 3 })
    login({ id: 1, name: '홍길동' })
    const w = await mountMain()

    const ask = w.find('[data-testid="home-pick-ask"]')
    expect(ask.element.tagName).toBe('BUTTON')
    // FR-BID-01.21 (C3): 말풍선에서 화살표(→)를 뺐다 (지시로 바뀜)
    expect(ask.text()).toBe('이 공고, AI에게 물어보기')
    expect(w.find('[data-testid="home-pick"]').text()).not.toMatch(/\d+점|오늘 새로/)
  })

  it('[2] 찰떡 · 말풍선을 누르면 앞 카드 공고가 연결된 챗봇 창이 열린다', async () => {
    vi.mocked(getRecommendedBids).mockResolvedValue({ items: PICKS, totalCount: 3 })
    login({ id: 1, name: '홍길동' })
    const w = await mountMain()
    const chat = useChatStore()

    await w.find('[data-testid="home-pick-ask"]').trigger('click')

    expect(chat.open).toBe(true)
    expect(chat.target).toMatchObject({ type: 'BID', no: 'R26BK00000001', title: '맞춤 공고 1' })
  })

  it('[1] 맞춤 공고를 못 받거나 0건이면 카드 묶음이 없고 인사 · 검색 · 할 일 카드는 그대로다', async () => {
    login({ id: 1, name: '홍길동', companyName: '(주)한빛소프트' })
    let w = await mountMain()
    expect(w.find('[data-testid="home-pick"]').exists()).toBe(false)
    expect(w.find('[data-testid="home-main-greeting"]').exists()).toBe(true)
    expect(w.find('input[aria-label="공고명 검색"]').exists()).toBe(true)
    expect(w.findAll('[data-testid^="home-task-"]')).toHaveLength(4)
    wrapper.unmount()

    vi.mocked(getRecommendedBids).mockResolvedValue({ items: [], totalCount: 0 })
    w = await mountMain()
    expect(w.find('[data-testid="home-pick"]').exists()).toBe(false)
  })
})

// FR-BID-01.18 (디자이너 검수 2차): 맞춤 공고 · 보드를 한 번씩 불러 할 일 숫자와 2구역이 같이 쓴다
describe('HomeMain 할 일 숫자 · 2구역 (FR-BID-01.18)', () => {
  const board = [
    {
      watchId: 1,
      stage: 'PREP',
      closeAt: null,
      closed: false,
      canceled: false,
      checklistDone: 1,
      checklistTotal: 2,
    },
    {
      watchId: 2,
      stage: 'BID',
      closeAt: null,
      closed: false,
      canceled: false,
      checklistDone: 0,
      checklistTotal: 1,
    },
  ]

  // FR-BID-01.41 3 (요구사항 변경): 2구역 「찜 진행 중」은 보드 카드 수가 아니라 찜 목록(진행 중 · 공고 · 마감순 4건)의 totalCount다. 보드는 할 일 숫자에만 쓴다
  it('보드를 한 번 불러 할 일 숫자에 쓰고, 2구역 탭은 맞춤 totalCount와 찜 목록 totalCount를 쓴다', async () => {
    vi.mocked(getBoard).mockReset()
    vi.mocked(getBoard).mockResolvedValue({ items: board })
    vi.mocked(getRecommendedBids).mockResolvedValue({ items: PICKS, totalCount: 12 })
    vi.mocked(getWatches).mockResolvedValue({
      items: [{ watchId: 1, targetType: 'BID', bid: { ...PICKS[0], watched: true } }],
      totalCount: 7,
    })
    login({ id: 1, name: '홍길동', companyName: '(주)한빛소프트' })
    const w = await mountMain()

    expect(getBoard).toHaveBeenCalledTimes(1)
    expect(w.find('[data-testid="home-task-prep"] .home-tasks__num').text()).toBe('1')
    expect(w.find('[data-testid="home-task-checklist"] .home-tasks__num').text()).toBe('1/3')
    expect(getWatches).toHaveBeenCalledTimes(1)
    expect(getWatches).toHaveBeenCalledWith({
      status: 'ACTIVE',
      type: 'BID',
      sort: 'closeAt',
      page: 1,
      size: 4,
    })
    expect(w.find('[data-testid="home-tab-watching"]').text()).toContain('7건')
    expect(w.find('[data-testid="home-tab-matched"]').text()).toContain('12건')
    expect(w.find('[data-testid="home-matched"]').text()).toContain('FOR (주)한빛소프트')
  })

  it('맞춤 공고만 실패해도 할 일 숫자는 그대로이고, 2구역은 불러오지 못했다는 안내다', async () => {
    vi.mocked(getBoard).mockReset()
    vi.mocked(getBoard).mockResolvedValue({ items: board })
    login({ id: 1, name: '홍길동' })
    const w = await mountMain()

    expect(w.find('[data-testid="home-task-prep"] .home-tasks__num').text()).toBe('1')
    expect(w.find('[data-testid="home-matched"]').text()).toContain(
      '맞춤 공고를 불러오지 못했습니다',
    )
    expect(w.find('[data-testid="home-tab-matched"]').text()).toContain('—')
  })

  it('보드만 실패하면 할 일 세 칸은 화살표이고 「찜 진행 중」은 찜 목록 수를 그대로 쓰며 맞춤 줄은 그대로다', async () => {
    vi.mocked(getBoard).mockReset()
    vi.mocked(getBoard).mockRejectedValue(new Error('mock'))
    vi.mocked(getRecommendedBids).mockResolvedValue({ items: PICKS, totalCount: 3 })
    vi.mocked(getWatches).mockResolvedValue({ items: [], totalCount: 2 })
    login({ id: 1, name: '홍길동' })
    const w = await mountMain()

    expect(w.findAll('.home-tasks__num')).toHaveLength(0)
    expect(w.find('[data-testid="home-tab-watching"]').text()).toContain('2건')
    expect(w.findAll('.home-matched__row')).toHaveLength(3)
  })
})

// FR-BID-01.24 로그인 메인 두 숫자: 맞춤 응답의 이번 주 마감 · 헤더 종이 받아 둔 새 댓글 수
describe('HomeMain 두 숫자 (FR-BID-01.24)', () => {
  it('맞춤 응답 closingThisWeekCount를 2구역 「이번 주 마감」에 쓰고 맞춤 API는 size=5로 한 번만 부른다', async () => {
    vi.mocked(getRecommendedBids).mockResolvedValue({
      items: [],
      totalCount: 9,
      closingThisWeekCount: 2,
    })
    login({ id: 1, name: '홍길동' })
    const w = await mountMain()

    expect(getRecommendedBids).toHaveBeenCalledTimes(1)
    expect(getRecommendedBids).toHaveBeenCalledWith({ size: 5 })
    expect(w.find('[data-testid="home-tab-closing-week"]').text()).toContain('2건')
  })

  it('closingThisWeekCount가 없거나 수가 아니면 「이번 주 마감」 칸의 숫자 자리는 「—」이다', async () => {
    vi.mocked(getRecommendedBids).mockResolvedValue({
      items: [],
      totalCount: 9,
      closingThisWeekCount: '2',
    })
    login({ id: 1, name: '홍길동' })
    const w = await mountMain()

    expect(w.find('[data-testid="home-tab-matched"]').text()).toContain('9건')
    expect(w.find('[data-testid="home-tab-closing-week"]').text()).toContain('—')
  })

  // FR-BID-01.41 1 (요구사항 변경): 수를 몰라도 넷째 칸은 「새 댓글」이다 (전에는 커뮤니티 바로가기)
  it('알림 저장소의 새 댓글 수를 넷째 칸에 쓰고, 모르면 숫자 자리가 화살표인 「새 댓글」이다', async () => {
    login({ id: 1, name: '홍길동' })
    const store = useNotificationStore()
    const w = await mountMain()
    expect(w.find('[data-testid="home-task-community"]').exists()).toBe(false)
    expect(w.find('[data-testid="home-task-comments"] .home-tasks__num').exists()).toBe(false)

    store.commentUnreadCount = 7
    await flushPromises()
    expect(w.find('[data-testid="home-task-comments"] .home-tasks__num').text()).toBe('7')
  })
})

// BUG-1245: 추천을 불러오는 동안 오른쪽 칸에 큰 히어로 찰떡이 잠깐 보였다가 추천 카드로 바뀌던 깜빡임
describe('HomeMain 오른쪽 칸 불러오는 동안 (BUG-1245)', () => {
  const PLACEHOLDER = '[data-testid="home-main-pick-placeholder"]'

  function deferredPicks() {
    let resolve
    let reject
    const promise = new Promise((res, rej) => {
      resolve = res
      reject = rej
    })
    vi.mocked(getRecommendedBids).mockReturnValue(promise)
    return { resolve, reject }
  }

  // 불러오는 중 상태를 보려면 flushPromises 뒤에도 끝나지 않은 요청이어야 한다
  function mountPending() {
    login({ id: 1, name: '홍길동', companyName: '(주)한빛소프트' })
    wrapper = mount(HomeMain, { global: { plugins: [router] }, attachTo: document.body })
    return flushPromises().then(() => wrapper)
  }

  it('추천을 불러오는 동안에는 히어로 찰떡도 카드 묶음도 없고 카드 자리만큼의 빈 자리가 있다', async () => {
    deferredPicks()
    const w = await mountPending()

    expect(w.findComponent(HomeHeroVisual).exists()).toBe(false)
    expect(w.findComponent(HomePickCards).exists()).toBe(false)
    const placeholder = w.find(PLACEHOLDER)
    expect(placeholder.exists()).toBe(true)
    expect(placeholder.attributes('aria-hidden')).toBe('true')
  })

  it('불러오는 중 → 카드 묶음으로 바뀔 때 히어로 찰떡이 끼지 않고 빈 자리도 사라진다', async () => {
    const { resolve } = deferredPicks()
    const w = await mountPending()
    expect(w.findComponent(HomeHeroVisual).exists()).toBe(false)

    resolve({ items: PICKS, totalCount: 3 })
    await flushPromises()

    expect(w.findComponent(HomePickCards).exists()).toBe(true)
    expect(w.findComponent(HomeHeroVisual).exists()).toBe(false)
    expect(w.find(PLACEHOLDER).exists()).toBe(false)
  })

  it.each([
    ['0건으로 끝나면', (d) => d.resolve({ items: [], totalCount: 0 })],
    ['불러오기에 실패하면', (d) => d.reject(new Error('mock'))],
  ])('%s 히어로 찰떡이 있고 빈 자리 · 카드 묶음은 없다', async (_name, finish) => {
    const deferred = deferredPicks()
    const w = await mountPending()
    expect(w.findComponent(HomeHeroVisual).exists()).toBe(false)

    finish(deferred)
    await flushPromises()

    expect(w.findComponent(HomeHeroVisual).exists()).toBe(true)
    expect(w.find(PLACEHOLDER).exists()).toBe(false)
    expect(w.findComponent(HomePickCards).exists()).toBe(false)
  })
})
