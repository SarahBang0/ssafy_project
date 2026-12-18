import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getHome } from '@/api/home'
import { useAuthStore } from '@/stores/auth'
import HomeView from '@/views/HomeView.vue'

// 할 일 카드의 숫자 API는 이 파일에서 보지 않는다 (FR-BID-01.13 테스트가 본다). 늘 실패로 두어 기본 설명만 나온다.
vi.mock('@/api/plans', () => ({ getBoard: vi.fn(() => Promise.reject(new Error('mock'))) }))
vi.mock('@/api/recommended', () => ({
  getRecommendedBids: vi.fn(() => Promise.reject(new Error('mock'))),
}))
// AI 상자의 찜 목록도 늘 실패로 둔다 (FR-AI-01.14 테스트가 본다).
vi.mock('@/api/watches', async (importOriginal) => ({
  ...(await importOriginal()),
  getWatches: vi.fn(() => Promise.reject(new Error('mock'))),
}))

vi.mock('@/api/home')

// FR-BID-01.12 로그인 메인: 로그인 회원은 첫 영역 대신 로그인 메인, 그 아래 두 구역은 그대로 (수용 기준 1·3)

const HOME = {
  collectedAt: '2026-12-08T10:00:00+09:00',
  closingSoon: { totalCount: 0, items: [] },
  today: { totalCount: 5, items: [] },
}

let wrapper

beforeEach(() => {
  vi.mocked(getHome).mockReset().mockResolvedValue(HOME)
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

async function mountHome() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:pathMatch(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/')
  wrapper = mount(HomeView, { global: { plugins: [router] } })
  await flushPromises()
  return wrapper
}

const hasMain = (w) => w.find('[data-testid="home-main"]').exists()
// FR-BID-01.14 (디자인 시안 v2 F1): 비로그인 첫 영역 제목이 「우리 회사에 맞는 / 공공입찰 공고, / 찰떡같이 알려 드립니다」로 바뀜
const hasHeroTitle = (w) => w.text().includes('찰떡같이 알려 드립니다')
const hasSections = (w) =>
  w.find('.home-sections__closing').exists() && w.find('.home-sections__today').exists()

describe('HomeView 로그인 메인 (FR-BID-01.12)', () => {
  it('[1] 로그인 회원은 로그인 메인이 보이고 비로그인 첫 영역은 없으며, 두 구역은 그대로 있다', async () => {
    useAuthStore().setLogin({ accessToken: 'a', member: { id: 1, name: '홍길동' } })
    const w = await mountHome()

    expect(hasMain(w)).toBe(true)
    expect(hasHeroTitle(w)).toBe(false)
    expect(hasSections(w)).toBe(true)
    // FR-BID-01.41 5 (요구사항 변경): 로그인 메인에도 같은 띠가 있고 버튼만 「맞춤 공고 전체 보기 →」 /recommended다 (전에는 가입 띠가 없다고 기대했다)
    expect(w.find('.home-intro').exists()).toBe(true)
    expect(w.find('.home-intro__cta').exists()).toBe(true)
    expect(w.find('.home-intro__cta-btn').text()).toBe('맞춤 공고 전체 보기 →')
    expect(w.find('.home-intro__cta-btn').attributes('href')).toBe('/recommended')
  })

  it('[3] 비로그인은 지금 홈 첫 영역 그대로이고 로그인 메인이 없다', async () => {
    const w = await mountHome()

    expect(hasMain(w)).toBe(false)
    expect(hasHeroTitle(w)).toBe(true)
    expect(hasSections(w)).toBe(true)
    expect(w.find('.home-intro').exists()).toBe(true)
    expect(w.find('.home-intro__cta').exists()).toBe(true)
  })

  it('[3] 로그아웃하면 그 자리에서 비로그인 첫 영역으로 바뀐다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'a', member: { id: 1, name: '홍길동' } })
    const w = await mountHome()

    auth.clear()
    await flushPromises()

    expect(hasMain(w)).toBe(false)
    expect(hasHeroTitle(w)).toBe(true)
  })
})

// FR-BID-01.19: 로그인 상태가 HomeSections의 member로 간다 (요청은 그대로 getHome 한 번)
describe('HomeView 로그인 메인 목록 줄이기 (FR-BID-01.19)', () => {
  const rows = (n) =>
    Array.from({ length: n }, (_, i) => ({
      bidNoticeNo: `R26BK0000${100 + i}`,
      bidNoticeOrd: '000',
      title: `오늘 공고 ${i + 1}`,
      demandAgencyName: '기관',
      closeAt: '2026-12-20T18:00:00+09:00',
      estimatedPrice: 1000,
      budgetAmount: null,
      watched: false,
    }))

  // FR-BID-01.53 (요구사항 변경): 전에는 오늘 구역에 home-snap이 있다고 기대했다. 이제 멈춤이 없다
  it('로그인 회원은 오늘 올라온 공고 3개, 오늘 구역에는 home-snap이 없다 (FR-BID-01.20 A8 · 01.53)', async () => {
    vi.mocked(getHome).mockResolvedValue({ ...HOME, today: { totalCount: 9, items: rows(6) } })
    useAuthStore().setLogin({ accessToken: 'a', member: { id: 1, name: '홍길동' } })
    const w = await mountHome()

    const today = w.find('[data-testid="home-today"]')
    expect(today.findAll('h3')).toHaveLength(3)
    expect(today.find('h2').text()).toBe('오늘 올라온 공고 · 9건')
    expect(today.classes()).not.toContain('home-snap')
    expect(getHome).toHaveBeenCalledTimes(1)
  })

  // FR-BID-01.60 (6차 지시 S26): 로그인 홈은 맞춤 공고가 둘째 구역이다
  it('로그인 회원의 오른쪽 구역 점은 첫 화면 · 맞춤 공고 · 마감 임박 · 오늘 올라온 공고 · 서비스 소개 차례다 (01.60)', async () => {
    vi.mocked(getHome).mockResolvedValue({ ...HOME, today: { totalCount: 9, items: rows(6) } })
    useAuthStore().setLogin({ accessToken: 'a', member: { id: 1, name: '홍길동' } })
    const w = await mountHome()

    // 홈은 뿌리가 여럿이라 w.findAll은 뿌리 요소를 먼저 모은다. 화면 순서는 감싼 요소 안 문서 순서로 읽는다
    const root = w.find('[data-home-section]').element.parentElement
    const names = [...root.querySelectorAll('[data-home-section]')].map(
      (el) => el.dataset.homeSection,
    )
    expect(names).toEqual(['첫 화면', '맞춤 공고', '마감 임박', '오늘 올라온 공고', '서비스 소개'])
  })

  it('비로그인도 3개 (FR-BID-01.20 A8), home-snap이 없다 (01.53)', async () => {
    vi.mocked(getHome).mockResolvedValue({ ...HOME, today: { totalCount: 9, items: rows(8) } })
    const w = await mountHome()

    const today = w.find('[data-testid="home-today"]')
    expect(today.findAll('h3')).toHaveLength(3)
    expect(today.classes()).not.toContain('home-snap')
  })
})
