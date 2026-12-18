// BUG-1671: 로그인 후 홈에서 추천이 없거나 불러오기에 실패하면 오른쪽에 3D 찰떡(HomeHeroVisual)이 나오는데,
// 그 빛(.hero-visual__glow, z-index 0)과 3D 캔버스(.hero-visual__stage, z-index auto)가 히어로 구역 전체 크기라
// DOM에서 앞서는 왼쪽 글자 덩어리(.home-main__left, z-index 없음)의 글자 위에 그려졌다.
// 로그인 전 HomeHero의 .home-hero__text는 z-index: 1이라 문제가 없다. (#1670 지은 리뷰 참고 1)
// jsdom은 쌓임(stacking)을 그리지 않아 스타일 원문 + DOM 구조로 본다. 실제로 글자가 위에 오는지는 크롬 실측으로 본다.
import { flushPromises, mount } from '@vue/test-utils'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getRecommendedBids } from '@/api/recommended'
import { getWatches } from '@/api/watches'
import HomeMain from '@/components/home/HomeMain.vue'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/plans', () => ({ getBoard: vi.fn(() => Promise.reject(new Error('mock'))) }))
vi.mock('@/api/recommended', () => ({
  getRecommendedBids: vi.fn(() => Promise.reject(new Error('mock'))),
}))
vi.mock('@/api/watches', async (importOriginal) => ({
  ...(await importOriginal()),
  getWatches: vi.fn(() => Promise.reject(new Error('mock'))),
}))

const readStyle = (path) => {
  const text = readFileSync(resolve(cwd(), path), 'utf8')
  return text.slice(text.indexOf('<style'))
}

// 선택자 하나(::before 같은 가상 요소 · 묶음 선택자 제외)의 규칙 본문을 미디어 쿼리 안까지 모두, 나온 순서대로
const rules = (css, selector) => {
  const escaped = selector.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  const pattern = new RegExp(`(?:^|[\\n}\\s])${escaped}\\s*\\{([^}]*)\\}`, 'g')
  return [...css.matchAll(pattern)].map((match) => match[1])
}

// 같은 선택자의 규칙들 중 마지막으로 정해진 z-index 숫자 (없거나 auto면 쌓임 단계 0으로 본다)
const lastZIndex = (css, selector) => {
  const values = rules(css, selector).flatMap((body) =>
    [...body.matchAll(/z-index:\s*([^;\n]+)/g)].map((m) => m[1].trim()),
  )
  const last = values.at(-1)
  return last !== undefined && /^-?\d+$/.test(last) ? Number(last) : 0
}

const glowZ = lastZIndex(readStyle('src/components/home/HomeHeroVisual.vue'), '.hero-visual__glow')

const HEROES = [
  { name: '로그인 전 HomeHero', file: 'src/components/HomeHero.vue', text: '.home-hero__text' },
  {
    name: '로그인 후 HomeMain',
    file: 'src/components/home/HomeMain.vue',
    text: '.home-main__left',
  },
]

describe('히어로 왼쪽 글자 덩어리는 3D 빛 · 캔버스 위에 쌓인다 (BUG-1671)', () => {
  it.each(HEROES)(
    '$name의 $text는 relative이고 3D 빛(.hero-visual__glow)보다 큰 양수 z-index다',
    ({ file, text }) => {
      const css = readStyle(file)
      const bodies = rules(css, text)

      expect(bodies.join('\n')).toMatch(/position:\s*relative/)
      expect(bodies.join('\n')).toMatch(/z-index:\s*[1-9]/)
      // 미디어 쿼리 안의 같은 선택자 규칙이 z-index를 0 · auto로 되돌리지 않는다 (마지막 값이 양수)
      expect(lastZIndex(css, text)).toBeGreaterThan(glowZ)
    },
  )
})

const PICKS = [1, 2, 3].map((n) => ({
  bidNoticeNo: `R26BK0000000${n}`,
  title: `맞춤 공고 ${n}`,
  demandAgencyName: '서울특별시교육청',
  estimatedPrice: 120000000,
  budgetAmount: null,
  closeAt: '2026-12-09T18:00:00+09:00',
}))

describe('HomeMain 추천 상태별 왼쪽 글자 · 오른쪽 그림 (BUG-1671)', () => {
  let router
  let wrapper

  beforeEach(async () => {
    vi.mocked(getRecommendedBids).mockReset()
    vi.mocked(getWatches).mockReset()
    vi.mocked(getWatches).mockRejectedValue(new Error('mock'))
    router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/', component: { template: '<div />' } }],
    })
    await router.push('/')
    await router.isReady()
  })

  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  it.each([
    [
      '추천 있음',
      () => vi.mocked(getRecommendedBids).mockResolvedValue({ items: PICKS, totalCount: 3 }),
      '[data-testid="home-pick"]',
    ],
    [
      '추천 없음',
      () => vi.mocked(getRecommendedBids).mockResolvedValue({ items: [], totalCount: 0 }),
      '.home-main__visual',
    ],
    [
      '불러오기 실패',
      () => vi.mocked(getRecommendedBids).mockRejectedValue(new Error('mock')),
      '.home-main__visual',
    ],
  ])(
    '%s: 왼쪽에 제목 · 검색 · 할 일 카드, 오른쪽에 그림이 있고 왼쪽이 양수 z-index로 위에 온다',
    async (_name, setup, rightSelector) => {
      // Given: 로그인한 회사 회원과 추천 응답
      setup()
      useAuthStore().setLogin({
        accessToken: 'access-token',
        member: { id: 1, name: '홍길동', companyName: '(주)한빛소프트' },
      })

      // When: 홈 메인을 띄운다
      wrapper = mount(HomeMain, { global: { plugins: [router] }, attachTo: document.body })
      await flushPromises()

      // Then: 왼쪽 글자 덩어리 안에 제목 · 「검색」 버튼 · 할 일 카드가 있다
      const left = wrapper.find('.home-main__left')
      const right = wrapper.find('.home-main__right')
      expect(left.find('h1').exists()).toBe(true)
      expect(left.findAll('button').some((b) => b.text() === '검색')).toBe(true)
      expect(left.findAll('[data-testid^="home-task-"]').length).toBeGreaterThan(0)
      // 오른쪽에는 그 경우에 맞는 그림 하나만 있고, DOM에서 왼쪽 뒤에 온다 (늦게 그려지는 쪽)
      expect(right.find(rightSelector).exists()).toBe(true)
      expect(left.element.compareDocumentPosition(right.element)).toBe(
        Node.DOCUMENT_POSITION_FOLLOWING,
      )
      // 늦게 그려지는 오른쪽 그림 위에 오려면 왼쪽 규칙이 3D 빛보다 큰 양수 z-index여야 한다
      expect(
        lastZIndex(readStyle('src/components/home/HomeMain.vue'), '.home-main__left'),
      ).toBeGreaterThan(glowZ)
    },
  )
})
