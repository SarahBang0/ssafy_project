import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import KeywordField from '@/components/conditions/KeywordField.vue'

// FR-BID-01.64 7번: 순서는 이름 → 입력 칸 → 거절 문구 → 칩 줄이다 (Enter로 더한 칩이 입력 칸 아래에 생긴다)
describe('KeywordField 칩 위치 (FR-BID-01.64)', () => {
  it('칩 줄이 이름과 입력 칸 뒤, 거절 문구 뒤에 있다', async () => {
    const wrapper = mount(KeywordField, {
      props: { label: '관심 키워드', kind: 'include', inputId: 'kw', modelValue: ['챗봇'] },
    })
    wrapper.vm.showError('이미 넣은 키워드입니다')
    await wrapper.vm.$nextTick()

    const root = wrapper.element
    const label = root.querySelector('label')
    const input = root.querySelector('#kw')
    const error = root.querySelector('#kw-error')
    const chips = root.querySelector('.keyword-field__chip').parentElement
    const follows = (a, b) =>
      Boolean(a.compareDocumentPosition(b) & Node.DOCUMENT_POSITION_FOLLOWING)

    expect(follows(label, input)).toBe(true)
    expect(follows(input, error)).toBe(true)
    expect(follows(error, chips)).toBe(true)
  })
})
