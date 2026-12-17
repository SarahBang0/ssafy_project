<script setup>
import { computed, useId } from 'vue'

// FR-BID-01.45: 홈 캐러셀 표시 공통 부품 (히어로 카드 아래 · 마감 임박 아래). 가는 선 위에 청록 원이 놓이고,
// 원은 칸이 바뀌면 선을 따라 0.3초 동안 미끄러진다. 원 안 아이콘은 넘어가는 중이면 멈춤(⏸), 멈췄으면 재생(▶).
// 원은 버튼(자동 넘김 멈춤 · 재생), 선은 role="slider"(←→ 칸 이동 · 누른 자리의 가장 가까운 칸). 끌기는 없다.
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
})
const emit = defineEmits(['select', 'toggle'])

// 원 반지름 · 선 높이 · 원이 잘리지 않게 양 끝에 두는 여백
const RADIUS = 11
const HEIGHT = 30
const MARGIN = RADIUS + 2

// 같은 화면에 부품이 둘이라 그라데이션 · 그림자 id를 따로 준다
const uid = `rail-dots-${useId()}`

const step = computed(() => (props.count > 1 ? (props.width - 2 * MARGIN) / (props.count - 1) : 0))
// 원 중심 x (칸이 하나면 가운데)
const centerOf = (i) => (props.count > 1 ? MARGIN + i * step.value : props.width / 2)
const cx = computed(() => centerOf(Math.min(Math.max(props.index, 0), props.count - 1)))
const knobStyle = computed(() => ({ transform: `translateX(${cx.value - RADIUS}px)` }))
const groupStyle = computed(() => ({ transform: `translate(${cx.value}px, ${HEIGHT / 2}px)` }))
const valueText = computed(() => `${props.index + 1} / ${props.count}`)

function select(next) {
  const target = Math.min(Math.max(next, 0), props.count - 1)
  if (target !== props.index) emit('select', target)
}

// 누른 자리에서 가장 가까운 칸
function onLineClick(event) {
  if (!(props.count > 1)) return
  const x = event.clientX - event.currentTarget.getBoundingClientRect().left
  select(Math.round((x - MARGIN) / step.value))
}

function onKeydown(event) {
  const move = { ArrowLeft: -1, ArrowRight: 1 }[event.key]
  if (!move) return
  event.preventDefault()
  select(props.index + move)
}
</script>

<template>
  <div class="ui-rail-dots" :style="{ width: `${width}px` }" data-testid="rail-dots">
    <div
      class="ui-rail-dots__line"
      role="slider"
      tabindex="0"
      aria-label="카드 위치"
      aria-valuemin="1"
      :aria-valuemax="count"
      :aria-valuenow="index + 1"
      :aria-valuetext="valueText"
      @click="onLineClick"
      @keydown="onKeydown"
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
      @click="emit('toggle')"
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

/* 동작 줄이기: 이동 애니메이션 없이 바로 그 자리 */
@media (prefers-reduced-motion: reduce) {
  .ui-rail-dots__shape,
  .ui-rail-dots__knob {
    transition: none;
  }
}
</style>
