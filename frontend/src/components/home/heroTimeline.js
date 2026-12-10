// 홈 히어로 3D 움직임의 시간 계산 (three 없이, heroScene.js가 프레임마다 부른다)
// FR-BID-01.26 12번(지시 18): 바뀌는 구간(95~316프레임)은 1.75배 빠르게, 앞뒤 8프레임에 걸쳐 넘어간다. 숨쉬기는 블렌더 그대로
// FR-BID-01.30: 종이가 큐브가 된 뒤(296프레임) 0.8초 머물고, 큐브 → 찰떡(296 → 320)은 1.2초 ease-in-out으로 간다
export const ANIM_FPS = 24
export const ANIM_CHANGE = [95, 316]
export const ANIM_CHANGE_SPEED = 1.75
export const ANIM_CHANGE_RAMP = 8
export const CUBE_FRAME = 296
export const CUBE_HOLD = 0.8
export const MOCHI_FRAME = 320
export const CUBE_TO_MOCHI = 1.2

function smoothstep(x, from, to) {
  const t = Math.min(1, Math.max(0, (x - from) / (to - from)))
  return t * t * (3 - 2 * t)
}

export function easeInOutCubic(t) {
  return t < 0.5 ? 4 * t ** 3 : 1 - (-2 * t + 2) ** 3 / 2
}

// 그 프레임의 빠르기 배수 (바뀌는 구간 1.75배, 앞뒤 8프레임에 걸쳐 넘어감)
export function changeRate(frame) {
  const [from, to] = ANIM_CHANGE
  const changing =
    smoothstep(frame, from, from + ANIM_CHANGE_RAMP) *
    (1 - smoothstep(frame, to - ANIM_CHANGE_RAMP, to))
  return 1 + (ANIM_CHANGE_SPEED - 1) * changing
}

// 한 걸음: 지금 프레임 · 지난 시간(초) · 머묾 상태(null | { kind: 'hold' | 'ease', t }) · 빠르기(잡으면 0으로 줄어듦)
// · 잡은 상태(잡은 동안 · 놓고 다시 움직이기 전)
// → 다음 프레임(클립 끝을 넘으면 부르는 쪽이 돌린다)과 머묾 상태
export function stepTimeline(frame, dt, phase = null, speed = 1, grabbed = false) {
  // 잡은 동안은 머물지 않는다: 남은 머묾을 지우고, 빠르기가 0으로 줄어드는 사이 296을 넘어도 머묾을 시작하지 않는다
  if (grabbed) return { frame: frame + dt * ANIM_FPS * speed * changeRate(frame), phase: null }
  if (phase) {
    const t = phase.t + dt
    if (phase.kind === 'hold') {
      if (t < CUBE_HOLD) return { frame: CUBE_FRAME, phase: { kind: 'hold', t } }
      return stepTimeline(CUBE_FRAME, t - CUBE_HOLD, { kind: 'ease', t: 0 }, speed)
    }
    if (t < CUBE_TO_MOCHI) {
      const k = easeInOutCubic(t / CUBE_TO_MOCHI)
      return { frame: CUBE_FRAME + (MOCHI_FRAME - CUBE_FRAME) * k, phase: { kind: 'ease', t } }
    }
    return { frame: MOCHI_FRAME, phase: null }
  }
  const next = frame + dt * ANIM_FPS * speed * changeRate(frame)
  if (frame < CUBE_FRAME && next >= CUBE_FRAME) {
    return { frame: CUBE_FRAME, phase: { kind: 'hold', t: 0 } }
  }
  return { frame: next, phase: null }
}
