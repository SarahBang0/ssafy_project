import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getBoard } from '@/api/plans'
import { getRecommendedBids } from '@/api/recommended'
import HomeTaskCards from '@/components/home/HomeTaskCards.vue'

vi.mock('@/api/plans')
vi.mock('@/api/recommended')

// FR-BID-01.13 로그인 메인 할 일 카드 4개 (수용 기준 1~5). 응답은 07 맞춤 목록·보드 모양.

const fail = () => new ApiError({ code: 'INTERNAL_ERROR', message: '서버 메시지', status: 500 })
const card = (done, total) => ({
  watchId: 1,
  stage: 'PREP',
  checklistDone: done,
  checklistTotal: total,
})

let wrapper

beforeEach(() => {
  vi.mocked(getRecommendedBids).mockReset()
  vi.mocked(getBoard).mockReset()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

async function mountCards() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:pathMatch(.*)*', component: { template: '<div />' } }],
  })
  wrapper = mount(HomeTaskCards, { global: { plugins: [router] } })
  await flushPromises()
  return wrapper
}

const text = (w, key) => w.find(`[data-testid="home-task-${key}"]`).text()
const href = (w, key) => w.find(`[data-testid="home-task-${key}"]`).attributes('href')

describe('HomeTaskCards (FR-BID-01.13)', () => {
  it('[1·4] 「무엇을 하시겠습니까?」 아래 카드 4개가 각 화면으로 가는 링크이고, 숫자 없는 두 카드는 설명만 있다', async () => {
    vi.mocked(getRecommendedBids).mockResolvedValue({ items: [], totalCount: 0 })
    vi.mocked(getBoard).mockResolvedValue({ items: [] })
    const w = await mountCards()

    expect(w.find('h2').text()).toBe('무엇을 하시겠습니까?')
    expect(['recommended', 'plans', 'community', 'company'].map((k) => href(w, k))).toEqual([
      '/recommended',
      '/plans',
      '/posts',
      '/company',
    ])
    expect(text(w, 'community')).toBe('커뮤니티 · 기관 리뷰게시판 · 기관 리뷰')
    expect(text(w, 'company')).toBe('우리 회사회사 프로필 · 맞춤 조건')
  })

  it('[2] 맞춤 공고 보기는 size=1로 불러 totalCount로 「맞춤 공고 {n}건」이다', async () => {
    vi.mocked(getRecommendedBids).mockResolvedValue({ items: [{}], totalCount: 12 })
    vi.mocked(getBoard).mockResolvedValue({ items: [] })
    const w = await mountCards()

    expect(getRecommendedBids).toHaveBeenCalledWith({ size: 1 })
    expect(text(w, 'recommended')).toContain('맞춤 공고 12건')
  })

  it('[3] 입찰 진행 보드는 카드 수와 체크리스트 합으로 「진행 중 3건 · 체크리스트 2/5」다', async () => {
    vi.mocked(getRecommendedBids).mockResolvedValue({ items: [], totalCount: 0 })
    vi.mocked(getBoard).mockResolvedValue({ items: [card(1, 3), card(1, 2), card(0, 0)] })
    const w = await mountCards()

    expect(text(w, 'plans')).toContain('진행 중 3건 · 체크리스트 2/5')
  })

  it('[3] 체크리스트 전체 합이 0이면 「진행 중 {n}건」만이다', async () => {
    vi.mocked(getRecommendedBids).mockResolvedValue({ items: [], totalCount: 0 })
    vi.mocked(getBoard).mockResolvedValue({ items: [card(0, 0), card(0, 0)] })
    const w = await mountCards()

    expect(text(w, 'plans')).toBe('입찰 진행 보드진행 중 2건')
  })

  it('[5] 두 숫자를 부르는 동안은 기본 설명이다', async () => {
    vi.mocked(getRecommendedBids).mockReturnValue(new Promise(() => {}))
    vi.mocked(getBoard).mockReturnValue(new Promise(() => {}))
    const w = await mountCards()

    expect(text(w, 'recommended')).toBe('맞춤 공고 보기우리 회사 조건에 맞는 공고')
    expect(text(w, 'plans')).toBe('입찰 진행 보드찜한 공고의 준비 단계')
  })

  it('[5] 맞춤 숫자만 실패하면 그 카드만 기본 설명이고 보드 숫자와 나머지 카드는 그대로다', async () => {
    vi.mocked(getRecommendedBids).mockRejectedValue(fail())
    vi.mocked(getBoard).mockResolvedValue({ items: [card(2, 4)] })
    const w = await mountCards()

    expect(text(w, 'recommended')).toBe('맞춤 공고 보기우리 회사 조건에 맞는 공고')
    expect(text(w, 'plans')).toContain('진행 중 1건 · 체크리스트 2/4')
    expect(w.findAll('[data-testid^="home-task-"]')).toHaveLength(4)
  })

  it('[5] 보드만 실패하면 보드 카드만 기본 설명이다', async () => {
    vi.mocked(getRecommendedBids).mockResolvedValue({ items: [], totalCount: 7 })
    vi.mocked(getBoard).mockRejectedValue(fail())
    const w = await mountCards()

    expect(text(w, 'plans')).toBe('입찰 진행 보드찜한 공고의 준비 단계')
    expect(text(w, 'recommended')).toContain('맞춤 공고 7건')
  })
})
