import { describe, expect, it } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import SearchResultBar from '@/components/SearchResultBar.vue'

function mountBar(props = {}) {
  return mount(SearchResultBar, { props: { sort: 'latest', totalCount: 48, ...props } })
}

// FR-BID-02.22(12/08): 정렬이 글자 탭(role=tab)에서 고르기(select 「최신순 ▾」)로 바뀌어 [8]을 고쳤다 (구조 · 이름만).
// 이름 「최신 공고순」 → 「최신순」. 선택된 하나 · 다른 값을 고르면 update:sort 한 번 · 같은 값이면 이벤트 없음은 그대로 본다.
const sortSelect = (wrapper) => wrapper.find('select')
const optionTexts = (wrapper) =>
  sortSelect(wrapper)
    .findAll('option')
    .map((o) => o.text())

describe('SearchResultBar', () => {
  describe('정렬 고르기', () => {
    it('[8] 선택지는 「최신순」·「마감 임박순」·「금액 높은순」 세 개다', () => {
      expect(optionTexts(mountBar())).toEqual(['최신순', '마감 임박순', '금액 높은순'])
    })

    it('[8] 고르기의 이름은 「정렬」이다', () => {
      expect(sortSelect(mountBar()).element.closest('label').textContent).toContain('정렬')
    })

    it.each([
      ['latest', '최신순'],
      ['closeAt', '마감 임박순'],
      ['price', '금액 높은순'],
    ])('[8] sort가 「%s」이면 「%s」가 선택돼 있다', async (sort, label) => {
      const wrapper = mountBar({ sort })
      await flushPromises()
      const select = sortSelect(wrapper).element

      expect(select.options[select.selectedIndex].text.trim()).toBe(label)
    })

    it('[8] 「금액 높은순」을 고르면 update:sort가 「price」로 한 번 올라온다', async () => {
      const wrapper = mountBar({ sort: 'closeAt' })

      await sortSelect(wrapper).setValue('price')

      expect(wrapper.emitted('update:sort')).toEqual([['price']])
    })

    it('[8] 지금 정렬을 다시 고르면 이벤트가 없다', async () => {
      const wrapper = mountBar({ sort: 'closeAt' })

      await sortSelect(wrapper).setValue('closeAt')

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
