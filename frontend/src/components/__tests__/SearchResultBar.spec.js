import { describe, expect, it } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import SearchResultBar from '@/components/SearchResultBar.vue'

function mountBar(props = {}) {
  return mount(SearchResultBar, { props: { sort: 'latest', totalCount: 48, ...props } })
}

function tabs(wrapper) {
  return wrapper.findAll('[role="tab"]')
}

function tabByLabel(wrapper, label) {
  return tabs(wrapper).find((tab) => tab.text() === label)
}

describe('SearchResultBar', () => {
  describe('정렬 탭', () => {
    it('[8] 탭은 「최신 공고순」·「마감 임박순」·「금액 높은순」 세 개다', () => {
      expect(tabs(mountBar()).map((tab) => tab.text())).toEqual([
        '최신 공고순',
        '마감 임박순',
        '금액 높은순',
      ])
    })

    it('[8] 탭 묶음의 이름은 「정렬」이다', () => {
      expect(mountBar().find('[role="tablist"]').attributes('aria-label')).toBe('정렬')
    })

    it.each([
      ['latest', '최신 공고순'],
      ['closeAt', '마감 임박순'],
      ['price', '금액 높은순'],
    ])('[8] sort가 「%s」이면 「%s」만 선택돼 있다', async (sort, label) => {
      const wrapper = mountBar({ sort })
      await flushPromises() // Vuetify 탭 묶음이 선택 상태를 한 틱 뒤에 맞춘다
      const selected = tabs(wrapper).filter((tab) => tab.attributes('aria-selected') === 'true')

      expect(selected.map((tab) => tab.text())).toEqual([label])
    })

    it('[8] 「금액 높은순」을 누르면 update:sort가 「price」로 한 번 올라온다', async () => {
      const wrapper = mountBar({ sort: 'closeAt' })

      await tabByLabel(wrapper, '금액 높은순').trigger('click')

      expect(wrapper.emitted('update:sort')).toEqual([['price']])
    })

    it('[8] 지금 선택된 탭을 다시 누르면 이벤트가 없다', async () => {
      const wrapper = mountBar({ sort: 'closeAt' })

      await tabByLabel(wrapper, '마감 임박순').trigger('click')

      expect(wrapper.emitted('update:sort')).toBeUndefined()
    })
  })

  describe('결과 건수', () => {
    function countText(wrapper) {
      return wrapper.text().replace(/\s+/g, ' ')
    }

    it.each([
      [48, '검색 결과 48건'],
      [1284, '검색 결과 1,284건'],
      [0, '검색 결과 0건'],
    ])('[9] totalCount %s이면 「%s」가 보인다', (totalCount, expected) => {
      expect(countText(mountBar({ totalCount }))).toContain(expected)
    })

    it.each([[null], [undefined]])('[9] totalCount가 %s이면 건수 글자가 없다', (totalCount) => {
      expect(countText(mountBar({ totalCount }))).not.toContain('검색 결과')
      expect(countText(mountBar({ totalCount }))).not.toMatch(/\d+건/)
    })
  })
})
