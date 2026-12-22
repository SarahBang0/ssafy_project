import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getRecommendedBids } from '@/api/recommended'
import HomeMain from '@/components/home/HomeMain.vue'
import { useAuthStore } from '@/stores/auth'

// FR-BID-01.70 로그인한 홈 첫 구역: 알약 가운뎃점 띄어쓰기 · 카드 가격 줄의 세로선
vi.mock('@/api/plans', () => ({ getBoard: vi.fn(() => Promise.reject(new Error('mock'))) }))
vi.mock('@/api/recommended', () => ({ getRecommendedBids: vi.fn() }))
vi.mock('@/api/watches', async (importOriginal) => ({
  ...(await importOriginal()),
  getWatches: vi.fn(() => Promise.reject(new Error('mock'))),
}))

const COLLECTED_AT = '2026-12-22T18:00:00+09:00'

let wrapper
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

async function mountPill({ collectedAt, companyName }) {
  getRecommendedBids.mockResolvedValue({ items: [], totalCount: 0, collectedAt })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:pathMatch(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/')
  const auth = useAuthStore()
  auth.setLogin({ accessToken: 't', member: { id: 1, name: '홍길동', companyName } })
  auth.memberType = 'COMPANY'
  wrapper = mount(HomeMain, { global: { plugins: [router] } })
  await flushPromises()
  return wrapper.find('[data-testid="home-main-pill"]').element
}

describe('로그인한 홈 알약 (FR-BID-01.70)', () => {
  it('[1] 점 뒤의 글자는 한 덩어리 안에 흐르고, 가운뎃점 앞뒤에 띄어쓰기가 있다', async () => {
    const pill = await mountPill({ collectedAt: COLLECTED_AT, companyName: '테스트소프트' })

    expect([...pill.children].map((el) => el.className)).toEqual([
      'home-main__dot',
      'home-main__pill-text',
    ])
    const loose = [...pill.childNodes].filter(
      (node) => node.nodeType === Node.TEXT_NODE && node.textContent.trim(),
    )
    expect(loose).toHaveLength(0)
    expect(pill.children[1].textContent).toBe('12월 22일 18:00 기준 · 테스트소프트 맞춤 조건')
  })

  it('[2] 기준 시각만 있으면 가운뎃점 없이 시각만 보인다', async () => {
    const pill = await mountPill({ collectedAt: COLLECTED_AT, companyName: null })

    expect(pill.textContent).toBe('12월 22일 18:00 기준')
  })

  it('[2] 회사 이름만 있으면 가운뎃점 없이 회사 부분만 보인다', async () => {
    const pill = await mountPill({ collectedAt: null, companyName: '테스트소프트' })

    expect(pill.textContent).toBe('테스트소프트 맞춤 조건')
  })
})

// 테스트는 CSS를 그리지 않아 스타일 글자를 직접 읽는다 (homeNarrow169.spec.js와 같은 방식)
describe('카드 가격 줄의 세로선 (FR-BID-01.70)', () => {
  it('[3] 모든 폭에서 선은 마감 글자 왼쪽 밖에 그리고, 줄 맨 앞에 오면 잘린다', () => {
    const source = readFileSync(resolve(cwd(), 'src/components/home/HomePickCards.vue'), 'utf8')
    const css = source.slice(source.indexOf('<style'))
    const base = css.slice(0, css.indexOf('@media'))

    expect(base).toMatch(/\.pick__deadline::before \{[^}]*left: -13px;/)
    expect(base).toMatch(/\.pick__meta \{[^}]*overflow-x: clip;/)
    expect(source).not.toContain('pick__bar')
    // [5] 마감 글자가 카드 전체 링크 위에 그려져도 누름은 통과한다
    expect(base).toMatch(/\.pick__deadline \{[^}]*pointer-events: none;/)
  })
})
