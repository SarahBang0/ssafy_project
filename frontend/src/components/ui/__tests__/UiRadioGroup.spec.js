import { afterEach, describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { defineComponent, ref } from 'vue'

import UiRadioGroup from '../UiRadioGroup.vue'

// FR-MYPAGE-01.29 사이트 모양 라디오 묶음
const OPTIONS = [
  { value: 'true', label: '있음' },
  { value: 'false', label: '없음' },
  { value: '', label: '모름' },
]

let wrapper
const mountGroup = (props = {}, attrs = {}) => {
  wrapper = mount(UiRadioGroup, {
    props: { options: OPTIONS, modelValue: '', ...props },
    attrs,
    attachTo: document.body,
  })
  return wrapper
}
const radios = (w) => w.findAll('input[type="radio"]')
const checked = (w) => radios(w).map((r) => r.element.checked)

describe('UiRadioGroup (FR-MYPAGE-01.29)', () => {
  afterEach(() => {
    wrapper?.unmount()
  })

  it('label이 감싼 진짜 radio이고, 묶음 안은 같은 name · 묶음끼리는 다른 name이며, 고른 값이 켜진다', () => {
    const Two = defineComponent({
      components: { UiRadioGroup },
      setup: () => ({ OPTIONS, value: ref('false') }),
      template: `
        <UiRadioGroup v-model="value" :options="OPTIONS" aria-labelledby="t" />
        <UiRadioGroup v-model="value" :options="OPTIONS" />
      `,
    })
    wrapper = mount(Two, { attachTo: document.body })

    const [first, second] = wrapper.findAll('[role="radiogroup"]')
    expect(first.attributes('aria-labelledby')).toBe('t')
    expect(first.findAll('label').map((l) => l.text())).toEqual(['있음', '없음', '모름'])
    expect(checked(first)).toEqual([false, true, false])
    const names = (group) => new Set(radios(group).map((r) => r.attributes('name')))
    expect(names(first).size).toBe(1)
    expect(names(second).size).toBe(1)
    expect([...names(first)][0]).not.toBe([...names(second)][0])
  })

  it('고르면 그 값을 올린다 (빈 글자 값도)', async () => {
    const w = mountGroup({ modelValue: 'true' })

    await radios(w)[1].setValue(true)
    await radios(w)[2].setValue(true)

    expect(w.emitted('update:modelValue')).toEqual([['false'], ['']])
  })

  it('disabled면 모두 막힌다', () => {
    const w = mountGroup({ disabled: true })

    expect(radios(w).every((r) => r.element.disabled)).toBe(true)
  })
})
