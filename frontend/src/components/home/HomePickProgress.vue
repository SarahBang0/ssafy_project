<script setup>
import { computed, ref } from 'vue'

// 홈 추천 공고 카드 아래 작은 막대 + 「01 / 03」 + 일시정지 버튼 (FR-BID-01.21 수용 기준 4).
// 이 화면 안에서만 쓴다. 막대(트랙)를 누르면 그 카드로, 손잡이를 끌어도 옮겨 간다.
// FR-BID-01.37 L2: 모양은 홈 마감 임박 막대(UiCardRail)와 같게 한다. 가운데 정렬, 트랙 --line · 손잡이 --accent-strong,
//   「01 / 03」 글자는 화면에서 빼고 읽기 프로그램에만 남긴다(마감 임박과 같다). 정지 버튼은 연한 회색(--mute) 16px.
const props = defineProps({
  count: { type: Number, required: true },
  // 앞 카드 번호 (0부터)
  index: { type: Number, required: true },
  // 자동 넘김을 멈춘 상태(사용자가 누름)
  paused: { type: Boolean, default: false },
})
const emit = defineEmits(['select', 'toggle'])

const track = ref(null)
let dragging = false

const label = computed(
  () => `${String(props.index + 1).padStart(2, '0')} / ${String(props.count).padStart(2, '0')}`,
)
const thumbStyle = computed(() => ({
  width: `${100 / props.count}%`,
  left: `${(props.index * 100) / props.count}%`,
}))

function selectAt(clientX) {
  const rect = track.value?.getBoundingClientRect()
  if (!rect || !rect.width) return
  const ratio = (clientX - rect.left) / rect.width
  const next = Math.min(props.count - 1, Math.max(0, Math.floor(ratio * props.count)))
  if (next !== props.index) emit('select', next)
}

function onDown(event) {
  dragging = true
  track.value?.setPointerCapture?.(event.pointerId)
  selectAt(event.clientX)
}

function onMove(event) {
  if (dragging) selectAt(event.clientX)
}

function onUp() {
  dragging = false
}

function onKey(event) {
  const step = { ArrowLeft: -1, ArrowDown: -1, ArrowRight: 1, ArrowUp: 1 }[event.key]
  if (!step) return
  event.preventDefault()
  emit('select', Math.min(props.count - 1, Math.max(0, props.index + step)))
}
</script>

<template>
  <div class="pick-progress" data-testid="home-pick-progress">
    <div
      ref="track"
      class="pick-progress__track"
      role="slider"
      tabindex="0"
      aria-label="추천 공고 위치"
      aria-valuemin="1"
      :aria-valuemax="count"
      :aria-valuenow="index + 1"
      @pointerdown="onDown"
      @pointermove="onMove"
      @pointerup="onUp"
      @pointercancel="onUp"
      @keydown="onKey"
    >
      <span class="pick-progress__thumb" :style="thumbStyle" />
    </div>
    <span class="pick-progress__label d-sr-only" data-testid="home-pick-count">{{ label }}</span>
    <button
      type="button"
      class="pick-progress__toggle"
      :aria-label="paused ? '자동 넘김 재생' : '자동 넘김 멈춤'"
      data-testid="home-pick-toggle"
      @click="emit('toggle')"
    >
      <v-icon :icon="paused ? 'mdi-play' : 'mdi-pause'" size="16" aria-hidden="true" />
    </button>
  </div>
</template>

<style scoped>
.pick-progress {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 16px;
  margin-top: 20px;
}

/* 누르기 쉽게 보이는 막대(4px)보다 세로로 넓은 영역이 눌린다 */
.pick-progress__track {
  position: relative;
  flex: none;
  width: 120px;
  height: 4px;
  border-radius: 2px;
  background: var(--line);
  cursor: pointer;
  touch-action: none;
}

.pick-progress__track::before {
  position: absolute;
  inset: -10px 0;
  content: '';
}

.pick-progress__track:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 4px;
}

.pick-progress__thumb {
  position: absolute;
  top: 0;
  height: 100%;
  border-radius: 2px;
  background: var(--accent-strong);
  transition: left 300ms ease;
}

.pick-progress__toggle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  position: relative;
  width: 20px;
  height: 20px;
  border-radius: var(--radius-sm);
  color: var(--mute);
}

/* 누르기 쉽게 보이는 버튼(20px)보다 6px씩 넓게 눌린다 (마감 임박과 같다) */
.pick-progress__toggle::before {
  position: absolute;
  inset: -6px;
  content: '';
}

.pick-progress__toggle:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
}

@media (prefers-reduced-motion: reduce) {
  .pick-progress__thumb {
    transition: none;
  }
}
</style>
