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

  // FR-BID-01.14 (디자인 시안 v2 F1 377:10583): 제목이 세 줄 「우리 회사에 맞는 / 공공입찰 공고, / 찰떡같이 알려 드립니다」로 바뀜
  it('[2] h1은 세 줄 「우리 회사에 맞는 · 공공입찰 공고, · 찰떡같이 알려 드립니다」이고 가운데 줄이 강조다', () => {
    const headings = mountHero().findAll('h1')

    expect(headings).toHaveLength(1)
    const lines = headings[0].findAll('.home-hero__line')
    expect(lines.map((line) => line.text())).toEqual([
      '우리 회사에 맞는',
      '공공입찰 공고,',
      '찰떡같이 알려 드립니다',
    ])
    expect(lines[1].classes()).toContain('home-hero__line--accent')
  })

  // FR-BID-01.14: 시안(377:10585)에서 설명 문단을 숨겨 뺐다. 링크 문구는 그대로 본다
  it('[3] 비로그인이면 설명 문단 없이 「로그인하고 맞춤 공고 보기 →」가 보인다', () => {
    const wrapper = mountHero()

    expect(wrapper.text()).not.toContain('나라장터 공고를 모아')
    expect(recommendedLink(wrapper).text()).toBe('로그인하고 맞춤 공고 보기 →')
  })

  it('[4] 로그인하면 「로그인」 글자가 없고 링크는 「맞춤 공고 보기 →」다', () => {
    login()
    const wrapper = mountHero()

    expect(wrapper.text()).not.toContain('로그인')
    expect(recommendedLink(wrapper).text()).toBe('맞춤 공고 보기 →')
  })

  // FR-MYPAGE-01.20: 모양(밑줄 · 화살표 움직임)은 공통 클래스가 맡고, 화살표는 읽지 않게 따로 둔다
  it('[01.20] 맞춤 링크는 ui-more-link이고 화살표는 aria-hidden 칸이다', () => {
    const link = recommendedLink(mountHero())
    const arrow = link.find('.ui-more-link__arrow')

    expect(link.classes()).toContain('ui-more-link')
    expect(arrow.text()).toBe('→')
    expect(arrow.attributes('aria-hidden')).toBe('true')
  })

  it('[5] 맞춤 링크는 비로그인·로그인 모두 /recommended다', () => {
    expect(recommendedLink(mountHero()).exists()).toBe(true)

    login()
    expect(recommendedLink(mountHero()).exists()).toBe(true)
  })

  it('[6] 검색창이 자리 표시·읽기 프로그램용 이름·최대 100자로 들어 있다', () => {
    const input = mountHero().find('input')

    // FR-BID-01.14 (디자인 시안 v2 F1 377:10591): 홈 검색창 자리 표시는 하십시오체
    expect(input.attributes('placeholder')).toBe('공고명으로 검색하십시오 (예: 시스템 구축)')
    expect(input.attributes('aria-label')).toBe('공고명 검색')
    expect(input.attributes('maxlength')).toBe('100')
  })

  it('[FR-BID-01.14] 분야 키워드 칩은 그 검색어의 /bids?keyword= 링크다', () => {
    const links = mountHero().findAll('.home-hero__keyword')

    expect(links.map((a) => [a.text(), a.attributes('href')])).toEqual([
      [
        '정보시스템 개발',
        '/bids?keyword=%EC%A0%95%EB%B3%B4%EC%8B%9C%EC%8A%A4%ED%85%9C+%EA%B0%9C%EB%B0%9C',
      ],
      ['홈페이지 구축', '/bids?keyword=%ED%99%88%ED%8E%98%EC%9D%B4%EC%A7%80+%EA%B5%AC%EC%B6%95'],
      ['시설관리', '/bids?keyword=%EC%8B%9C%EC%84%A4%EA%B4%80%EB%A6%AC'],
      ['홍보 · 행사', '/bids?keyword=%ED%99%8D%EB%B3%B4+%C2%B7+%ED%96%89%EC%82%AC'],
    ])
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
