import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import ListPagination from '@/components/ListPagination.vue'

function mountPagination(page, size, totalCount) {
  return mount(ListPagination, { props: { page, size, totalCount } })
}

describe('ListPagination', () => {
  it('[1] 총 쪽수는 totalCount ÷ size를 올림한 값이다 (41, 20 → 3, 40, 20 → 2)', () => {
    const three = mountPagination(1, 20, 41)
    expect(three.findComponent({ name: 'VPagination' }).props('length')).toBe(3)

    const two = mountPagination(1, 20, 40)
    expect(two.findComponent({ name: 'VPagination' }).props('length')).toBe(2)
  })

  it('[2] page 속성의 쪽이 선택 상태다', () => {
    const wrapper = mountPagination(2, 20, 60)

    expect(wrapper.findComponent({ name: 'VPagination' }).props('modelValue')).toBe(2)
    const current = wrapper.find('[aria-current="true"]')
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

    expect(wrapper.findComponent({ name: 'VPagination' }).exists()).toBe(false)
    expect(wrapper.find('nav').exists()).toBe(false)
    expect(wrapper.find('button').exists()).toBe(false)
  })
})
