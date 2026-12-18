// FR-BID-01.61 6번 (12/18 14:20 예진 정정): 3D 찰떡을 둘러싼 궤도 선(heroScene.js RINGS, 안쪽부터 0~4) 중
// 가장 안쪽 0번은 그리지 않고, 그다음 1 · 2번은 진하기 절반, 바깥 3 · 4번 · 빛 번짐은 그대로.
// 7번 (12/18 14:38 예진 캡처 표시 ②, 고름): 큐브 위 ②를 지나는 1번도 그리지 않는다.
// 3D 그림 자체는 jsdom에서 그리지 않으므로 고리 정의 값으로 고정하고, 모양은 크롬 캡처로 본다.
import { describe, expect, it } from 'vitest'
import { RINGS, RING_DOTS } from '../heroScene.js'

describe('히어로 3D 찰떡 둘레 궤도 선 (FR-BID-01.61)', () => {
  it('[1] 고리 정의는 안쪽부터 5개 그대로이고, 안쪽 0 · 1번은 그리지 않는다', () => {
    expect(RINGS).toHaveLength(5)
    const sizes = RINGS.map((ring) => ring.rx)
    expect([...sizes].sort((a, b) => a - b)).toEqual(sizes)
    expect(RINGS.map((ring) => Boolean(ring.hidden))).toEqual([true, true, false, false, false])
  })

  it('[2] 그다음 안쪽 1 · 2번은 진하기 절반(0.42 → 0.21, 0.38 → 0.19)', () => {
    expect(RINGS[1].opacity).toBeCloseTo(0.21, 5)
    expect(RINGS[2].opacity).toBeCloseTo(0.19, 5)
  })

  it('[3] 바깥 3 · 4번은 그대로(0.32 · 0.28)', () => {
    expect(RINGS[3].opacity).toBeCloseTo(0.32, 5)
    expect(RINGS[4].opacity).toBeCloseTo(0.28, 5)
  })

  it('[4] 그리지 않는 0 · 1번 고리 위를 도는 빛 점은 없고, 나머지 고리의 빛 점은 그대로', () => {
    expect(RING_DOTS).toEqual([0, 0, 3, 3, 2])
  })
})
