import { describe, expect, it } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import RecommendedSortBar from '@/components/recommended/RecommendedSortBar.vue'

// FR-MATCH-01.14 맞춤 공고 정렬 바 (건수·기준 시각 알약·정렬 탭)
const COLLECTED_AT = '2026-12-03T10:00:00+09:00'

function mountBar(props = {}) {
  return mount(RecommendedSortBar, { props: { sort: 'score', totalCount: 48, ...props } })
}

const tabs = (wrapper) => wrapper.findAll('[role="tab"]')
const tabByLabel = (wrapper, label) => tabs(wrapper).find((tab) => tab.text() === label)
const pill = (wrapper) => {
  const chip = wrapper.find('.v-chip')
  return chip.exists() ? chip.text() : null
}

describe('RecommendedSortBar', () => {
  it('[5] 탭은 「점수순」·「마감순」·「금액순」 세 개이고 묶음 이름은 「정렬」이다', () => {
    const wrapper = mountBar()

    expect(tabs(wrapper).map((tab) => tab.text())).toEqual(['점수순', '마감순', '금액순'])
    expect(wrapper.find('[role="tablist"]').attributes('aria-label')).toBe('정렬')
  })

  it.each([
    ['score', '점수순'],
    ['closeAt', '마감순'],
    ['price', '금액순'],
  ])('[5] sort가 「%s」이면 「%s」만 선택돼 있다', async (sort, label) => {
    const wrapper = mountBar({ sort })
    await flushPromises() // Vuetify 탭 묶음이 선택 상태를 한 틱 뒤에 맞춘다

    const selected = tabs(wrapper).filter((tab) => tab.attributes('aria-selected') === 'true')
    expect(selected.map((tab) => tab.text())).toEqual([label])
  })

  it('[5] 다른 탭 「금액순」을 누르면 update:sort가 「price」로 한 번 올라온다', async () => {
    const wrapper = mountBar({ sort: 'closeAt' })

    await tabByLabel(wrapper, '금액순').trigger('click')

    expect(wrapper.emitted('update:sort')).toEqual([['price']])
  })

  it('[5] 지금 탭을 누르면 이벤트가 없다', async () => {
    const wrapper = mountBar({ sort: 'closeAt' })

    await tabByLabel(wrapper, '마감순').trigger('click')

    expect(wrapper.emitted('update:sort')).toBeUndefined()
  })

  it('[4] 건수는 천 단위 쉼표로 「1,234건」이다', () => {
    expect(mountBar({ totalCount: 1234 }).text()).toContain('1,234건')
  })

  it('[4] totalCount가 없으면 건수 글자가 없다', () => {
    expect(mountBar({ totalCount: null }).text()).not.toMatch(/\d건/)
  })

  it('[4] collectedAt이 있으면 「12월 3일 10:00 기준」 알약이 보인다', () => {
    expect(pill(mountBar({ collectedAt: COLLECTED_AT }))).toBe('12월 3일 10:00 기준')
  })

  it('[4] collectedAt이 null이면 알약이 없다', () => {
    expect(pill(mountBar({ collectedAt: null }))).toBeNull()
  })

  it('[12] 줄이 flex-wrap이라 좁은 화면에서 줄바꿈된다', () => {
    expect(mountBar().classes()).toContain('flex-wrap')
  })
})
