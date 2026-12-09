<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'

// 홈 왼쪽 세로 진행 표시 (FR-BID-01.20 A4). 예전 「가로선 + SCROLL」을 대신한다.
// 화면에서 눈에 들어온 구역(.home-snap)의 순서를 세어 트랙에 청록으로 채운다: 채움 높이 = 현재 구역 번호 ÷ 구역 수.
// 두 홈에서만 쓰고(HomeView), 폭 960 이상에서만 보이며, 장식이라 읽기 프로그램에는 감춘다.
const count = ref(0)
const index = ref(0)
let frame = 0

function measure() {
  frame = 0
  const sections = [...document.querySelectorAll('.home-snap')]
  count.value = sections.length
  // 헤더 아래 화면 영역의 가운데 선이 지나는 구역이 현재 구역이다
  const header =
    parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--header-h')) || 0
  const probe = header + (window.innerHeight - header) / 2
  let current = 0
  sections.forEach((el, i) => {
    if (el.getBoundingClientRect().top <= probe) current = i
  })
  index.value = current
}

// 스크롤 · 크기 변화는 프레임마다 한 번만 잰다. 구역이 바뀌는 것(로그인 · 불러오기)은 본문 높이 변화로 알아챈다
function schedule() {
  if (!frame) frame = requestAnimationFrame(measure)
}

let observer = null
onMounted(() => {
  measure()
  window.addEventListener('scroll', schedule, { passive: true })
  window.addEventListener('resize', schedule)
  observer = new ResizeObserver(schedule)
  observer.observe(document.body)
})
onBeforeUnmount(() => {
  cancelAnimationFrame(frame)
  window.removeEventListener('scroll', schedule)
  window.removeEventListener('resize', schedule)
  observer?.disconnect()
})
</script>

<template>
  <div v-if="count > 0" class="home-progress" aria-hidden="true" data-testid="home-progress">
    <span class="home-progress__fill" :style="{ height: `${((index + 1) / count) * 100}%` }" />
  </div>
</template>

<style scoped>
/* 왼쪽 24px · 세로 가운데 고정, 폭 2 · 높이 64 연회색 트랙 */
.home-progress {
  display: none;
  position: fixed;
  z-index: 2;
  top: 50%;
  left: 24px;
  width: 2px;
  height: 64px;
  margin-top: -32px;
  background: var(--line);
  pointer-events: none;
}

.home-progress__fill {
  display: block;
  width: 100%;
  background: var(--accent-strong);
  transition: height 0.4s ease;
}

@media (min-width: 960px) {
  .home-progress {
    display: block;
  }
}

@media (prefers-reduced-motion: reduce) {
  .home-progress__fill {
    transition: none;
  }
}
</style>
