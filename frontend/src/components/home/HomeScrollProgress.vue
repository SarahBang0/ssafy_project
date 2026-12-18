<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'

// 홈 오른쪽 세로 구역 표시 (FR-BID-01.20 A4 → FR-BID-01.47 Z17). 왼쪽 막대를 바탕 없는 점 표시로 바꿨다.
// FR-BID-01.53(D-111)에서 지웠다가 FR-BID-01.60(6차 지시 S26)에서 되살렸다. 자유 스크롤이라 멈춤 표시(.home-snap) 대신
// 구역 요소의 data-home-section을 본다(값이 이름, 비면 「구역 n」).
// 구역마다 점 하나: 지금 구역은 긴 알약, 나머지는 지금 구역에서 멀수록 옅은 점. 점을 누르면 그 구역 위 끝이 헤더 바로 밑에 오게 스크롤한다.
// 두 홈에서만 쓰고(HomeView), 폭 1280 이상에서만 보인다 (FR-BID-01.48: 1000~1270에서 「마감 임박」 오른쪽 화살표와 겹쳐 960 → 1280).
const labels = ref([])
const index = ref(0)
let sections = []
let frame = 0

function measure() {
  frame = 0
  sections = [...document.querySelectorAll('[data-home-section]')]
  labels.value = sections.map((el, i) => el.dataset.homeSection || `구역 ${i + 1}`)
  // 헤더 아래 화면 영역의 가운데 선이 지나는 구역이 현재 구역이다
  const header = headerHeight()
  const probe = header + (window.innerHeight - header) / 2
  let current = 0
  sections.forEach((el, i) => {
    if (el.getBoundingClientRect().top <= probe) current = i
  })
  // 페이지 맨 아래면 가운데 선에 닿지 못한 마지막 구역(서비스 소개)도 지금 구역으로 본다
  const bottom = window.scrollY + window.innerHeight >= document.documentElement.scrollHeight - 2
  index.value = bottom && sections.length > 0 ? sections.length - 1 : current
}

// 구역 올라옴(01.59)으로 아직 아래로 내려가 있는 만큼. 화면 위치에서 빼야 제자리 위 끝이 나온다(계산된 transform은 matrix 꼴)
function shiftY(el) {
  const match = getComputedStyle(el).transform.match(/^matrix\((.+)\)$/)
  return match ? parseFloat(match[1].split(',')[5]) || 0 : 0
}

function headerHeight() {
  return parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--header-h')) || 0
}

// 스크롤 · 크기 변화는 프레임마다 한 번만 잰다. 구역이 바뀌는 것(로그인 · 불러오기)은 본문 높이 변화로 알아챈다
function schedule() {
  if (!frame) frame = requestAnimationFrame(measure)
}

// 지금 구역에서 떨어진 거리별 점 불투명도: 바로 옆 50% → 28% → 15%, 그 뒤는 15% 유지
const FADE = [1, 0.5, 0.28, 0.15]
function dotOpacity(i) {
  return FADE[Math.min(Math.abs(i - index.value), FADE.length - 1)]
}

function goTo(i) {
  const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)')?.matches === true
  const el = sections[i]
  if (!el) return
  // 첫 화면은 맨 위로, 나머지는 위 끝이 고정 헤더 바로 밑에 오게
  const top =
    i === 0 ? 0 : el.getBoundingClientRect().top - shiftY(el) + window.scrollY - headerHeight()
  window.scrollTo({ top, behavior: reduce ? 'auto' : 'smooth' })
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
  <nav v-if="labels.length > 0" class="home-dots" aria-label="홈 구역" data-testid="home-progress">
    <button
      v-for="(label, i) in labels"
      :key="i"
      type="button"
      class="home-dots__btn"
      :aria-label="`${label} 구역으로 이동`"
      :aria-current="i === index ? 'true' : undefined"
      @click="goTo(i)"
    >
      <span
        class="home-dots__dot"
        :class="{ 'home-dots__dot--now': i === index }"
        :style="{ opacity: dotOpacity(i) }"
      />
      <span class="home-dots__tip" aria-hidden="true">{{ label }}</span>
    </button>
  </nav>
</template>

<style scoped>
/* FR-BID-01.47 (01.60에서 되살림): 화면 오른쪽 · 세로 가운데 고정. 바탕 레일 · 테두리 · 그림자 없음.
   점 사이 8: 단추는 점 + 위아래 4씩이고, 누를 자리는 ::before로 24 이상으로 넓힌다 */
.home-dots {
  display: none;
  position: fixed;
  z-index: 2;
  top: 50%;
  /* 7차 지시(12/18): 점 바깥 끝을 화면 끝에서 1920 이상 40px, 좁으면 비율대로(1536 32 · 1280 26.7). 단추 안쪽 여백 9px을 뺀다 */
  right: calc(min(40px, 2.0833vw) - 9px);
  transform: translateY(-50%);
  flex-direction: column;
  align-items: center;
}

.home-dots__btn {
  position: relative;
  display: flex;
  justify-content: center;
  padding: 4px 9px;
  border: 0;
  background: transparent;
  cursor: pointer;
}

/* 누를 자리를 위아래 5px씩 넓힌다(폭 24 · 높이 24). 점 간격이 8이라 이웃 단추와 겹치고, 뒤 단추가 위에 그려져
   가운데 단추가 실제로 받는 높이는 14 안팎이다. 시안 간격(8)을 지키면서 끝 단추는 24×24를 채운다 */
.home-dots__btn::before {
  content: '';
  position: absolute;
  inset: -5px 0;
}

.home-dots__dot {
  display: block;
  width: 6px;
  height: 6px;
  border-radius: 3px;
  background: var(--accent);
  transition:
    height 0.3s ease,
    opacity 0.3s ease;
}

.home-dots__dot--now {
  height: 28px;
}

.home-dots__btn:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: -2px;
  border-radius: 8px;
}

/* 유리 이름표: 점 왼쪽, 마우스 올림 · 키보드 초점 때만 */
.home-dots__tip {
  position: absolute;
  top: 50%;
  right: calc(100% + 4px);
  transform: translateY(-50%);
  padding: 6px 12px;
  border: 1px solid #fff;
  border-radius: 8px;
  background: rgb(255 255 255 / 55%);
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  box-shadow: 0 4px 16px rgb(24 158 175 / 18%);
  color: var(--accent-deeper);
  font-size: 13px;
  font-weight: 700;
  line-height: 1.2;
  white-space: nowrap;
  opacity: 0;
  visibility: hidden;
  pointer-events: none;
}

.home-dots__btn:hover .home-dots__tip,
.home-dots__btn:focus-visible .home-dots__tip {
  opacity: 1;
  visibility: visible;
}

@media (min-width: 1280px) {
  .home-dots {
    display: flex;
  }
}

@media (prefers-reduced-motion: reduce) {
  .home-dots__dot {
    transition: none;
  }
}
</style>
