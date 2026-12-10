import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import ListPagination from '@/components/ListPagination.vue'

// FR-BID-02.26 5번(배포 검수 35): v-pagination 대신 자체 줄(« ‹ 숫자 5개 › »)로 바뀌어, VPagination 속성을 보던 [1] · [2] · [5]는
// 같은 뜻을 화면의 숫자 버튼 · aria-current="page" · nav 없음으로 본다 (기대 쪽수 · 선택 쪽은 그대로).
function mountPagination(page, size, totalCount) {
  return mount(ListPagination, { props: { page, size, totalCount } })
}

const numbersOf = (w) => w.findAll('.list-pagination__num').map((b) => b.text())
const button = (w, label) => w.find(`button[aria-label="${label}"]`)

describe('ListPagination', () => {
  it('[1] 총 쪽수는 totalCount ÷ size를 올림한 값이다 (41, 20 → 3, 40, 20 → 2)', () => {
    const three = mountPagination(1, 20, 41)
    expect(numbersOf(three)).toEqual(['1', '2', '3'])

    const two = mountPagination(1, 20, 40)
    expect(numbersOf(two)).toEqual(['1', '2'])
  })

  it('[2] page 속성의 쪽이 선택 상태다', () => {
    const wrapper = mountPagination(2, 20, 60)

    const current = wrapper.find('[aria-current="page"]')
    expect(current.exists()).toBe(true)
    expect(current.text()).toBe('2')
  })

  it('[3] 3쪽 버튼을 누르면 update:page가 [3]으로 한 번 올라온다', async () => {
    const wrapper = mountPagination(1, 20, 60)

    await wrapper
      .findAll('button')
      .find((b) => b.text() === '3')
      .trigger('click')

    expect(wrapper.emitted('update:page')).toEqual([[3]])
  })

  it('[4] 지금 쪽 버튼을 누르면 update:page가 올라오지 않는다', async () => {
    const wrapper = mountPagination(2, 20, 60)

    await wrapper
      .findAll('button')
      .find((b) => b.text() === '2')
      .trigger('click')

    expect(wrapper.emitted('update:page')).toBeUndefined()
  })

  it.each([
    [1, 20],
    [20, 20],
    [0, 20],
  ])('[5] 총 쪽수가 1 이하이면 페이지 줄이 없다 (totalCount %i, size %i)', (totalCount, size) => {
    const wrapper = mountPagination(1, size, totalCount)

    expect(wrapper.find('.list-pagination').exists()).toBe(false)
    expect(wrapper.find('nav').exists()).toBe(false)
    expect(wrapper.find('button').exists()).toBe(false)
  })
})

describe('ListPagination « ‹ 숫자 5개 › » (FR-BID-02.26)', () => {
  it('숫자는 지금 쪽이 든 5개 묶음만이고 끝 쪽 숫자 · 「…」는 없다', () => {
    // 6,760건 ÷ 8 = 845쪽
    expect(numbersOf(mountPagination(1, 8, 6760))).toEqual(['1', '2', '3', '4', '5'])
    expect(numbersOf(mountPagination(7, 8, 6760))).toEqual(['6', '7', '8', '9', '10'])
    expect(numbersOf(mountPagination(845, 8, 6760))).toEqual(['841', '842', '843', '844', '845'])
    // 마지막 묶음은 5개보다 적을 수 있다 (7쪽)
    expect(numbersOf(mountPagination(6, 8, 56))).toEqual(['6', '7'])
    expect(mountPagination(1, 8, 6760).text()).not.toContain('…')
  })

  it('‹ ›는 한 쪽씩, « »는 맨 처음 · 맨 끝 쪽을 올린다', async () => {
    const w = mountPagination(7, 8, 6760)

    await button(w, '이전 쪽').trigger('click')
    await button(w, '다음 쪽').trigger('click')
    await button(w, '첫 쪽').trigger('click')
    await button(w, '마지막 쪽').trigger('click')

    expect(w.emitted('update:page')).toEqual([[6], [8], [1], [845]])
  })

  it('첫 쪽이면 « ‹, 마지막 쪽이면 › »를 누를 수 없고 숫자만 지금 쪽이 상자다', () => {
    const first = mountPagination(1, 8, 40)
    expect(button(first, '첫 쪽').attributes('disabled')).toBeDefined()
    expect(button(first, '이전 쪽').attributes('disabled')).toBeDefined()
    expect(button(first, '다음 쪽').attributes('disabled')).toBeUndefined()

    const last = mountPagination(5, 8, 40)
    expect(button(last, '다음 쪽').attributes('disabled')).toBeDefined()
    expect(button(last, '마지막 쪽').attributes('disabled')).toBeDefined()
    expect(button(last, '첫 쪽').attributes('disabled')).toBeUndefined()

    expect(last.findAll('.list-pagination__num--current').map((b) => b.text())).toEqual(['5'])
    expect(last.findAll('.list-pagination__arrow')).toHaveLength(4)
  })
})
