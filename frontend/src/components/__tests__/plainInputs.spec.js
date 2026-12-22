import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

import chatSource from '@/components/chat/ChatPanel.vue?raw'
import pickerSource from '@/components/posts/PostBidPicker.vue?raw'

// FR-BID-02.31 일반 입력 칸 G2 모양 · 마우스 올림 테두리 없음.
// jsdom은 CSS를 그리지 않아 규칙 글자로 확인한다 (모양은 1920 · 1280 · 360 캡처, categoryMenu.spec.js와 같은 방식).
const tokens = readFileSync(resolve(cwd(), 'src/styles/tokens.css'), 'utf8')
const block = (source, selector) => {
  const at = source.indexOf(`${selector} {`)
  if (at < 0) throw new Error(`규칙이 없습니다: ${selector}`)
  return source.slice(at, source.indexOf('}', at))
}

describe('일반 입력 칸 G2 · 마우스 올림 (FR-BID-02.31)', () => {
  it('3번 마우스 올림: 초점 · 오류가 아닌 outlined 칸은 올려도 테두리가 투명하다 (Vuetify :hover 0.87을 특이도로 이긴다)', () => {
    const css = block(
      tokens,
      ':is(.v-application, .v-overlay-container)\n  .v-field--variant-outlined:not(.v-field--focused):not(.v-field--error):hover\n  .v-field__outline',
    )
    expect(css).toMatch(/--v-field-border-opacity:\s*0/)
  })

  it('2번 공고 고르기 · 챗봇 질문 칸: 바탕 --field-bg · 테두리 없음 · 모서리 6, 초점이면 청록 1px', () => {
    for (const [source, box, focus] of [
      [pickerSource, '.post-bid-picker__search', '.post-bid-picker__search:focus-within'],
      [chatSource, '.chat__input', '.chat__input:focus'],
    ]) {
      const base = block(source, box)
      expect(base).toMatch(/background:\s*var\(--field-bg\)/)
      expect(base).toMatch(/border:\s*1px solid transparent/)
      expect(base).toMatch(/border-radius:\s*var\(--radius-md\)/)
      expect(block(source, focus)).toMatch(/border-color:\s*var\(--accent-strong\)/)
    }
  })
})
