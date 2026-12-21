import { describe, expect, it } from 'vitest'

import backdropSource from '@/components/layout/SiteBackdrop.vue?raw'

// BUG-1692: 공통 배경의 오른쪽 하늘 빛 덩어리가 양옆 mask를 통해 본문 끝 바깥에 푸른 세로 띠로 드러난다.
// 고친 방향은 하늘 빛 덩어리 투명도를 0.4로 낮추는 것이다. 실제 띠 세기는 크롬 캡처(본문 숨김, 본문 끝~+250px 빨강 값 하락)로 본다 (jsdom은 CSS를 계산하지 않는다).
const style = backdropSource.slice(backdropSource.indexOf('<style'))

// 선택자 한 줄로 시작하는 규칙의 중괄호 안쪽. 중첩이 없는 일반 규칙용
function ruleBody(selector) {
  const escaped = selector.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  const match = style.match(new RegExp(`^${escaped}\\s*\\{([^}]*)\\}`, 'm'))
  return match ? match[1] : null
}

// @keyframes · @media처럼 중괄호가 중첩된 블록의 안쪽
function blockBody(header) {
  const start = style.indexOf(header)
  if (start < 0) return null
  const open = style.indexOf('{', start)
  let depth = 0
  for (let i = open; i < style.length; i += 1) {
    if (style[i] === '{') depth += 1
    if (style[i] === '}') depth -= 1
    if (depth === 0) return style.slice(open + 1, i)
  }
  return null
}

describe('SiteBackdrop 하늘 빛 덩어리 세로 띠 (BUG-1692)', () => {
  it('[1] 하늘 빛 덩어리는 투명도 0.4로 옅게 그린다', () => {
    const body = ruleBody('.site-backdrop__blob--sky')

    expect(body).not.toBeNull()
    expect(body).toMatch(/(^|[\s;])opacity:\s*0?\.4\s*;/)
  })

  it('[2] 청록 · 보라 빛 덩어리는 투명도를 따로 주지 않는다', () => {
    const teal = ruleBody('.site-backdrop__blob--teal')
    const violet = ruleBody('.site-backdrop__blob--violet')

    expect(teal).not.toBeNull()
    expect(violet).not.toBeNull()
    expect(teal).not.toMatch(/(^|[\s;])opacity\s*:/)
    expect(violet).not.toMatch(/(^|[\s;])opacity\s*:/)
  })

  it('[3] 하늘 덩어리 애니메이션(site-glow-b)은 투명도를 바꾸지 않는다', () => {
    const body = blockBody('@keyframes site-glow-b')

    expect(body).not.toBeNull()
    expect(body).not.toMatch(/opacity\s*:/)
  })

  it('[4] 빛 덩어리 공통 규칙과 움직임 줄이기 규칙은 투명도를 덮어쓰지 않는다', () => {
    const common = ruleBody('.site-backdrop__blob')
    const reduced = blockBody('@media (prefers-reduced-motion: reduce)')

    expect(common).not.toBeNull()
    expect(reduced).not.toBeNull()
    expect(common).not.toMatch(/(^|[\s;])opacity\s*:/)
    expect(reduced).not.toMatch(/opacity\s*:/)
  })
})
