import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

// FR-BID-01.32 배포 검수 공통 (테스트는 CSS를 그리지 않아 스타일 파일 글자를 직접 읽는다, homeDesign.spec.js와 같은 방식)
const read = (path) => readFileSync(resolve(cwd(), path), 'utf8')
const tokens = read('src/styles/tokens.css')

describe('배포 검수 공통 토큰 (FR-BID-01.32)', () => {
  it('1(D1) 헤더 · 펼친 메뉴 아래 연한 청록 그림자 8%, 메뉴 칸 모서리 0 예외를 주석으로 남긴다', () => {
    expect(tokens).toMatch(/--shadow-header:\s*0 4px 14px rgba\(14, 138, 156, 0\.08\)/)
    expect(tokens).toMatch(/--shadow-header-panel:\s*0 8px 24px rgba\(14, 138, 156, 0\.08\)/)
    expect(tokens).toMatch(/모서리 0[^\n]*\n?[^\n]*예외/)
    const header = read('src/components/layout/AppHeader.vue')
    expect(header).toMatch(
      /\.app-header__panel-col--open,\s*\.app-header__panel-col:hover,\s*\.app-header__panel-col:focus-within\s*\{\s*background:\s*linear-gradient\(90deg,\s*transparent[^;]*var\(--teal-50\)[^;]*transparent/,
    )
  })

  it('2 챗봇 자리: 1440 이상 48 · 1440 미만 40 · 600 미만 20, 크기는 어디서나 60', () => {
    const edges = [...tokens.matchAll(/--chatbot-edge:\s*(\d+)px/g)].map((m) => Number(m[1]))
    expect(edges).toEqual([48, 40, 20])
    const sizes = [...tokens.matchAll(/--chatbot-size:\s*(\d+)px/g)].map((m) => Number(m[1]))
    expect(new Set(sizes)).toEqual(new Set([60]))
    // 600 미만은 맨 아래에 챗봇 높이 + 여백만큼 빈자리 (마지막 줄을 가리지 않게).
    // FR-BID-01.35 G10: 빈자리는 푸터 한 곳만 둔다(본문 .app-main과 두 번 겹치지 않게, #1313 지은 참고)
    const footer = read('src/components/layout/AppFooter.vue')
    expect(footer).toMatch(
      /max-width:\s*599\.98px\)\s*\{\s*\.app-footer\s*\{\s*padding-bottom:\s*calc\(var\(--chatbot-size\) \+ var\(--chatbot-edge\)/,
    )
    const app = read('src/App.vue')
    expect(app).not.toMatch(/padding-bottom/)
  })

  it('5(D2 → 01.38 P1) 베벨은 챗봇 버튼 전용이고 안쪽 베벨 토큰은 없으며 AI 상자 · 버튼은 --shadow-ai를 쓴다', () => {
    expect(tokens).toMatch(/챗봇 버튼 전용/)
    expect(tokens).not.toMatch(/베벨은 AI 관련에만/)
    expect(tokens).not.toMatch(/--ai-bevel-inset/)
    expect(tokens).toMatch(/--shadow-ai:\s*[^;]*rgba\(14, 138, 156,[^;]*;/)
    for (const file of [
      'src/components/biddetail/BidChanges.vue',
      'src/components/biddetail/BidAiSummary.vue',
      'src/components/prespec/PreSpecChecklist.vue',
      'src/components/ui/UiAiButton.vue',
      'src/components/home/HomePickCards.vue',
    ]) {
      const src = read(file)
      expect(src).toMatch(/box-shadow:\s*var\(--shadow-ai\)/)
      expect(src).not.toMatch(/--fab-shadow|--ai-bevel-inset/)
    }
    // AI 상자: 청록 바탕 · 모서리 6 · 테두리 없음
    for (const file of [
      'src/components/biddetail/BidChanges.vue',
      'src/components/biddetail/BidAiSummary.vue',
    ]) {
      expect(read(file)).toMatch(/background:\s*var\(--teal-50\)/)
    }
    expect(read('src/components/chat/ChatWidget.vue')).toMatch(/--fab-shadow/)
  })

  it('P5(01.38) 공고 · 사전규격 목록 줄과 카드의 제목은 600이다', () => {
    expect(read('src/components/BidRow.vue')).toMatch(/\.bid-row__title \{[^}]*font-weight:\s*600;/)
    expect(read('src/components/BidCard.vue')).toMatch(/bid-card__title [^"]*font-weight-semibold/)
    expect(read('src/components/PreSpecCard.vue')).toMatch(
      /pre-spec-card__title [^"]*font-weight-semibold/,
    )
  })
})
