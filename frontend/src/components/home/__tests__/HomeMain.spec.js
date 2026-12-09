import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getRecommendedBids } from '@/api/recommended'
import HomeMain from '@/components/home/HomeMain.vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'

// 할 일 카드의 숫자 API는 이 파일에서 보지 않는다 (FR-BID-01.13 테스트가 본다). 늘 실패로 두어 기본 설명만 나온다.
vi.mock('@/api/plans', () => ({ getBoard: vi.fn(() => Promise.reject(new Error('mock'))) }))
vi.mock('@/api/recommended', () => ({
  getRecommendedBids: vi.fn(() => Promise.reject(new Error('mock'))),
}))

// FR-BID-01.12 로그인 메인 틀: 인사·제목·검색 (수용 기준 1·2)

let router
let wrapper

beforeEach(async () => {
  vi.mocked(getRecommendedBids).mockReset()
  vi.mocked(getRecommendedBids).mockRejectedValue(new Error('mock'))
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

describe('HomeMain (FR-BID-01.12)', () => {
  it('[1] 「{이름} 님, {회사명}」 인사와 숫자 없는 제목, 공고명 검색 칸이 있다', async () => {
    login({ id: 1, name: '홍길동', companyName: '(주)한빛소프트' })
    const w = await mountMain()

    expect(w.find('[data-testid="home-main-greeting"]').text()).toBe('홍길동 님, (주)한빛소프트')
    expect(w.find('h1').text()).toBe('오늘도 우리 회사에 맞는 공고를 찾아 드리겠습니다')
    expect(w.find('input').attributes('aria-label')).toBe('공고명 검색')
  })

  it('[1] 회사명이 없으면 「{이름} 님」만 보인다', async () => {
    login({ id: 1, name: '홍길동', companyName: null })
    const w = await mountMain()

    expect(w.find('[data-testid="home-main-greeting"]').text()).toBe('홍길동 님')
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
  it('[4] AI 상자는 없다', async () => {
    login({ id: 1, name: '홍길동', companyName: '(주)한빛소프트' })
    const w = await mountMain()

    expect(w.find('[data-testid="home-ai"]').exists()).toBe(false)
  })

  it('[1] 맞춤 공고를 size=3으로 불러 앞 카드는 첫 건 제목 링크이고, 알약은 기준 시각 · 회사 맞춤 조건이다', async () => {
    vi.mocked(getRecommendedBids).mockResolvedValue({
      items: PICKS,
      totalCount: 12,
      collectedAt: '2026-12-05T09:00:00+09:00',
    })
    login({ id: 1, name: '홍길동', companyName: '(주)한빛소프트' })
    const w = await mountMain()

    expect(getRecommendedBids).toHaveBeenCalledWith({ size: 3 })
    const pick = w.find('[data-testid="home-pick"]')
    const link = pick.find('article a')
    expect(link.text()).toBe('맞춤 공고 1')
    expect(link.attributes('href')).toBe('/bids/R26BK00000001')
    expect(w.find('[data-testid="home-main-pill"]').text()).toBe(
      '12월 5일 09:00 기준 · (주)한빛소프트 맞춤 조건',
    )
  })

  it('[2][3] 말풍선은 「이 공고, AI에게 물어보시겠습니까?」이고 점수 글자 · 「오늘 새로」가 없다', async () => {
    vi.mocked(getRecommendedBids).mockResolvedValue({ items: PICKS, totalCount: 3 })
    login({ id: 1, name: '홍길동' })
    const w = await mountMain()

    const ask = w.find('[data-testid="home-pick-ask"]')
    expect(ask.element.tagName).toBe('BUTTON')
    expect(ask.text()).toBe('이 공고, AI에게 물어보시겠습니까? →')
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
