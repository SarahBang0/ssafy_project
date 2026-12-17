import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import UiSpinner from '@/components/ui/UiSpinner.vue'
import spinnerSource from '@/components/ui/UiSpinner.vue?raw'

// FR-PRESPEC-01.11: 도는 로딩 아이콘 공통 부품
describe('UiSpinner (FR-PRESPEC-01.11)', () => {
  it('[1] 기본 지름 36, size prop으로 바뀌고, 장식이라 aria-hidden이다', async () => {
    const wrapper = mount(UiSpinner)
    expect(wrapper.attributes('width')).toBe('36')
    expect(wrapper.attributes('height')).toBe('36')
    expect(wrapper.attributes('aria-hidden')).toBe('true')

    await wrapper.setProps({ size: 16 })
    expect(wrapper.attributes('width')).toBe('16')
    expect(wrapper.attributes('height')).toBe('16')
  })

  it('[1] 바퀴는 --teal-100, 호는 --accent 3/4이고 0.9초 linear로 끝없이 돈다', () => {
    const wrapper = mount(UiSpinner)
    expect(wrapper.findAll('circle')).toHaveLength(2)
    expect(spinnerSource).toContain('stroke: var(--teal-100)')
    expect(spinnerSource).toContain('stroke: var(--accent)')
    expect(spinnerSource).toContain('stroke-dasharray: 75 25')
    expect(spinnerSource).toContain('ui-spinner-spin 0.9s linear infinite')
  })

  it('[2] 동작 줄이기면 회전 대신 불투명도 1 ↔ 0.4로 2초에 한 번 깜빡인다', () => {
    const rule = spinnerSource.match(
      /@media \(prefers-reduced-motion: reduce\)\s*\{[\s\S]*?\n\}/,
    )?.[0]
    expect(rule).toContain('ui-spinner-blink 2s')
    expect(rule).not.toContain('rotate')
    expect(spinnerSource).toMatch(/opacity: 1;[\s\S]*opacity: 0\.4;/)
  })
})
