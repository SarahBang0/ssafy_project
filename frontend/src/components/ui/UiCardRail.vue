<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'

// 가로 카드 줄 (FR-BID-01.20 A6, 홈 마감 임박). 카드는 slot에 넣는다 (카드 하나 = slot 자식 하나).
// ‹ › 버튼 없이: 5초마다 한 장씩 넘어가고(마지막 다음은 처음), 줄은 x 방향 scroll-snap으로 카드 앞에서 멈춘다.
// 마우스 올림 · 키보드 초점 · 직접 움직이는 중(누름 · 손가락 · 휠 · 키)에는 멈추고, 손을 뗀 뒤 5초 지나면 다시 간다.
// 탭이 안 보일 때(document.hidden) · 움직임 줄이기에서는 자동으로 넘기지 않는다. 일시정지 버튼으로 사용자가 직접 멈출 수도 있다.
// 아래에 작은 막대(손잡이 끌기 · 트랙 누르기) + 「01 / 02」 + 일시정지 버튼. 세로 휠을 가로로 바꾸지 않는다 (wheel은 듣기만 한다).
// 줄이 초점을 받고 ←/→로 한 장씩 움직인다. 카드가 한 번에 보이는 수(visible) 이하이면 막대 · 쪽 번호 · 버튼이 없다.
const props = defineProps({
  // 줄 이름 (읽기 프로그램용)
  label: { type: String, required: true },
  // 카드 수. 바뀌면 줄 길이를 다시 잰다
  count: { type: Number, default: 0 },
})

const AUTO_MS = 5000
// 아직 못 쟀을 때(첫 그림 전) 보이는 카드 수로 치는 값 (3장 줄)
const DEFAULT_VISIBLE = 3

const trackRef = ref(null)
const barRef = ref(null)
const metrics = ref({ left: 0, client: 0, scroll: 0, step: 0 })
const manualPause = ref(false)
const reduced = ref(false)
// 손잡이를 끄는 동안은 카드 앞에서 멈추지 않고 따라 움직인다
const dragging = ref(false)

const trackEl = () => trackRef.value?.$el ?? null

const visible = computed(() => {
  const { client, step } = metrics.value
  return step > 0 && client > 0 ? Math.max(1, Math.round(client / step)) : DEFAULT_VISIBLE
})
const scrollable = computed(() => props.count > visible.value)
const maxLeft = computed(() => Math.max(metrics.value.scroll - metrics.value.client, 0))
const pages = computed(() => Math.max(1, Math.ceil(props.count / visible.value)))
// 끝까지 갔으면 마지막 쪽, 아니면 맨 왼쪽 카드 번호가 속한 쪽
const page = computed(() => {
  const { left, step } = metrics.value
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
  if (!(scroll > 0))
    return { width: `${(visible.value / Math.max(props.count, 1)) * 100}%`, left: '0%' }
  return { width: `${(client / scroll) * 100}%`, left: `${(left / scroll) * 100}%` }
})

function update() {
  const el = trackEl()
  if (!el) return
  const [first, second] = el.children
  const step = second ? second.offsetLeft - first.offsetLeft : (first?.offsetWidth ?? 0)
  metrics.value = { left: el.scrollLeft, client: el.clientWidth, scroll: el.scrollWidth, step }
}

function moveTo(left) {
  const el = trackEl()
  if (!el) return
  const target = Math.min(Math.max(left, 0), maxLeft.value)
  if (el.scrollTo) el.scrollTo({ left: target, behavior: reduced.value ? 'auto' : 'smooth' })
  else el.scrollLeft = target
}

// 한 장씩 (방향 +1 · -1)
function moveBy(direction) {
  update()
  const { left, step } = metrics.value
  if (!(step > 0)) return
  moveTo((Math.round(left / step) + direction) * step)
}

function advance() {
  update()
  const { left, step } = metrics.value
  if (!(step > 0)) return
  moveTo(left >= maxLeft.value - 1 ? 0 : (Math.round(left / step) + 1) * step)
}

// 자동 넘김: 멈출 이유가 하나도 없을 때만 5초 뒤 한 장. 이유가 바뀔 때마다 5초를 처음부터 센다 (손 뗀 뒤 5초 후 다시)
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

function onEnter() {
  hover = true
  reschedule()
}
function onLeave() {
  hover = false
  reschedule()
}
// 카드 줄(카드 · 줄 자신)에 초점이 있을 때만 멈춘다. 일시정지 버튼의 초점은 세지 않는다 (누른 뒤에도 초점이 남아 「재생」이 안 먹는 것을 막는다)
function onFocusIn(event) {
  focused = trackEl().contains(event.target)
  reschedule()
}
function onFocusOut(event) {
  focused = trackEl().contains(event.relatedTarget)
  reschedule()
}
function onPress() {
  pressing = true
  reschedule()
}
function onRelease() {
  if (!pressing) return
  pressing = false
  reschedule()
}
// 휠 · 손가락 움직임 · 키: 직접 움직이는 중이다. 5초를 다시 센다 (가로채지 않는다)
const onGesture = () => reschedule()

function onKeydown(event) {
  if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return
  event.preventDefault()
  moveBy(event.key === 'ArrowRight' ? 1 : -1)
  reschedule()
}

function togglePause() {
  manualPause.value = !manualPause.value
  reschedule()
}

// 막대: 트랙을 누르면 그 위치가 줄 가운데에 오게, 손잡이는 끌어서 옮긴다
function onBarPress(event) {
  if (event.target !== barRef.value) return
  const rect = barRef.value.getBoundingClientRect()
  const { client, scroll } = metrics.value
  if (!(rect.width > 0)) return
  moveTo(((event.clientX - rect.left) / rect.width) * scroll - client / 2)
}

let drag = null
function onThumbPress(event) {
  const rect = barRef.value.getBoundingClientRect()
  if (!(rect.width > 0)) return
  event.preventDefault()
  dragging.value = true
  drag = { x: event.clientX, left: trackEl().scrollLeft, ratio: metrics.value.scroll / rect.width }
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
}

let motionQuery = null
const onMotionChange = (event) => {
  reduced.value = event.matches
  reschedule()
}

let observer = null
onMounted(() => {
  motionQuery = window.matchMedia?.('(prefers-reduced-motion: reduce)') ?? null
  reduced.value = motionQuery?.matches ?? false
  motionQuery?.addEventListener?.('change', onMotionChange)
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
</script>

<template>
  <div
    class="ui-card-rail"
    @mouseenter="onEnter"
    @mouseleave="onLeave"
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
      @scroll.passive="update"
      @keydown="onKeydown"
    >
      <slot />
    </v-row>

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
      <span class="ui-card-rail__page ui-num" data-testid="rail-page">{{ pageText }}</span>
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
  /* 한 번에 보이는 카드 수 · 카드 사이 간격 (좁은 화면일수록 적게 · 좁게). 카드 그림자가 잘리지 않도록 줄 안쪽에 inset을 둔다 */
  --rail-visible: 3;
  --rail-gap: 48px;
  --rail-inset: 24px;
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

.ui-card-rail__track.v-row > * {
  flex: 0 0 calc((100% - (var(--rail-visible) - 1) * var(--rail-gap)) / var(--rail-visible));
  min-width: 0;
  scroll-snap-align: start;
}

.ui-card-rail__track:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: -2px;
}

.ui-card-rail__controls {
  display: flex;
  align-items: center;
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

.ui-card-rail__page {
  color: var(--sub);
  font-size: var(--fs-small);
  white-space: nowrap;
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
  color: var(--ink);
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
}
</style>
