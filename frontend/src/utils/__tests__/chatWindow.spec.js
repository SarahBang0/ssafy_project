import { describe, expect, it } from 'vitest'

import { centeredCorner } from '@/utils/chatWindow'

// FR-AI-01.21 챗봇 창 자리. 자리는 창의 오른쪽 아래 모서리 좌표다.
const viewport = { width: 1920, height: 1080 }
const box = { width: 672, height: 672 }
const HEADER = 88

describe('FR-AI-01.21 챗봇 창 자리', () => {
  it('[1] 창의 가운데를 앞 카드의 가운데에 맞춘다', () => {
    expect(centeredCorner({ x: 1400, y: 600 }, box, viewport, HEADER)).toEqual({
      x: 1736,
      y: 936,
    })
  })

  it('[13] 왼쪽 글 · 버튼과 16px 떨어지게 옮기고, 자리가 모자라면 옮기지 않는다', () => {
    const at = { x: 1021, y: 540 }
    const view = { width: 1440, height: 900 }
    // 창 왼쪽이 685 → 701 (685 + 16)
    expect(centeredCorner({ ...at, left: 685 }, box, view, HEADER).x).toBe(701 + 672)
    // 이미 떨어져 있으면 카드 가운데 그대로
    expect(centeredCorner({ ...at, left: 600 }, box, view, HEADER).x).toBe(1021 + 336)
    // 옮기면 오른쪽 24px을 넘는다
    expect(centeredCorner({ ...at, left: 740 }, box, view, HEADER).x).toBe(1021 + 336)
  })

  it('[1][3] 헤더를 가리거나 화면 밖으로 나가면 안쪽 24px까지만 옮긴다', () => {
    // 오른쪽 · 헤더 쪽
    expect(centeredCorner({ x: 1800, y: 200 }, box, viewport, HEADER)).toEqual({
      x: 1920 - 24,
      y: HEADER + 24 + 672,
    })
    // 왼쪽 · 아래쪽
    expect(centeredCorner({ x: 100, y: 1000 }, box, viewport, HEADER)).toEqual({
      x: 24 + 672,
      y: 1080 - 24,
    })
  })
})
