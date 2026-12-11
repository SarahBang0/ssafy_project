import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import UiRangeField from '@/components/ui/UiRangeField.vue'
import rangeSource from '@/components/ui/UiRangeField.vue?raw'

// FR-BID-02.27 S1: 한 칸 안 「최소 ~ 최대」 두 입력. 금액은 1,000 단위 쉼표로 보이고 v-model에는 숫자만
const mountRange = (props = {}) =>
  mount(UiRangeField, {
    attachTo: document.body,
    props: { fromLabel: '예산 최소', toLabel: '예산 최대', from: '', to: '', ...props },
  })

describe('UiRangeField (FR-BID-02.27)', () => {
  it('금액은 쉼표를 붙여 보이고 v-model에는 쉼표 없는 숫자를 올린다. 숫자가 아니면 글자 그대로 올린다', async () => {
    const wrapper = mountRange({ from: '1000', to: '' })
    const [min, max] = wrapper.findAll('input')
    expect(min.element.value).toBe('1,000')

    await max.setValue('12345678')
    expect(wrapper.emitted('update:to').at(-1)).toEqual(['12345678'])
    expect(max.element.value).toBe('12,345,678')

    await min.setValue('abc')
    expect(wrapper.emitted('update:from').at(-1)).toEqual(['abc'])
    wrapper.unmount()
  })

  it('칸의 빈 곳(물결)을 누르면 최소 입력으로 가고, 최소 다음 입력은 최대다 (Tab 순서)', async () => {
    const wrapper = mountRange()
    await wrapper.find('.ui-range__sep').trigger('mousedown')
    const inputs = wrapper.findAll('input')
    expect(document.activeElement).toBe(inputs[0].element)
    expect(inputs[0].attributes('aria-label')).toBe('예산 최소')
    expect(inputs[1].attributes('aria-label')).toBe('예산 최대')
    expect(inputs.map((input) => input.attributes('tabindex'))).toEqual([undefined, undefined])
    wrapper.unmount()
  })

  it('type="date"면 두 입력 모두 브라우저 달력(type=date)이고 쉼표를 붙이지 않는다', async () => {
    const wrapper = mountRange({ type: 'date', fromLabel: '마감일 시작', toLabel: '마감일 끝' })
    const [from] = wrapper.findAll('input')
    expect(wrapper.findAll('input[type="date"]')).toHaveLength(2)
    await from.setValue('2026-12-03')
    expect(wrapper.emitted('update:from').at(-1)).toEqual(['2026-12-03'])
    wrapper.unmount()
  })
})

// FR-BID-02.32 1번: 글자는 다른 입력 칸과 같은 --fs-body, 600 미만만 --fs-small (360에서 날짜 두 개 · 큰 금액이 잘려서).
// jsdom은 CSS를 그리지 않아 규칙 글자로 확인한다 (모양은 1920 · 1280 · 360 캡처)
describe('범위 칸 글자 크기 (FR-BID-02.32)', () => {
  it('기본은 --fs-body, 600 미만은 --fs-small', () => {
    const at = rangeSource.indexOf('.ui-range__input {')
    expect(rangeSource.slice(at, rangeSource.indexOf('}', at))).toMatch(
      /font-size:\s*var\(--fs-body\)/,
    )
    const media = rangeSource.indexOf('@media (max-width: 599.98px)')
    expect(media).toBeGreaterThan(-1)
    const inner = rangeSource.slice(media, rangeSource.indexOf('}\n}', media))
    expect(inner).toMatch(/\.ui-range__input\s*\{\s*font-size:\s*var\(--fs-small\)/)
  })
})
