import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import KeywordField from '@/components/conditions/KeywordField.vue'

// FR-BID-01.64 7번: Enter로 더한 칩이 입력 칸 아래에 생긴다. FR-MYPAGE-01.36: 순서는 이름 → 입력 칸 → 칩 줄 → 거절 문구다
describe('KeywordField 칩 위치 (FR-BID-01.64)', () => {
  it('칩 줄이 이름과 입력 칸 뒤, 거절 문구 앞에 있다', async () => {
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
    expect(follows(input, chips)).toBe(true)
    expect(follows(chips, error)).toBe(true)
  })
})

describe('KeywordField 칩 지우기 버튼 (FR-MYPAGE-01.29)', () => {
  it('동그라미 없는 X이고 「○○ 삭제」를 누르면 지워지며, 공통 CSS는 버튼 18px · 아이콘 16px다', async () => {
    const wrapper = mount(KeywordField, {
      props: { label: '관심 키워드', kind: 'include', inputId: 'kw', modelValue: ['챗봇'] },
    })

    const close = wrapper.find('button[aria-label="챗봇 삭제"]')
    expect(close.find('svg.lucide-x').exists()).toBe(true)
    expect(close.find('svg.lucide-circle-x').exists()).toBe(false)
    await close.trigger('click')
    expect(wrapper.emitted('update:modelValue')).toEqual([[[]]])

    const theme = readFileSync(resolve(cwd(), 'src/styles/vuetify-theme.css'), 'utf8')
    expect(theme).toMatch(/\n\.v-chip \.v-chip__close \{[^}]*flex:\s*0 0 18px;[^}]*height:\s*18px;/)
    expect(theme).toMatch(/\n\.v-chip \.v-chip__close \.v-icon \{\s*font-size:\s*16px;/)
  })
})
