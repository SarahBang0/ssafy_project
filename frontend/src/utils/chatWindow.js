// FR-AI-01.21 챗봇 창의 자리 · 크기 계산. 자리는 창의 오른쪽 아래 모서리(corner, 뷰포트 왼쪽 위 기준)로 든다.
// 크기를 바꿔도 그 모서리는 움직이지 않는다. viewport · box는 { width, height }, header는 헤더 높이(px)다.
export const CHAT_MIN = 560
export const CHAT_MAX = 672
export const CHAT_STEP = 16
export const CHAT_GAP = 24
// 카드 가운데로 열 때 왼쪽 글 · 버튼과 띄울 거리
export const CHAT_CLEAR = 16
// 창 높이의 위아래 여백 합 (ChatPanel의 calc(100dvh - 120px)와 같은 값)
export const CHAT_HEIGHT_ROOM = 120

// 창 윗변의 한계. 낮은 화면에서는 헤더는 가리지 않으면서 672까지 키울 수 있게 위 여백을 줄인다
export function chatSafeTop(viewport, header) {
  const tallest = Math.min(CHAT_MAX, viewport.height - CHAT_HEIGHT_ROOM)
  return Math.min(header + CHAT_GAP, viewport.height - CHAT_GAP - tallest)
}

// 하한이 상한보다 크면(화면이 아주 작으면) 상한이 이긴다
const clamp = (value, low, high) => Math.round(Math.min(Math.max(value, low), high))

export function keepInside(corner, box, viewport, header) {
  return {
    x: clamp(corner.x, CHAT_GAP + box.width, viewport.width - CHAT_GAP),
    y: clamp(corner.y, chatSafeTop(viewport, header) + box.height, viewport.height - CHAT_GAP),
  }
}

// 창의 가운데를 anchor에 맞춘다. anchor.left(왼쪽 글 · 버튼의 오른쪽 끝)가 있으면 16px 떨어지게 오른쪽으로 옮기고,
// 그러면 화면 안쪽 24px을 넘을 때는(자리가 모자라면) 옮기지 않는다
export function centeredCorner(anchor, box, viewport, header) {
  const corner = { x: anchor.x + box.width / 2, y: anchor.y + box.height / 2 }
  const inside = keepInside(corner, box, viewport, header)
  const clear = Math.ceil((anchor.left ?? -Infinity) + CHAT_CLEAR + box.width)
  if (clear > inside.x && clear <= viewport.width - CHAT_GAP) inside.x = clear
  return inside
}

// 560~672. 화면에 들어가는 크기(fit)가 우선이다
export function clampSize(value, fit) {
  const max = Math.min(CHAT_MAX, fit)
  return clamp(value, Math.min(CHAT_MIN, max), max)
}
