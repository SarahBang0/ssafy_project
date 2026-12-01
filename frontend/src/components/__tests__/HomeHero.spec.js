import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import HomeHero from '@/components/HomeHero.vue'
import { useAuthStore } from '@/stores/auth'
import {
  COMPOSING_CASE,
  SEARCH_CASES,
  clickSearch,
  pressEnter,
  typeText,
} from '@/components/__tests__/searchBoxCases'

const COLLECTED_AT = '2026-12-03T10:00:00+09:00'
const DESCRIPTION = '나라장터 공고를 모아 보여 드려요.'
const LOGIN_HINT = '로그인하면 우리 회사 조건에 맞는 공고만 골라 드려요.'

let router

beforeEach(async () => {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids', component: { template: '<div />' } },
      { path: '/recommended', component: { template: '<div />' } },
    ],
  })
  router.push('/')
  await router.isReady()
})

function mountHero(props = {}) {
  return mount(HomeHero, {
    props: { collectedAt: COLLECTED_AT, todayCount: 48, ...props },
    global: { plugins: [router] },
  })
}

function login() {
  useAuthStore().accessToken = 'access-token'
}

function pill(wrapper) {
  const chip = wrapper.find('.v-chip')
  return chip.exists() ? chip.text() : null
}

function paragraph(wrapper) {
  return wrapper.find('p').text().replace(/\s+/g, ' ')
}

function recommendedLink(wrapper) {
  return wrapper.find('a[href="/recommended"]')
}

describe('HomeHero', () => {
  describe('알약', () => {
    it('[1] 기준 시각과 건수를 「12월 3일 10:00 기준 · 오늘 올라온 공고 48건」으로 보인다', () => {
      expect(pill(mountHero())).toBe('12월 3일 10:00 기준 · 오늘 올라온 공고 48건')
    })

    it('[1] collectedAt이 null이면 「오늘 올라온 공고 48건」만 보인다', () => {
      expect(pill(mountHero({ collectedAt: null }))).toBe('오늘 올라온 공고 48건')
    })

    it('[1] 0건이면 「오늘 올라온 공고 0건」이다', () => {
      expect(pill(mountHero({ todayCount: 0 }))).toBe('12월 3일 10:00 기준 · 오늘 올라온 공고 0건')
      expect(pill(mountHero({ collectedAt: null, todayCount: 0 }))).toBe('오늘 올라온 공고 0건')
    })

    it.each([[undefined], [null]])('[1] todayCount가 %s이면 알약이 없다', (todayCount) => {
      const wrapper = mountHero({ todayCount })

      expect(wrapper.find('.v-chip').exists()).toBe(false)
      expect(wrapper.text()).not.toContain('오늘 올라온 공고 ')
    })
  })

  it('[2] h1은 「오늘 올라온 공공입찰 공고를 한눈에」다', () => {
    const headings = mountHero().findAll('h1')

    expect(headings).toHaveLength(1)
    expect(headings[0].text()).toBe('오늘 올라온 공공입찰 공고를 한눈에')
  })

  it('[3] 비로그인이면 설명 전체와 「로그인하고 맞춤 공고 보기 →」가 보인다', () => {
    const wrapper = mountHero()

    expect(paragraph(wrapper)).toBe(`${DESCRIPTION} ${LOGIN_HINT}`)
    expect(recommendedLink(wrapper).text()).toBe('로그인하고 맞춤 공고 보기 →')
  })

  it('[4] 로그인하면 설명은 「나라장터 공고를 모아 보여 드려요.」뿐이고 버튼은 「맞춤 공고 보기 →」다', () => {
    login()
    const wrapper = mountHero()

    expect(paragraph(wrapper)).toBe(DESCRIPTION)
    expect(wrapper.text()).not.toContain('로그인')
    expect(recommendedLink(wrapper).text()).toBe('맞춤 공고 보기 →')
  })

  it('[5] 맞춤 링크는 비로그인·로그인 모두 /recommended다', () => {
    expect(recommendedLink(mountHero()).exists()).toBe(true)

    login()
    expect(recommendedLink(mountHero()).exists()).toBe(true)
  })

  it('[6] 검색창이 자리 표시·읽기 프로그램용 이름·최대 100자로 들어 있다', () => {
    const input = mountHero().find('input')

    expect(input.attributes('placeholder')).toBe('공고명으로 검색 (예: 시스템 구축)')
    expect(input.attributes('aria-label')).toBe('공고명 검색')
    expect(input.attributes('maxlength')).toBe('100')
  })

  describe('검색 이동', () => {
    // 입력→결과 표는 SearchTopBar와 같은 표(searchBoxCases.js)를 쓴다. 홈의 결과는 router.push 인자다.
    function expectedTarget(keyword) {
      return keyword ? { path: '/bids', query: { keyword } } : { path: '/bids' }
    }

    it.each(SEARCH_CASES)('[7·8] $label: 「$input」 + Enter는 한 번 이동한다', async (testCase) => {
      const push = vi.spyOn(router, 'push')
      const wrapper = mountHero()
      await typeText(wrapper, testCase.input)

      await pressEnter(wrapper)

      expect(push).toHaveBeenCalledTimes(1)
      expect(push).toHaveBeenCalledWith(expectedTarget(testCase.keyword))
    })

    it.each(SEARCH_CASES)(
      '[7·8] $label: 「$input」 + 「검색」 버튼도 한 번 이동한다',
      async (testCase) => {
        const push = vi.spyOn(router, 'push')
        const wrapper = mountHero()
        await typeText(wrapper, testCase.input)

        await clickSearch(wrapper)

        expect(push).toHaveBeenCalledTimes(1)
        expect(push).toHaveBeenCalledWith(expectedTarget(testCase.keyword))
      },
    )

    it('[9] 한글 조합 중 Enter는 이동하지 않고, 그 뒤 일반 Enter는 한 번 이동한다', async () => {
      const push = vi.spyOn(router, 'push')
      const wrapper = mountHero()
      await typeText(wrapper, COMPOSING_CASE.input)

      await pressEnter(wrapper, { composing: true })
      expect(push).not.toHaveBeenCalled()

      await pressEnter(wrapper)
      expect(push).toHaveBeenCalledTimes(1)
      expect(push).toHaveBeenCalledWith(expectedTarget(COMPOSING_CASE.keyword))
    })
  })
})
