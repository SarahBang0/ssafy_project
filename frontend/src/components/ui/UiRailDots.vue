<script setup>
import { computed, ref, useId } from 'vue'

// FR-BID-01.45: 홈 캐러셀 표시 공통 부품 (히어로 카드 아래 · 마감 임박 아래). 가는 선 위에 청록 원이 놓이고,
// 원은 칸이 바뀌면 선을 따라 0.3초 동안 미끄러진다. 원 안 아이콘은 넘어가는 중이면 멈춤(⏸), 멈췄으면 재생(▶).
// 원은 버튼(자동 넘김 멈춤 · 재생), 선은 role="slider"(←→ 한 칸 · Home/End 처음/끝 · 누른 자리의 가장 가까운 칸).
// FR-BID-01.50: 선 위에서 누른 채 좌우로 끌면(6px 넘게) 원이 포인터를 따라가고(칸 사이도 연속, 움직임 효과 없음) 지나는 칸마다 select를
// 바로 알린다. 놓으면 가장 가까운 칸 자리로 붙는다. 끌기 시작 · 끝은 drag-start · drag-end로 알려 부모가 자동 넘김을 잠시 멈추게 한다.
// FR-BID-01.54: 원(재생/멈춤 버튼)을 잡고 4px 넘게 끌어도 선 끌기와 똑같이 움직인다. 4px 안이면 지금처럼 누르기(toggle)이고,
// 끌고 놓은 뒤 이어서 오는 click은 toggle을 내지 않는다.
// 원 모양은 그대로 두고 선과 닿는 이음새만 작은 곡선(필렛)으로 이은 한 덩어리를 SVG 경로 하나로 그린다(시안 D-2).
// 경로 · 그라데이션 · 그림자는 원 중심을 0으로 둔 좌표라, 원 덩어리를 옮길 때는 g 하나만 옮기면 모두 함께 간다.
const props = defineProps({
  // 칸 수
  count: { type: Number, required: true },
  // 지금 칸 번호 (0부터)
  index: { type: Number, required: true },
  // 자동 넘김을 멈춘 상태
  paused: { type: Boolean, default: false },
  // 선 폭 (px)
  width: { type: Number, default: 150 },
  // 낭독기 이름 (같은 화면에 막대가 둘이라 부모가 구별해 준다)
  label: { type: String, default: '카드 위치' },
})
const emit = defineEmits(['select', 'toggle', 'drag-start', 'drag-end'])

// 원 반지름 · 선 높이 · 원이 잘리지 않게 양 끝에 두는 여백
const RADIUS = 11
const HEIGHT = 30
const MARGIN = RADIUS + 2

// 누른 자리에서 이만큼(px) 넘게 움직이면 누르기가 아니라 끌기다 (선 6 · 원 4: 원은 잡고 끄는 일이 많아 더 일찍 끌기로 본다)
const DRAG_PX = 6
const KNOB_DRAG_PX = 4

// 같은 화면에 부품이 둘이라 그라데이션 · 그림자 id를 따로 준다
const uid = `rail-dots-${useId()}`

const step = computed(() => (props.count > 1 ? (props.width - 2 * MARGIN) / (props.count - 1) : 0))
// 원 중심 x (칸이 하나면 가운데)
const centerOf = (i) => (props.count > 1 ? MARGIN + i * step.value : props.width / 2)
// 끄는 중 포인터의 선 안 x (원 중심). 끄는 중이 아니면 null
const dragX = ref(null)
const dragging = computed(() => dragX.value !== null)
const cx = computed(() =>
  dragging.value ? dragX.value : centerOf(Math.min(Math.max(props.index, 0), props.count - 1)),
)
const knobStyle = computed(() => ({ transform: `translateX(${cx.value - RADIUS}px)` }))
const groupStyle = computed(() => ({ transform: `translate(${cx.value}px, ${HEIGHT / 2}px)` }))
const valueText = computed(() => `${props.index + 1} / ${props.count}`)

function select(next) {
  const target = Math.min(Math.max(next, 0), props.count - 1)
  if (target !== props.index) emit('select', target)
}

// 선 안 x에서 가장 가까운 칸
const nearest = (x) => Math.round((x - MARGIN) / step.value)
// 선 기준 x. 원을 잡고 끌 때도 선 자리로 계산한다
const lineEl = ref(null)
const lineX = (event) => event.clientX - lineEl.value.getBoundingClientRect().left

// 누른 자리에서 가장 가까운 칸
let swallowClick = false
function onLineClick(event) {
  // 끌고 놓은 뒤 이어서 오는 click은 칸을 또 옮기지 않는다
  if (swallowClick) {
    swallowClick = false
    return
  }
  if (!(props.count > 1)) return
  select(nearest(lineX(event)))
}

// 끌기: 누름 → (문턱 넘게) 이동 → 놓음. 문턱 안이면 끌기를 시작하지 않고 click(누르기)에 맡긴다
let pointerId = null
let startX = 0
let lastSlot = 0
let moved = false
let threshold = DRAG_PX
let fromKnob = false
// 원을 끌고 놓은 뒤 이어서 오는 click은 toggle이 아니다
let swallowToggle = false

function startDrag(event, px, knob) {
  if (!(props.count > 1) || (event.pointerType === 'mouse' && event.button !== 0)) return
  swallowClick = false
  swallowToggle = false
  pointerId = event.pointerId
  startX = event.clientX
  moved = false
  threshold = px
  fromKnob = knob
  lastSlot = props.index
  event.currentTarget.setPointerCapture?.(event.pointerId)
}
const onPointerDown = (event) => startDrag(event, DRAG_PX, false)
const onKnobPointerDown = (event) => startDrag(event, KNOB_DRAG_PX, true)

function onPointerMove(event) {
  if (pointerId === null || event.pointerId !== pointerId) return
  if (!moved) {
    if (Math.abs(event.clientX - startX) < threshold) return
    moved = true
    emit('drag-start')
  }
  const x = lineX(event)
  dragX.value = Math.min(Math.max(x, MARGIN), props.width - MARGIN)
  const slot = Math.min(Math.max(nearest(x), 0), props.count - 1)
  if (slot !== lastSlot) {
    lastSlot = slot
    emit('select', slot)
  }
}

function onPointerEnd(event) {
  if (pointerId === null || event.pointerId !== pointerId) return
  pointerId = null
  if (!moved) return
  moved = false
  if (fromKnob) {
    swallowToggle = true
    // 터치처럼 click이 뒤따르지 않으면 다음 키보드 누르기를 막지 않게 곧 푼다
    setTimeout(() => {
      swallowToggle = false
    })
  } else swallowClick = true
  dragX.value = null
  emit('drag-end')
}

function onKnobClick() {
  if (swallowToggle) {
    swallowToggle = false
    return
  }
  emit('toggle')
}

function onKeydown(event) {
  const target = {
    ArrowLeft: props.index - 1,
    ArrowRight: props.index + 1,
    Home: 0,
    End: props.count - 1,
  }[event.key]
  if (target === undefined) return
  event.preventDefault()
  select(target)
}
</script>

<template>
  <div
    class="ui-rail-dots"
    :class="{ 'ui-rail-dots--dragging': dragging }"
    :style="{ width: `${width}px` }"
    data-testid="rail-dots"
  >
    <div
      ref="lineEl"
      class="ui-rail-dots__line"
      role="slider"
      tabindex="0"
      :aria-label="label"
      aria-valuemin="1"
      :aria-valuemax="count"
      :aria-valuenow="index + 1"
      :aria-valuetext="valueText"
      @click="onLineClick"
      @keydown="onKeydown"
      @pointerdown="onPointerDown"
      @pointermove="onPointerMove"
      @pointerup="onPointerEnd"
      @pointercancel="onPointerEnd"
    >
      <svg
        class="ui-rail-dots__svg"
        :width="width"
        :height="HEIGHT"
        :viewBox="`0 0 ${width} ${HEIGHT}`"
        fill="none"
        aria-hidden="true"
      >
        <defs>
          <!-- 원 중심 ±15 청록 → ±34 회색으로 스며든다. 바탕 선은 따로 있어 바깥은 투명이다 -->
          <linearGradient :id="`${uid}-paint`" gradientUnits="userSpaceOnUse" x1="-40" x2="40">
            <stop offset="0.075" stop-color="#9fb3b8" stop-opacity="0" />
            <stop offset="0.3125" style="stop-color: var(--accent)" />
            <stop offset="0.6875" style="stop-color: var(--accent)" />
            <stop offset="0.925" stop-color="#9fb3b8" stop-opacity="0" />
          </linearGradient>
          <filter
            :id="`${uid}-shadow`"
            x="-46"
            y="-15"
            width="92"
            height="34"
            filterUnits="userSpaceOnUse"
            color-interpolation-filters="sRGB"
          >
            <feDropShadow
              dx="0"
              dy="2"
              stdDeviation="3"
              flood-color="#0e8a9c"
              flood-opacity="0.25"
            />
          </filter>
        </defs>
        <!-- 바탕 선: 전체 폭, 회색 -->
        <rect
          class="ui-rail-dots__track"
          x="0"
          :y="HEIGHT / 2 - 1"
          :width="width"
          height="2"
          fill="#9fb3b8"
          fill-opacity="0.6"
        />
        <!-- 원 + 양쪽 필렛 + 청록 그라데이션 (함께 움직인다) -->
        <g class="ui-rail-dots__shape" :style="groupStyle" :filter="`url(#${uid}-shadow)`">
          <path
            d="M -40 -1H -16C -13.667 -1 -11.78 -1.92 -10.34 -3.76C -9.569 -5.884 -8.163 -7.718 -6.313 -9.015C -4.463 -10.312 -2.259 -11.007 0 -11.007C 2.259 -11.007 4.463 -10.312 6.313 -9.015C 8.163 -7.718 9.569 -5.884 10.34 -3.76C 11.78 -1.92 13.667 -1 16 -1H 40V 1H 16C 13.667 1 11.78 1.92 10.34 3.76C 9.569 5.884 8.163 7.718 6.313 9.015C 4.463 10.311 2.259 11.007 0 11.007C -2.259 11.007 -4.463 10.311 -6.313 9.015C -8.163 7.718 -9.569 5.884 -10.34 3.76C -11.78 1.92 -13.667 1 -16 1H -40V -1Z"
            :fill="`url(#${uid}-paint)`"
          />
        </g>
      </svg>
    </div>
    <button
      type="button"
      class="ui-rail-dots__knob"
      :style="knobStyle"
      :aria-label="paused ? '자동 넘김 재생' : '자동 넘김 멈춤'"
      @click="onKnobClick"
      @pointerdown="onKnobPointerDown"
      @pointermove="onPointerMove"
      @pointerup="onPointerEnd"
      @pointercancel="onPointerEnd"
    >
      <svg
        v-if="paused"
        class="ui-rail-dots__icon ui-rail-dots__icon--play"
        width="10"
        height="10"
        viewBox="0 0 10 10"
        aria-hidden="true"
      >
        <path
          d="M3.2 1.8L8 5L3.2 8.2Z"
          fill="#fff"
          stroke="#fff"
          stroke-width="1.2"
          stroke-linejoin="round"
        />
      </svg>
      <svg
        v-else
        class="ui-rail-dots__icon ui-rail-dots__icon--pause"
        width="10"
        height="10"
        viewBox="0 0 10 10"
        aria-hidden="true"
      >
        <rect x="2" y="1.5" width="2.2" height="7" rx="1" fill="#fff" />
        <rect x="5.8" y="1.5" width="2.2" height="7" rx="1" fill="#fff" />
      </svg>
    </button>
  </div>
</template>

<style scoped>
/* 선 위에 원 버튼을 겹쳐 놓는다. 버튼은 선(slider)의 자식이 아니라 형제다 (slider 안에 누를 것을 두지 않는다) */
.ui-rail-dots {
  position: relative;
  flex: none;
  height: 30px;
  margin-inline: auto;
}

.ui-rail-dots__line {
  position: relative;
  height: 30px;
  border-radius: 6px;
  cursor: pointer;
  /* 가로로 끌 때 브라우저가 스크롤로 가로채지 않게 (선만) */
  touch-action: none;
}

.ui-rail-dots__line:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
}

.ui-rail-dots__svg {
  display: block;
  overflow: visible;
}

/* 0.3초 미끄러지듯 이동. 원 버튼과 원 덩어리(그라데이션 포함)가 같은 시간 · 곡선으로 간다 */
.ui-rail-dots__shape,
.ui-rail-dots__knob {
  transition: transform 300ms ease;
}

.ui-rail-dots__knob {
  position: absolute;
  top: 4px;
  left: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  padding: 0;
  border: 0;
  border-radius: 50%;
  background: none;
  cursor: pointer;
  /* 원을 잡고 가로로 끌 때 브라우저가 스크롤로 가로채지 않게 (FR-BID-01.54) */
  touch-action: none;
}

/* 누르기 쉽게 보이는 원(22px)보다 6px씩 넓게 눌린다 */
.ui-rail-dots__knob::before {
  content: '';
  position: absolute;
  inset: -6px;
  border-radius: 50%;
}

.ui-rail-dots__knob:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 3px;
}

/* 끄는 동안은 포인터를 바로 따라간다 */
.ui-rail-dots--dragging .ui-rail-dots__shape,
.ui-rail-dots--dragging .ui-rail-dots__knob {
  transition: none;
}

/* 동작 줄이기: 이동 애니메이션 없이 바로 그 자리 */
@media (prefers-reduced-motion: reduce) {
  .ui-rail-dots__shape,
  .ui-rail-dots__knob {
    transition: none;
  }
}
</style>
