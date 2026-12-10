<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'

// 가로 카드 줄 (FR-BID-01.20 A6, 홈 마감 임박). 카드는 slot에 넣는다 (카드 하나 = slot 자식 하나).
// ‹ › 버튼 없이: 5초마다 한 장씩 넘어가고(마지막 다음은 처음), 줄은 x 방향 scroll-snap으로 카드 앞에서 멈춘다.
// 직접 움직이는 중(누름 · 손가락 · 휠 · 키)에는 멈추고, 손을 뗀 뒤 5초 지나면 다시 간다.
// FR-BID-01.29: 마우스는 본문 폭 안에 다 보이는 카드 하나 위에 있을 때만 멈춘다(빈칸 · 위아래 여백 · 양옆 카드 · 막대 위는 아님).
// 초점은 키보드 초점(:focus-visible)일 때만 멈춘다(마우스로 누른 뒤 남은 초점은 세지 않는다).
// 넘김은 브라우저 smooth(길이 · 곡선을 브라우저가 거리로 정함)가 아니라, 바로 옮긴 뒤 카드를 450ms ease-out으로 움직여 보인다.
// 탭이 안 보일 때(document.hidden) · 움직임 줄이기에서는 자동으로 넘기지 않는다. 일시정지 버튼으로 사용자가 직접 멈출 수도 있다.
// 아래에 작은 막대(손잡이 끌기 · 트랙 누르기) + 「01 / 02」 + 일시정지 버튼. 세로 휠을 가로로 바꾸지 않는다 (wheel은 듣기만 한다).
// 줄이 초점을 받고 ←/→로 한 장씩 움직인다. 카드가 한 번에 보이는 수(visible) 이하이면 막대 · 쪽 번호 · 버튼이 없다.
// loop (FR-BID-01.27, 홈 마감 임박): 1200px 이상이고 카드가 3장보다 많으면 줄이 화면 양 끝까지 이어지고, 앞에 마지막 카드 2장 ·
// 뒤에 처음 카드 5장을 꾸밈으로 덧붙여(clone 슬롯, 누를 수 없고 읽기 프로그램에서 감춘다) 양옆 카드가 보이고 끝없이 이어진다.
// 덧붙인 카드 자리에 멈추면 같은 모양의 진짜 카드 자리로 순간 옮긴다(마지막 다음은 앞으로 한 장 넘어가 처음). 양끝은 배경으로 사라진다(마스크).
// FR-BID-01.33 3(배포 검수 10): 좌우 청록 화살표 ‹ ›(한 장씩, 다음은 마지막 다음이 처음)와 마우스 끌기를 더한다. 누른 자리에서 6px 넘게
// 움직이면 끌기로 보고 그 클릭(카드 링크)은 무시한다. 끄는 동안은 글자 선택을 끄고 커서는 grabbing, 놓으면 가까운 카드 앞에 멈춘다.
// 손가락 밀기는 브라우저 가로 스크롤 그대로. FR-BID-01.33 1(배포 검수 3): 막대 · 버튼은 가운데, 쪽수 글자는 화면에서 감추고 읽기 프로그램에만 남긴다.
const props = defineProps({
  // 줄 이름 (읽기 프로그램용)
  label: { type: String, required: true },
  // 카드 수. 바뀌면 줄 길이를 다시 잰다
  count: { type: Number, default: 0 },
  // 양옆 카드 · 끝없이 이어지기 (FR-BID-01.27). 덧붙일 카드는 clone 슬롯({ index })으로 그린다
  loop: { type: Boolean, default: false },
})

const AUTO_MS = 5000
// 아직 못 쟀을 때(첫 그림 전) 보이는 카드 수로 치는 값 (3장 줄)
const DEFAULT_VISIBLE = 3
// loop: 이 폭 이상에서만 (그 아래는 01.20 그대로: 960~1199는 가운데 3장만, 12/09 예진 지시 14-2. 960에서는 양옆 카드가 8px만 보였다). 앞에 덧붙이는 수 · 뒤에 덧붙이는 수 (보이는 3장 + 넘어가는 자리 + 양옆)
const LOOP_QUERY = '(min-width: 1200px)'
const LOOP_VISIBLE = 3
const LEAD = 2
const TAIL = LOOP_VISIBLE + LEAD
// 덧붙인 카드 자리에 멈춘 뒤 진짜 자리로 옮기기까지 (스크롤이 이만큼 조용하면 멈춘 것으로 본다)
const SETTLE_MS = 150
// 마우스 끌기로 보는 거리 (FR-BID-01.33 3번)
const PULL_PX = 6
// 한 장 넘어가는 움직임 (FR-BID-01.29 4번)
const MOVE_MS = 450
const MOVE_EASE = 'ease-out'

const trackRef = ref(null)
const barRef = ref(null)
const metrics = ref({ left: 0, client: 0, scroll: 0, step: 0, origin: 0, content: 0 })
const manualPause = ref(false)
const reduced = ref(false)
const wide = ref(false)
const looping = computed(() => props.loop && wide.value && props.count > LOOP_VISIBLE)
// 덧붙인 카드: 앞(마지막 2장) · 뒤(처음 5장). 카드 수보다 많으면 돌아가며 다시 쓴다
const leadClones = computed(() =>
  looping.value
    ? Array.from(
        { length: LEAD },
        (_, i) => (props.count - LEAD + i + props.count * LEAD) % props.count,
      )
    : [],
)
const tailClones = computed(() =>
  looping.value ? Array.from({ length: TAIL }, (_, i) => i % props.count) : [],
)
// 손잡이를 끄는 동안은 카드 앞에서 멈추지 않고 따라 움직인다
const dragging = ref(false)

const trackEl = () => trackRef.value?.$el ?? null

const visible = computed(() => {
  const { client, content, step } = metrics.value
  // loop에서는 줄이 화면 끝까지라 본문 폭(안쪽 여백을 뺀 폭)으로 센다
  const width = looping.value ? content : client
  return step > 0 && width > 0 ? Math.max(1, Math.round(width / step)) : DEFAULT_VISIBLE
})
const scrollable = computed(() => props.count > visible.value)
const maxLeft = computed(() => Math.max(metrics.value.scroll - metrics.value.client, 0))
const pages = computed(() => Math.max(1, Math.ceil(props.count / visible.value)))
// loop: 맨 왼쪽 진짜 카드 번호 (덧붙인 카드 자리면 같은 모양의 진짜 번호로)
const loopIndex = () => {
  const { left, step, origin } = metrics.value
  if (!(step > 0)) return 0
  const n = props.count
  return ((Math.round((left - origin) / step) % n) + n) % n
}
// 끝까지 갔으면 마지막 쪽, 아니면 맨 왼쪽 카드 번호가 속한 쪽
const page = computed(() => {
  const { left, step } = metrics.value
  if (looping.value) return Math.min(pages.value, Math.floor(loopIndex() / visible.value) + 1)
  if (maxLeft.value > 0 && left >= maxLeft.value - 1) return pages.value
  return Math.min(
    pages.value,
    (step > 0 ? Math.floor(Math.round(left / step) / visible.value) : 0) + 1,
  )
})
const pad = (n) => String(n).padStart(2, '0')
const pageText = computed(() => `${pad(page.value)} / ${pad(pages.value)}`)

// 손잡이: 폭 = 보이는 비율, 위치 = 지금 왼쪽 끝 비율
const thumbStyle = computed(() => {
  const { left, client, scroll } = metrics.value
  if (looping.value) {
    const share = visible.value / props.count
    return {
      width: `${share * 100}%`,
      left: `${Math.min(loopIndex() / props.count, 1 - share) * 100}%`,
    }
  }
  if (!(scroll > 0))
    return { width: `${(visible.value / Math.max(props.count, 1)) * 100}%`, left: '0%' }
  return { width: `${(client / scroll) * 100}%`, left: `${(left / scroll) * 100}%` }
})

function update() {
  const el = trackEl()
  if (!el) return
  const [first, second] = el.children
  const step = second ? second.offsetLeft - first.offsetLeft : (first?.offsetWidth ?? 0)
  // loop: 첫 진짜 카드가 덧붙인 카드 뒤에 있다 → 그 카드가 본문 왼쪽에 올 때의 scrollLeft
  const origin = looping.value ? LEAD * step : 0
  const style = looping.value ? window.getComputedStyle(el) : null
  const inset = style
    ? (parseFloat(style.paddingLeft) || 0) + (parseFloat(style.paddingRight) || 0)
    : 0
  metrics.value = {
    left: el.scrollLeft,
    client: el.clientWidth,
    scroll: el.scrollWidth,
    step,
    origin,
    content: el.clientWidth - inset,
  }
}

// loop: 덧붙인 카드 자리면 같은 모양의 진짜 카드 자리로 순간 옮긴다 (보이는 모양은 그대로)
function jumpHome() {
  const el = trackEl()
  if (!el || !looping.value) return
  update()
  const { left, step, origin } = metrics.value
  if (!(step > 0)) return
  const at = Math.round((left - origin) / step)
  if (at >= 0 && at < props.count) return
  const home = origin + loopIndex() * step + (left - origin - at * step)
  if (el.scrollTo) el.scrollTo({ left: home, behavior: 'instant' })
  else el.scrollLeft = home
  update()
}
let settle = null
function onScroll() {
  update()
  // 손으로 넘기면(휠 · 손가락) 마우스 아래 카드가 바뀐다. 넘김 움직임 중에는 끝난 뒤 다시 본다
  if (!moveTimer) recheckHover()
  if (!looping.value) return
  clearTimeout(settle)
  settle = setTimeout(() => {
    // 손잡이 · 손가락으로 끄는 중에는 옮기지 않는다 (놓을 때 다시 본다)
    if (!dragging.value && !pressing) jumpHome()
  }, SETTLE_MS)
}

// 넘김 움직임: 스크롤은 바로 옮기고, 카드(줄의 자식)를 옮기기 전 자리에서 0까지 translate로 움직인다.
// 움직이는 중에 다시 넘기면 지금 보이는 자리(남은 translate)에서 이어 간다
let moveTimer = null
function shiftOf(el) {
  const first = el.firstElementChild
  const value = first ? parseFloat(window.getComputedStyle(first).translate) : NaN
  return Number.isFinite(value) ? value : 0
}
function endMove(el = trackEl()) {
  clearTimeout(moveTimer)
  moveTimer = null
  el?.style.removeProperty('--rail-shift')
  el?.style.removeProperty('--rail-move')
  el?.style.removeProperty('scroll-snap-type')
}
// 누름 · 휠 · 손가락 · 손잡이: 움직임을 끝 자리로 바로 마친다
function finishMove() {
  if (moveTimer) endMove()
}

function moveTo(left) {
  const el = trackEl()
  if (!el) return
  const target = Math.min(Math.max(left, 0), maxLeft.value)
  const from = el.scrollLeft
  const carry = moveTimer ? shiftOf(el) : 0
  endMove(el)
  if (el.scrollTo) el.scrollTo({ left: target, behavior: 'instant' })
  else el.scrollLeft = target
  update()
  const shift = carry + (el.scrollLeft - from)
  if (reduced.value || Math.abs(shift) < 0.5) return
  // 스냅 자리는 옮긴(translate) 카드 상자를 따라가므로, 움직이는 동안 스냅을 끈다 (켜 두면 한 장 더 넘어간다)
  el.style.setProperty('scroll-snap-type', 'none')
  el.style.setProperty('--rail-move', 'none')
  el.style.setProperty('--rail-shift', `${shift}px`)
  // 시작 자리를 먼저 그리게 한 뒤 0으로 옮겨야 움직임이 생긴다
  void el.offsetWidth
  el.style.setProperty('--rail-move', `translate ${MOVE_MS}ms ${MOVE_EASE}`)
  el.style.setProperty('--rail-shift', '0px')
  moveTimer = setTimeout(() => {
    endMove(el)
    // 마우스를 그대로 둔 채 카드가 넘어와 그 아래에 왔을 수 있다
    recheckHover()
  }, MOVE_MS)
}

// 한 장씩 (방향 +1 · -1)
function moveBy(direction) {
  jumpHome()
  update()
  const { left, step } = metrics.value
  if (!(step > 0)) return
  moveTo((Math.round(left / step) + direction) * step)
}

function advance() {
  if (looping.value) {
    // 덧붙인 카드 자리에 있으면 먼저 진짜 자리로 옮긴 뒤 앞으로 한 장 (마지막 다음은 덧붙인 처음 카드 → 처음 자리)
    jumpHome()
    const { step, origin } = metrics.value
    if (step > 0) moveTo(origin + (loopIndex() + 1) * step)
    return
  }
  update()
  const { left, step } = metrics.value
  if (!(step > 0)) return
  moveTo(left >= maxLeft.value - 1 ? 0 : (Math.round(left / step) + 1) * step)
}

// 자동 넘김: 멈출 이유가 하나도 없을 때만 5초 뒤 한 장. 이유가 바뀔 때마다 5초를 처음부터 센다 (손 뗀 뒤 5초 후 다시)
// hover: 마우스가 본문 폭 안에 다 보이는 진짜 카드 위에 있다 (FR-BID-01.29 1번)
let hover = false
let focused = false
let pressing = false
let timer = null
const canRun = () =>
  scrollable.value &&
  !manualPause.value &&
  !reduced.value &&
  !hover &&
  !focused &&
  !pressing &&
  !document.hidden

function reschedule() {
  clearTimeout(timer)
  timer = null
  if (!canRun()) return
  timer = setTimeout(() => {
    if (canRun()) advance()
    reschedule()
  }, AUTO_MS)
}

// 이 자리(화면 좌표)에 본문 폭 안에 다 보이는 진짜 카드가 있는가. 덧붙인 꾸밈 카드(inert) · 걸친 카드 · 빈칸은 아니다
function cardAt(x, y) {
  const el = trackEl()
  if (!el) return false
  const box = el.getBoundingClientRect()
  const style = window.getComputedStyle(el)
  const inLeft = box.left + (parseFloat(style.paddingLeft) || 0)
  const inRight = box.right - (parseFloat(style.paddingRight) || 0)
  for (const card of el.children) {
    if (card.hasAttribute('inert')) continue
    const r = card.getBoundingClientRect()
    if (x < r.left || x > r.right || y < r.top || y > r.bottom) continue
    return r.left >= inLeft - 1 && r.right <= inRight + 1
  }
  return false
}
// 마지막 마우스 자리 (줄 밖으로 나가면 없음). 넘김 뒤 그 자리에 카드가 왔는지 다시 볼 때 쓴다
let pointer = null
function setHover(next) {
  if (next === hover) return
  hover = next
  reschedule()
}
function recheckHover() {
  if (pointer) setHover(cardAt(pointer.x, pointer.y))
}
function onPointerMove(event) {
  if (event.pointerType === 'touch') return
  pointer = { x: event.clientX, y: event.clientY }
  setHover(cardAt(pointer.x, pointer.y))
}
function onPointerLeave() {
  pointer = null
  setHover(false)
}
// 키보드 초점인가 (:focus-visible). 모르는 브라우저면 초점으로 본다
function keyboardFocus(el) {
  try {
    return el.matches(':focus-visible')
  } catch {
    return true
  }
}
// 카드 줄(카드 · 줄 자신)에 키보드 초점이 있을 때만 멈춘다. 일시정지 버튼의 초점은 세지 않는다 (누른 뒤에도 초점이 남아 「재생」이 안 먹는 것을 막는다)
function onFocusIn(event) {
  focused = trackEl().contains(event.target) && keyboardFocus(event.target)
  reschedule()
}
function onFocusOut(event) {
  focused = trackEl().contains(event.relatedTarget) && keyboardFocus(event.relatedTarget)
  reschedule()
}
function onPress(event) {
  finishMove()
  swallowClick = false
  startPull(event)
  pressing = true
  reschedule()
}
function onRelease() {
  endPull()
  if (!pressing) return
  pressing = false
  reschedule()
  onScroll()
}
// 휠 · 손가락 움직임 · 키: 직접 움직이는 중이다. 5초를 다시 센다 (가로채지 않는다)
const onGesture = () => {
  finishMove()
  reschedule()
}

function onKeydown(event) {
  if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return
  event.preventDefault()
  // 마우스로 누른 초점이 남은 채 ←/→를 누르면 그때부터 키보드 초점이다 (FR-BID-01.29 2번)
  focused = true
  moveBy(event.key === 'ArrowRight' ? 1 : -1)
  reschedule()
}

// 화살표 (FR-BID-01.33 3번): 다음은 자동 넘김과 같고(마지막 다음은 처음), 이전은 한 장 앞(1200 미만 처음에서는 맨 끝)
function goNext() {
  advance()
  reschedule()
}
function goPrev() {
  if (!looping.value) {
    update()
    if (metrics.value.left <= 1) {
      moveTo(maxLeft.value)
      reschedule()
      return
    }
  }
  moveBy(-1)
  reschedule()
}

// 마우스 끌기 (FR-BID-01.33 3번). 줄 안을 마우스 왼쪽 단추로 누르면 시작하고, 6px 넘게 움직이면 그때부터 줄을 따라 옮긴다
let pull = null
// 끈 뒤 놓은 자리에서 오는 클릭을 한 번 무시한다 (다음 누름에서 지운다)
let swallowClick = false
const pulling = ref(false)
function startPull(event) {
  if (event.pointerType !== 'mouse' || event.button !== 0) return
  if (!trackEl()?.contains(event.target)) return
  pull = { x: event.clientX, left: trackEl().scrollLeft, moved: false }
  window.addEventListener('pointermove', onPullMove)
}
function onPullMove(event) {
  if (!pull) return
  const dx = event.clientX - pull.x
  if (!pull.moved) {
    if (Math.abs(dx) <= PULL_PX) return
    pull.moved = true
    pulling.value = true
    dragging.value = true
  }
  trackEl().scrollLeft = pull.left - dx
}
function endPull() {
  if (!pull) return
  window.removeEventListener('pointermove', onPullMove)
  const moved = pull.moved
  pull = null
  if (!moved) return
  swallowClick = true
  // 놓은 자리의 클릭은 놓기(pointerup)와 같은 차례에 온다. 그 뒤에도 남아 있으면(카드 밖에서 놓음) 지운다
  setTimeout(() => {
    swallowClick = false
  }, 0)
  pulling.value = false
  dragging.value = false
  update()
  const { left, step } = metrics.value
  if (step > 0) moveTo(Math.round(left / step) * step)
}
function onTrackClick(event) {
  if (!swallowClick) return
  swallowClick = false
  event.preventDefault()
  event.stopPropagation()
}

function togglePause() {
  manualPause.value = !manualPause.value
  reschedule()
}

// 막대: 트랙을 누르면 그 위치가 줄 가운데에 오게, 손잡이는 끌어서 옮긴다
function onBarPress(event) {
  if (event.target !== barRef.value) return
  const rect = barRef.value.getBoundingClientRect()
  const { client, scroll, step, origin } = metrics.value
  if (!(rect.width > 0)) return
  const ratio = (event.clientX - rect.left) / rect.width
  if (looping.value) {
    const index = Math.min(props.count - 1, Math.max(0, Math.floor(ratio * props.count)))
    moveTo(origin + index * step)
    return
  }
  moveTo(ratio * scroll - client / 2)
}

let drag = null
function onThumbPress(event) {
  const rect = barRef.value.getBoundingClientRect()
  if (!(rect.width > 0)) return
  event.preventDefault()
  finishMove()
  dragging.value = true
  const span = looping.value ? props.count * metrics.value.step : metrics.value.scroll
  drag = { x: event.clientX, left: trackEl().scrollLeft, ratio: span / rect.width }
  event.target.setPointerCapture?.(event.pointerId)
}
function onThumbMove(event) {
  if (!drag) return
  trackEl().scrollLeft = drag.left + (event.clientX - drag.x) * drag.ratio
}
function onThumbRelease() {
  if (!drag) return
  drag = null
  dragging.value = false
  onScroll()
}

let motionQuery = null
const onMotionChange = (event) => {
  reduced.value = event.matches
  reschedule()
}
let wideQuery = null
const onWideChange = (event) => {
  wide.value = event.matches
}

let observer = null
onMounted(() => {
  motionQuery = window.matchMedia?.('(prefers-reduced-motion: reduce)') ?? null
  reduced.value = motionQuery?.matches ?? false
  motionQuery?.addEventListener?.('change', onMotionChange)
  if (props.loop) {
    wideQuery = window.matchMedia?.(LOOP_QUERY) ?? null
    wide.value = wideQuery?.matches ?? false
    wideQuery?.addEventListener?.('change', onWideChange)
  }
  update()
  observer = new ResizeObserver(update)
  observer.observe(trackEl())
  window.addEventListener('pointerup', onRelease)
  window.addEventListener('pointercancel', onRelease)
  document.addEventListener('visibilitychange', reschedule)
  reschedule()
})

onBeforeUnmount(() => {
  clearTimeout(timer)
  clearTimeout(settle)
  clearTimeout(moveTimer)
  window.removeEventListener('pointermove', onPullMove)
  wideQuery?.removeEventListener?.('change', onWideChange)
  observer?.disconnect()
  motionQuery?.removeEventListener?.('change', onMotionChange)
  window.removeEventListener('pointerup', onRelease)
  window.removeEventListener('pointercancel', onRelease)
  document.removeEventListener('visibilitychange', reschedule)
})

// 카드가 늘거나 줄면 다시 재고, 넘길 수 있게 됐는지에 따라 자동 넘김을 켜고 끈다
watch(
  () => props.count,
  async () => {
    await nextTick()
    update()
    reschedule()
  },
)
watch(scrollable, reschedule)

// loop가 켜지면(덧붙인 카드가 생기면) 첫 진짜 카드가 본문 왼쪽에 오게 놓는다. 꺼지면 처음으로
watch(
  looping,
  async (on) => {
    await nextTick()
    const el = trackEl()
    if (!el) return
    update()
    const left = on ? metrics.value.origin : 0
    if (el.scrollTo) el.scrollTo({ left, behavior: 'instant' })
    else el.scrollLeft = left
    update()
  },
  { flush: 'post' },
)
</script>

<template>
  <div
    class="ui-card-rail"
    :class="{ 'ui-card-rail--loop': looping, 'ui-card-rail--pulling': pulling }"
    @pointermove="onPointerMove"
    @pointerleave="onPointerLeave"
    @focusin="onFocusIn"
    @focusout="onFocusOut"
    @pointerdown="onPress"
    @wheel.passive="onGesture"
    @touchmove.passive="onGesture"
  >
    <v-row
      ref="trackRef"
      justify="center"
      no-gutters
      tabindex="0"
      role="group"
      :aria-label="label"
      class="ui-card-rail__track"
      :class="{ 'ui-card-rail__track--free': dragging }"
      @scroll.passive="onScroll"
      @keydown="onKeydown"
      @click.capture="onTrackClick"
      @dragstart.prevent
    >
      <div
        v-for="(index, i) in leadClones"
        :key="`lead-${i}`"
        class="ui-card-rail__clone"
        aria-hidden="true"
        inert
        data-testid="rail-clone"
      >
        <slot name="clone" :index="index" />
      </div>
      <slot />
      <div
        v-for="(index, i) in tailClones"
        :key="`tail-${i}`"
        class="ui-card-rail__clone"
        aria-hidden="true"
        inert
        data-testid="rail-clone"
      >
        <slot name="clone" :index="index" />
      </div>
    </v-row>

    <!-- FR-BID-01.33 3번: 좌우 화살표 (카드 줄 가운데 높이, 본문 양 끝) -->
    <template v-if="scrollable">
      <button
        type="button"
        class="ui-card-rail__arrow ui-card-rail__arrow--prev"
        aria-label="이전 카드"
        data-testid="rail-prev"
        @click="goPrev"
      >
        <v-icon icon="mdi-chevron-left" size="28" aria-hidden="true" />
      </button>
      <button
        type="button"
        class="ui-card-rail__arrow ui-card-rail__arrow--next"
        aria-label="다음 카드"
        data-testid="rail-next"
        @click="goNext"
      >
        <v-icon icon="mdi-chevron-right" size="28" aria-hidden="true" />
      </button>
    </template>

    <div v-if="scrollable" class="ui-card-rail__controls" data-testid="rail-controls">
      <div
        ref="barRef"
        class="ui-card-rail__bar"
        aria-hidden="true"
        data-testid="rail-bar"
        @pointerdown="onBarPress"
      >
        <span
          class="ui-card-rail__thumb"
          :style="thumbStyle"
          @pointerdown="onThumbPress"
          @pointermove="onThumbMove"
          @pointerup="onThumbRelease"
          @pointercancel="onThumbRelease"
        />
      </div>
      <span class="ui-card-rail__page d-sr-only" data-testid="rail-page">{{ pageText }}</span>
      <button
        type="button"
        class="ui-card-rail__pause"
        :aria-label="manualPause ? '자동 넘김 재생' : '자동 넘김 멈춤'"
        @click="togglePause"
      >
        <v-icon :icon="manualPause ? 'mdi-play' : 'mdi-pause'" size="16" aria-hidden="true" />
      </button>
    </div>
  </div>
</template>

<style>
/* 스타일은 slot으로 들어오는 카드 자식에도 닿아야 해서 scoped가 아니다 */
.ui-card-rail {
  position: relative;
  /* 한 번에 보이는 카드 수 · 카드 사이 간격 (좁은 화면일수록 적게 · 좁게). 카드 그림자가 잘리지 않도록 줄 안쪽에 inset을 둔다 */
  --rail-visible: 3;
  --rail-gap: 48px;
  --rail-inset: 24px;
  /* 아래 막대 줄 높이(위 여백 40 + 버튼 20): 화살표를 카드 높이 가운데에 둘 때 뺀다 */
  --rail-controls-h: 60px;
  min-width: 0;
}

.ui-card-rail__track.v-row {
  position: relative;
  flex-wrap: nowrap;
  gap: var(--rail-gap);
  /* 왼쪽 끝이 잘리지 않게 safe: 카드가 넘칠 때는 맨 앞부터 시작한다 (1~2장일 때만 가운데) */
  justify-content: safe center !important;
  margin-inline: calc(-1 * var(--rail-inset));
  padding: 8px var(--rail-inset) 40px;
  margin-top: -8px;
  margin-bottom: -40px;
  overflow-x: auto;
  overscroll-behavior-x: contain;
  scroll-snap-type: x mandatory;
  scroll-padding-inline: var(--rail-inset);
  /* 기본 가로 스크롤 막대는 숨기고 아래 작은 막대를 쓴다 */
  scrollbar-width: none;
}

.ui-card-rail__track.v-row::-webkit-scrollbar {
  display: none;
}

.ui-card-rail__track--free.v-row {
  scroll-snap-type: none;
}

/* FR-BID-01.33 3번: 마우스로 끌 수 있는 줄. 끄는 동안은 글자 선택을 끄고 어디서든 grabbing */
.ui-card-rail__track.v-row {
  cursor: grab;
}

.ui-card-rail--pulling,
.ui-card-rail--pulling * {
  cursor: grabbing !important;
  user-select: none;
}

/* 좌우 화살표: 흰 동그라미 · 청록 화살표, 카드 높이 가운데(줄 아래 여백 40px을 뺀 자리) · 본문 양 끝에 반쯤 걸친다 */
.ui-card-rail__arrow {
  position: absolute;
  top: calc((100% - var(--rail-controls-h)) / 2);
  z-index: 2;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  padding: 0;
  border: 0;
  border-radius: 50%;
  background: var(--white);
  box-shadow: var(--shadow-card);
  color: var(--accent-strong);
  cursor: pointer;
  translate: 0 -50%;
}

.ui-card-rail__arrow--prev {
  left: -24px;
}

.ui-card-rail__arrow--next {
  right: -24px;
}

.ui-card-rail__arrow:hover {
  background: var(--teal-50);
}

.ui-card-rail__arrow:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
}

.ui-card-rail__track.v-row > * {
  flex: 0 0 calc((100% - (var(--rail-visible) - 1) * var(--rail-gap)) / var(--rail-visible));
  min-width: 0;
  scroll-snap-align: start;
  /* 넘김 움직임 (FR-BID-01.29 4번): 줄이 --rail-shift · --rail-move를 넘기는 동안만 준다 */
  translate: var(--rail-shift, none);
  transition: var(--rail-move, none);
}

/* loop: 줄이 화면 양 끝까지. 본문 폭은 카드 줄 상자 폭(100cqw)이다: scroll-padding의 %는 스크롤 칸(화면 폭) 기준이라
   %를 쓰지 않고 컨테이너 단위로 맞춘다. 카드 폭은 그대로 본문 폭의 3분의 1 */
.ui-card-rail--loop {
  container-type: inline-size;
}

.ui-card-rail--loop .ui-card-rail__track.v-row {
  justify-content: flex-start !important;
  --rail-side: calc(50vw - 50cqw);
  --rail-fade: calc(var(--rail-side) + var(--rail-gap));

  margin-inline: calc(-1 * var(--rail-side));
  padding-inline: var(--rail-side);
  scroll-padding-inline: var(--rail-side);
  /* 양쪽 끝: 화면 끝에서 본문 안쪽 간격만큼 카드가 배경으로 서서히 사라진다 (시안 377:10708 · 01.17 1번의
     「배경색 → 45% 지점 85% → 투명」 덮개와 같은 비율을 마스크로: 덮개를 쓰면 구역 배경 번짐 위에 네모가 비치고
     카드 안 하트처럼 위에 놓인 것이 덮이지 않는다). 줄 상자에 붙어 있어 넘겨도 그 자리다 */
  mask-image: linear-gradient(
    to right,
    transparent,
    rgb(0 0 0 / 0.15) calc(var(--rail-fade) * 0.45),
    #000 var(--rail-fade),
    #000 calc(100% - var(--rail-fade)),
    rgb(0 0 0 / 0.15) calc(100% - var(--rail-fade) * 0.45),
    transparent
  );
}

/* 덧붙인 카드 안의 카드도 줄 높이를 채운다 (한 줄 카드 높이는 모두 같다) */
.ui-card-rail__clone > * {
  height: 100%;
}

.ui-card-rail__track:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: -2px;
}

.ui-card-rail__controls {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 16px;
  margin-top: 40px;
}

/* 트랙 120 × 4 모서리 2 연회색, 손잡이는 청록. 누르기 쉽게 위아래로 보이지 않는 8px씩 더 눌린다 */
.ui-card-rail__bar {
  position: relative;
  flex: none;
  width: 120px;
  height: 4px;
  border-radius: 2px;
  background: var(--line);
  cursor: pointer;
}

.ui-card-rail__bar::before {
  content: '';
  position: absolute;
  inset: -8px 0;
}

.ui-card-rail__thumb {
  position: absolute;
  top: 0;
  bottom: 0;
  min-width: 12px;
  border-radius: 2px;
  background: var(--accent-strong);
  cursor: grab;
  touch-action: none;
}

.ui-card-rail__thumb::before {
  content: '';
  position: absolute;
  inset: -8px 0;
}

.ui-card-rail__pause {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  padding: 0;
  border: 0;
  border-radius: var(--radius-sm);
  background: none;
  /* FR-BID-01.33 1번: 짙은 글자색 → 연한 회색 (흰 바탕 대비 3.4:1, 그림 요소 3:1 이상) */
  color: var(--mute);
  cursor: pointer;
}

.ui-card-rail__pause::before {
  content: '';
  position: absolute;
  inset: -6px;
}

.ui-card-rail__pause:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
}

@media (max-width: 1439.98px) {
  .ui-card-rail {
    --rail-gap: 32px;
  }
}

/* 960 미만: 두 장(600 이상) · 한 장씩 */
@media (max-width: 959.98px) {
  .ui-card-rail {
    --rail-visible: 2;
    --rail-gap: 16px;
    --rail-inset: 16px;
  }
}

@media (max-width: 599.98px) {
  .ui-card-rail {
    --rail-visible: 1;
  }

  /* 한 장 화면: 화살표를 작게, 화면 끝 쪽으로 붙여 카드 안쪽 여백(20px)에만 걸친다 (글자를 가리지 않게) */
  .ui-card-rail__arrow {
    width: 32px;
    height: 32px;
  }

  .ui-card-rail__arrow .v-icon {
    font-size: 22px;
  }

  .ui-card-rail__arrow--prev {
    left: -14px;
  }

  .ui-card-rail__arrow--next {
    right: -14px;
  }
}
</style>
