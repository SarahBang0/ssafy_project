<script setup>
// FR-PRESPEC-01.11 (3차 시안 A-3): AI가 읽는 · 만드는 중에 쓰는 도는 로딩 아이콘 (공통 부품).
// --teal-100 바퀴 위에 --accent 3/4 호가 0.9초에 한 바퀴. 선 굵기는 크기에 비례한다(36에서 4).
// 장식이라 aria-hidden이고, 상태 글은 부르는 쪽의 role="status"가 맡는다.
// 「동작 줄이기」면 돌지 않고 불투명도 1 ↔ 0.4로 천천히 깜빡인다.
defineProps({
  size: { type: Number, default: 36 },
})
</script>

<template>
  <svg
    class="ui-spinner"
    :width="size"
    :height="size"
    viewBox="0 0 36 36"
    fill="none"
    aria-hidden="true"
    focusable="false"
  >
    <circle class="ui-spinner__track" cx="18" cy="18" r="16" />
    <circle class="ui-spinner__arc" cx="18" cy="18" r="16" pathLength="100" />
  </svg>
</template>

<style scoped>
.ui-spinner {
  display: inline-block;
  flex: none;
  vertical-align: middle;
  animation: ui-spinner-spin 0.9s linear infinite;
}

.ui-spinner__track,
.ui-spinner__arc {
  fill: none;
  stroke-width: 4;
}

.ui-spinner__track {
  stroke: var(--teal-100);
}

.ui-spinner__arc {
  stroke: var(--accent);
  stroke-linecap: round;
  stroke-dasharray: 75 25;
}

@keyframes ui-spinner-spin {
  to {
    transform: rotate(360deg);
  }
}

@keyframes ui-spinner-blink {
  0%,
  100% {
    opacity: 1;
  }
  50% {
    opacity: 0.4;
  }
}

@media (prefers-reduced-motion: reduce) {
  .ui-spinner {
    animation: ui-spinner-blink 2s ease-in-out infinite;
  }
}
</style>
