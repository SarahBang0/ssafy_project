import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import SearchTopBar from '@/components/SearchTopBar.vue'
import {
  COMPOSING_CASE,
  SEARCH_CASES,
  clickSearch,
  pressEnter,
  typeText,
} from '@/components/__tests__/searchBoxCases'

const COLLECTED_AT = '2026-12-03T10:00:00+09:00'

function mountBar(props = {}) {
  return mount(SearchTopBar, { props })
}

function pill(wrapper) {
  const chip = wrapper.find('.v-chip')
  return chip.exists() ? chip.text() : null
}

describe('SearchTopBar', () => {
  // FR-BID-02.22(12/08): 확정 시안 B1 제목이 「전체 공고」로 바뀌어 기대 글자만 고쳤다
  it('제목 h1은 「전체 공고」이다', () => {
    const headings = mountBar().findAll('h1')

    expect(headings).toHaveLength(1)
    expect(headings[0].text()).toBe('전체 공고')
  })

  describe('기준 시각', () => {
    it('[1] collectedAt이 있으면 「12월 3일 10:00 기준」 알약이 보인다', () => {
      expect(pill(mountBar({ collectedAt: COLLECTED_AT }))).toBe('12월 3일 10:00 기준')
    })

    it.each([[null], [undefined]])('[1] collectedAt이 %s이면 알약이 없다', (collectedAt) => {
      const wrapper = mountBar({ collectedAt })

      expect(wrapper.find('.v-chip').exists()).toBe(false)
      expect(wrapper.text()).not.toContain('기준')
    })
  })

  describe('검색창 처음 값', () => {
    it('[2] keyword가 「시스템」이면 칸에 「시스템」이 들어 있다', () => {
      expect(mountBar({ keyword: '시스템' }).find('input').element.value).toBe('시스템')
    })

    it('[2] keyword가 없으면 빈 칸이다', () => {
      expect(mountBar().find('input').element.value).toBe('')
      expect(mountBar({ keyword: undefined }).find('input').element.value).toBe('')
    })

    it('[2] keyword 속성이 바뀌면 칸도 바뀌고, 없어지면 비어진다', async () => {
      const wrapper = mountBar({ keyword: '시스템' })

      await wrapper.setProps({ keyword: '유지보수' })
      expect(wrapper.find('input').element.value).toBe('유지보수')

      await wrapper.setProps({ keyword: undefined })
      expect(wrapper.find('input').element.value).toBe('')
    })

    it('[2] 자리 표시는 「공고명으로 검색 (예: 시스템 구축)」이다', () => {
      expect(mountBar().find('input').attributes('placeholder')).toBe(
        '공고명으로 검색 (예: 시스템 구축)',
      )
    })
  })

  describe('검색', () => {
    // 입력→결과 표는 HomeHero와 같은 표(searchBoxCases.js)를 쓴다. 검색 화면의 결과는 update:keyword 값이다.
    it.each(SEARCH_CASES)(
      '[3·4·7] $label: 「$input」 + Enter는 update:keyword 한 번',
      async (testCase) => {
        const wrapper = mountBar()
        await typeText(wrapper, testCase.input)

        await pressEnter(wrapper)

        expect(wrapper.emitted('update:keyword')).toEqual([[testCase.keyword]])
      },
    )

    it.each(SEARCH_CASES)(
      '[3·4·7] $label: 「$input」 + 「검색」 버튼도 update:keyword 한 번',
      async (testCase) => {
        const wrapper = mountBar()
        await typeText(wrapper, testCase.input)

        await clickSearch(wrapper)

        expect(wrapper.emitted('update:keyword')).toEqual([[testCase.keyword]])
      },
    )

    it('[5·7] 한글 조합 중 Enter는 이벤트가 없고, 그 뒤 일반 Enter는 한 번 올라온다', async () => {
      const wrapper = mountBar()
      await typeText(wrapper, COMPOSING_CASE.input)

      await pressEnter(wrapper, { composing: true })
      expect(wrapper.emitted('update:keyword')).toBeUndefined()

      await pressEnter(wrapper)
      expect(wrapper.emitted('update:keyword')).toEqual([[COMPOSING_CASE.keyword]])
    })

    it('[6] 입력칸의 maxlength는 100이다', () => {
      expect(mountBar().find('input').attributes('maxlength')).toBe('100')
    })
  })
})
