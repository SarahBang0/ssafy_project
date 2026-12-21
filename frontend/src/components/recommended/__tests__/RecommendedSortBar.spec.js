import { describe, expect, it } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import RecommendedSortBar from '@/components/recommended/RecommendedSortBar.vue'

// FR-MATCH-01.14 맞춤 공고 정렬 바 (건수·기준 시각 알약·정렬 탭)
// FR-MATCH-02.7 R3(배포 검수 2차): 「마감순」 글자가 「마감임박순」으로 바뀌어 기대 글자만 고쳤다 (정렬 값 closeAt · 이벤트는 그대로).
// FR-BID-01.64 1번(12/21): 「마감임박순」 → 「마감 임박순」, 「금액순」 → 「금액 높은순」(전체 공고와 같은 이름)으로 기대 글자만 고쳤다.
const COLLECTED_AT = '2026-12-03T10:00:00+09:00'

function mountBar(props = {}) {
  return mount(RecommendedSortBar, { props: { sort: 'score', totalCount: 48, ...props } })
}

// FR-MATCH-01.26(12/08): 정렬이 글자 탭에서 고르기(select)로 바뀌어 [5]를 고쳤다 (구조만, 이름 · 이벤트 기대값은 그대로).
// FR-BID-01.39(12/11): select → UiSelect(열고 항목 누르기)로 조작만 바꿨다. 기대값은 그대로.
const sortField = (wrapper) => wrapper.find('.ui-select__field')
const openSort = async (wrapper) => {
  await sortField(wrapper).trigger('click')
  return wrapper.findAll('[role="option"]')
}
const chooseSort = async (wrapper, label) => {
  const options = await openSort(wrapper)
  await options.find((o) => o.text() === label).trigger('click')
}
const selectedLabel = (wrapper) => sortField(wrapper).text()
const pill = (wrapper) => {
  const chip = wrapper.find('.v-chip')
  return chip.exists() ? chip.text() : null
}

describe('RecommendedSortBar', () => {
  it('[5] 선택지는 「일치 많은순」·「마감 임박순」·「금액 높은순」 세 개이고 이름은 「정렬」이다', async () => {
    const wrapper = mountBar()

    expect((await openSort(wrapper)).map((o) => o.text())).toEqual([
      '일치 많은순',
      '마감 임박순',
      '금액 높은순',
    ])
    expect(sortField(wrapper).attributes('aria-label')).toBe('정렬')
  })

  it.each([
    ['score', '일치 많은순'],
    ['closeAt', '마감 임박순'],
    ['price', '금액 높은순'],
  ])('[5] sort가 「%s」이면 「%s」가 선택돼 있다', async (sort, label) => {
    const wrapper = mountBar({ sort })
    await flushPromises()

    expect(selectedLabel(wrapper)).toBe(label)
  })

  it('[5] 다른 정렬 「금액 높은순」을 고르면 update:sort가 「price」로 한 번 올라온다', async () => {
    const wrapper = mountBar({ sort: 'closeAt' })

    await chooseSort(wrapper, '금액 높은순')

    expect(wrapper.emitted('update:sort')).toEqual([['price']])
  })

  it('[5] 지금 정렬을 다시 고르면 이벤트가 없다', async () => {
    const wrapper = mountBar({ sort: 'closeAt' })

    await chooseSort(wrapper, '마감 임박순')

    expect(wrapper.emitted('update:sort')).toBeUndefined()
  })

  it('[4] 건수는 천 단위 쉼표로 「1,234건」이다', () => {
    expect(mountBar({ totalCount: 1234 }).text()).toContain('1,234건')
  })

  it('[4] totalCount가 없으면 건수 글자가 없다', () => {
    expect(mountBar({ totalCount: null }).text()).not.toMatch(/\d건/)
  })

  // FR-MYPAGE-01.11 (디자이너 검수 12/08): 제목 옆 기준 시각 알약을 없애고 LNB 상자(SectionShell)로 넘긴다
  it('[4] collectedAt이 있어도 줄에 기준 시각 알약이 없다', () => {
    expect(pill(mountBar({ collectedAt: COLLECTED_AT }))).toBeNull()
    expect(mountBar({ collectedAt: COLLECTED_AT }).text()).not.toContain('기준')
  })

  it('[4] collectedAt이 null이면 알약이 없다', () => {
    expect(pill(mountBar({ collectedAt: null }))).toBeNull()
  })

  // FR-BID-01.64 2번: 정렬 칸은 테두리형(찜 목록과 같은 모양) — 칸 안 작은 이름표 없이 값만, 읽기 이름은 「정렬」
  it('[FR-BID-01.64 2] 정렬 칸이 테두리형이고 칸 안 작은 이름표가 없다', () => {
    const wrapper = mountBar()

    expect(wrapper.find('.ui-select').classes()).toContain('ui-select--outlined')
    expect(wrapper.find('.ui-select__field-label').exists()).toBe(false)
    expect(sortField(wrapper).attributes('aria-label')).toBe('정렬')
  })

  it('[12] 줄이 flex-wrap이라 좁은 화면에서 줄바꿈된다', () => {
    expect(mountBar().classes()).toContain('flex-wrap')
  })
})
