// FR-BID-01.30: 홈 히어로 3D 큐브에서 머물기 · 큐브 → 찰떡 천천히 (시간 계산만, 3D 그림은 D-98 4번대로 보지 않는다)
import { describe, it, expect } from 'vitest'
import { stepTimeline, CUBE_FRAME, CUBE_HOLD, MOCHI_FRAME, CUBE_TO_MOCHI } from '../heroTimeline.js'

const STEP = 0.05

// 한 걸음씩 seconds초 동안 돌린다
function run(start, seconds) {
  let state = start
  for (let t = 0; t < seconds - 1e-9; t += STEP) {
    state = stepTimeline(state.frame, STEP, state.phase)
  }
  return state
}

// 296을 막 넘은 때(머묾 시작)
function atCube() {
  return stepTimeline(295, STEP)
}

describe('heroTimeline (FR-BID-01.30)', () => {
  it.each([
    ['숨쉬기(앞)', 50, 1],
    ['찰떡 → 종이', 200, 1.75],
    ['종이 → 큐브', 285, 1.75],
    ['숨쉬기(뒤)', 350, 1],
  ])('%s 구간은 %s프레임에서 %s배로 간다', (_, frame, rate) => {
    const next = stepTimeline(frame, 0.1)
    expect(next.phase).toBeNull()
    expect(next.frame - frame).toBeCloseTo(0.1 * 24 * rate, 5)
  })

  it('종이가 큐브가 되는 296프레임을 넘는 걸음에서 296에 멈추고 0.8초 그대로 둔다', () => {
    const start = atCube()
    expect(start.frame).toBe(CUBE_FRAME)
    const held = run(start, CUBE_HOLD - STEP)
    expect(held.frame).toBe(CUBE_FRAME)
    expect(held.phase).not.toBeNull()
    expect(run(start, CUBE_HOLD + STEP).frame).toBeGreaterThan(CUBE_FRAME)
  })

  it('머문 뒤 1.2초에 296 → 320을 ease-in-out으로 간다 (가운데 절반, 처음 · 끝은 직선보다 덜 움직임)', () => {
    const eased = run(atCube(), CUBE_HOLD)
    const span = MOCHI_FRAME - CUBE_FRAME
    const linear = (seconds) => CUBE_FRAME + (span * seconds) / CUBE_TO_MOCHI

    expect(run(eased, CUBE_TO_MOCHI / 2).frame).toBeCloseTo(CUBE_FRAME + span / 2, 5)
    expect(run(eased, 0.15).frame).toBeLessThan(linear(0.15))
    expect(run(eased, CUBE_TO_MOCHI - 0.15).frame).toBeGreaterThan(linear(CUBE_TO_MOCHI - 0.15))
    expect(run(eased, CUBE_TO_MOCHI - STEP).phase).not.toBeNull()
  })

  it('찰떡이 되면(320) 머묾을 끝내고 블렌더 빠르기로 이어 간다', () => {
    const done = run(atCube(), CUBE_HOLD + CUBE_TO_MOCHI)
    expect(done).toEqual({ frame: MOCHI_FRAME, phase: null })
    expect(stepTimeline(done.frame, 0.1).frame).toBeCloseTo(MOCHI_FRAME + 2.4, 5)
  })

  it('잡아서 머묾을 지우면 그 자리에서 보통 빠르기로 간다', () => {
    const held = run(atCube(), 0.3)
    const next = stepTimeline(held.frame, 0.1, null)
    expect(next.phase).toBeNull()
    expect(next.frame - CUBE_FRAME).toBeCloseTo(0.1 * 24 * 1.75, 5)
  })
})
