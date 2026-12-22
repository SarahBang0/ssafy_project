import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import HomeMain from '@/components/home/HomeMain.vue'
import HomePickCards from '@/components/home/HomePickCards.vue'

// FR-BID-01.69 배포본 v3.6 홈: 좁은 화면 순서 · 분야 바뀜 겹침 · 세 칸 떠오름
vi.mock('@/api/plans', () => ({ getBoard: vi.fn(() => Promise.reject(new Error('mock'))) }))
vi.mock('@/api/recommended', () => ({
  getRecommendedBids: vi.fn(() =>
    Promise.resolve({
      items: [1, 2].map((n) => ({
        bidNoticeNo: `R26BK0000000${n}`,
        title: `맞춤 공고 ${n}`,
        closeAt: '2026-12-28T10:00:00+09:00',
      })),
      totalCount: 2,
    }),
  ),
}))
vi.mock('@/api/watches', async (importOriginal) => ({
  ...(await importOriginal()),
  getWatches: vi.fn(() => Promise.reject(new Error('mock'))),
}))

const originalWidth = window.innerWidth
async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await flushPromises()
}

let wrapper
afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  await setWidth(originalWidth)
})

async function mountMain(width) {
  await setWidth(width)
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:pathMatch(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/')
  wrapper = mount(HomeMain, { global: { plugins: [router] } })
  await flushPromises()
  return wrapper
}

// 첫 구역 안 조각들이 DOM에 놓인 순서 (키보드 · 읽기 프로그램 순서)
const PARTS = {
  search: 'input',
  ask: '[data-testid="home-pick-ask"]',
  cards: '.pick__stack',
  dots: '[role="slider"]',
  more: '.home-main__more',
  tasks: '.home-tasks',
}
function order(w) {
  const section = w.find('[data-testid="home-main"]').element
  return [...section.querySelectorAll(Object.values(PARTS).join(', '))].map((el) =>
    Object.keys(PARTS).find((key) => el.matches(PARTS[key])),
  )
}

describe('로그인한 홈 첫 구역의 DOM 순서 (FR-BID-01.69 9b)', () => {
  it('960 미만은 검색 → 말풍선 → 카드 → 위치 선 → 전체 보기 → 할 일이다', async () => {
    const w = await mountMain(360)

    expect(order(w)).toEqual(['search', 'ask', 'cards', 'dots', 'more', 'tasks'])
  })

  it('960 이상은 왼쪽 칸에 검색 → 할 일 → 전체 보기이고, 폭이 바뀌어도 카드 묶음은 다시 만들지 않는다', async () => {
    const w = await mountMain(1280)

    expect(order(w)).toEqual(['search', 'tasks', 'more', 'ask', 'cards', 'dots'])
    const cards = w.findComponent(HomePickCards).element

    await setWidth(959)

    expect(order(w)).toEqual(['search', 'ask', 'cards', 'dots', 'more', 'tasks'])
    expect(w.findComponent(HomePickCards).element).toBe(cards)
  })
})

// 테스트는 CSS를 그리지 않아 스타일 글자를 직접 읽는다 (homeReview15.spec.js와 같은 방식)
const read = (name) => readFileSync(resolve(cwd(), `src/components/home/${name}.vue`), 'utf8')

describe('FR-BID-01.69 CSS 규칙 (파일 글자 검사)', () => {
  it('[1] 나가는 목록은 0.1초에 사라지고 새 목록은 0.1초 뒤에 떠오른다 (겹쳐 보이지 않는다)', () => {
    const css = read('HomeTodayFields')

    expect(css).toMatch(
      /:not\(\.today-fields__rows--on\) \{[^}]*transition:\s*opacity 0\.1s ease,\s*transform 0s linear 0\.1s,\s*visibility 0s linear 0\.1s;/,
    )
    expect(css).toMatch(
      /\.today-fields__rows--on \{\s*transition:\s*opacity 0\.25s ease 0\.1s,\s*transform 0\.25s ease 0\.1s;/,
    )
    expect(css).not.toMatch(/@keyframes today-fields-rise/)
  })

  it('[9c] 600 미만에서도 할 일은 4칸이고 아이콘을 숨긴다', () => {
    const css = read('HomeTaskCards')
    const mobile = css.slice(css.indexOf('@media (max-width: 599.98px)'))

    expect(css).not.toMatch(/repeat\(2,/)
    expect(mobile).toMatch(/\.home-tasks__icon \{\s*display:\s*none;/)
  })

  it('[10b] 떠오름은 960 이상 · hover 되는 화면에서만이고, 동작 줄이기면 자리를 옮기지 않는다', () => {
    const css = read('HomeIntro')
    const at = css.indexOf('@media (min-width: 960px) and (hover: hover)')
    const float = css.slice(at, css.indexOf('\n}', at))

    expect(at).toBeGreaterThan(-1)
    expect(float).toMatch(/:has\(\.home-intro__link:focus-visible\) \{\s*translate:\s*0 -6px;/)
    expect(float).toMatch(/prefers-reduced-motion: reduce[\s\S]*translate:\s*none;/)
    expect(css.slice(0, at)).not.toMatch(/translate:/)
  })
})
