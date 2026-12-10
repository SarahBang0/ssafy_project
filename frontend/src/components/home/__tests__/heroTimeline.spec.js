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

  it('종이가 큐브가 되는 296프레임을 넘는 걸음에서 296에 멈추고 1.5초 그대로 둔다', () => {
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

  // 잡기 식(heroScene.js): 빠르기를 rate 9로 0까지 줄인다, 한 걸음 1/60초
  const GRAB_DT = 1 / 60
  const GRAB_RATE = 9
  function grabbedRun(start, seconds, speed = 1) {
    let state = start
    let s = speed
    const k = 1 - Math.exp(-GRAB_RATE * GRAB_DT)
    const seen = []
    for (let t = 0; t < seconds - 1e-9; t += GRAB_DT) {
      s += (0 - s) * k
      state = stepTimeline(state.frame, GRAB_DT, state.phase, s, true)
      seen.push(state)
    }
    return { state, seen, speed: s }
  }

  it.each([292, 293, 294, 295])(
    '잡은 동안은 296을 넘어도 머묾을 시작하지 않는다 (%s프레임에서 잡음)',
    (frame) => {
      const { seen } = grabbedRun({ frame, phase: null }, 2)
      expect(seen.some((s) => s.frame > CUBE_FRAME)).toBe(true)
      for (const s of seen) expect(s.phase).toBeNull()
    },
  )

  it('잡은 동안은 남아 있던 머묾도 지운다', () => {
    const held = run(atCube(), 0.3)
    expect(held.phase).not.toBeNull()
    const next = stepTimeline(held.frame, GRAB_DT, held.phase, 0, true)
    expect(next).toEqual({ frame: CUBE_FRAME, phase: null })
  })

  it('놓은 뒤 316에서 이어 가고 ease로 되돌아가지 않는다', () => {
    // 머묾 중에 잡았다가 놓으면 heroScene.js가 316으로 옮기고 머묾을 지운다
    const held = run(atCube(), 0.3)
    const grabbed = grabbedRun(held, 1)
    expect(grabbed.state.phase).toBeNull()
    let state = { frame: 316, phase: null }
    let s = grabbed.speed
    const k = 1 - Math.exp(-GRAB_RATE * GRAB_DT)
    for (let t = 0; t < 2; t += GRAB_DT) {
      s += (1 - s) * k
      const next = stepTimeline(state.frame, GRAB_DT, state.phase, s, false)
      expect(next.phase).toBeNull()
      expect(next.frame).toBeGreaterThanOrEqual(state.frame)
      state = next
    }
    expect(state.frame).toBeGreaterThan(316)
  })
})
