import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import SearchBox from '@/components/SearchBox.vue'

function mountBox(props = {}) {
  return mount(SearchBox, { props })
}

async function typeText(wrapper, value) {
  await wrapper.find('input').setValue(value)
}

function searchButton(wrapper) {
  return wrapper.findAll('button').find((button) => button.text() === '검색')
}

describe('SearchBox', () => {
  it('[1] 자리 표시·읽기 프로그램용 이름·최대 100자가 입력칸에 있다', () => {
    const input = mountBox().find('input')

    expect(input.attributes('placeholder')).toBe('공고명으로 검색 (예: 시스템 구축)')
    expect(input.attributes('aria-label')).toBe('공고명 검색')
    expect(input.attributes('maxlength')).toBe('100')
  })

  it('[1] modelValue를 입력칸에 보여 주고 입력하면 update:modelValue가 올라온다', async () => {
    const wrapper = mountBox({ modelValue: '시스템' })
    expect(wrapper.find('input').element.value).toBe('시스템')

    await typeText(wrapper, '시스템 구축')

    expect(wrapper.emitted('update:modelValue')).toEqual([['시스템 구축']])
  })

  it('[1] Enter를 누르면 앞뒤 공백을 지운 검색어로 search가 한 번 올라온다', async () => {
    const wrapper = mountBox()
    await typeText(wrapper, '  시스템 구축  ')

    await wrapper.find('input').trigger('keydown', { key: 'Enter' })

    expect(wrapper.emitted('search')).toEqual([['시스템 구축']])
  })

  it('[1] 「검색」 버튼을 누르면 앞뒤 공백을 지운 검색어로 search가 한 번 올라온다', async () => {
    const wrapper = mountBox()
    await typeText(wrapper, '  시스템 구축  ')

    await searchButton(wrapper).trigger('click')

    expect(wrapper.emitted('search')).toEqual([['시스템 구축']])
  })

  it.each(['', '   '])('[1] 입력이 「%s」이면 search는 빈 글자로 올라온다', async (value) => {
    const wrapper = mountBox()
    await typeText(wrapper, value)

    await wrapper.find('input').trigger('keydown', { key: 'Enter' })
    await searchButton(wrapper).trigger('click')

    expect(wrapper.emitted('search')).toEqual([[''], ['']])
  })

  it('[1] 한글 조합 중 Enter는 무시하고, 그 뒤 일반 Enter는 한 번 올린다', async () => {
    const wrapper = mountBox()
    await typeText(wrapper, '시스템')

    await wrapper.find('input').trigger('keydown', { key: 'Enter', isComposing: true })
    expect(wrapper.emitted('search')).toBeUndefined()

    await wrapper.find('input').trigger('keydown', { key: 'Enter' })
    expect(wrapper.emitted('search')).toEqual([['시스템']])
  })

  // BUG-573: Safari는 조합을 끝내는 Enter에서 isComposing이 false이고 keyCode가 229로 온다
  it('[1] Safari처럼 keyCode 229로 오는 조합 중 Enter도 무시하고, 그 뒤 일반 Enter는 한 번 올린다', async () => {
    const wrapper = mountBox()
    await typeText(wrapper, '도로')

    await wrapper.find('input').trigger('keydown', { key: 'Enter', keyCode: 229 })
    expect(wrapper.emitted('search')).toBeUndefined()

    await wrapper.find('input').trigger('keydown', { key: 'Enter', keyCode: 13 })
    expect(wrapper.emitted('search')).toEqual([['도로']])
  })
})
