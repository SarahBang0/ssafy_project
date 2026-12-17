<script setup>
// FR-MYPAGE-01.18 사이트 전체 배경 그래픽 (12/09 예진 지시 13).
// 홈 히어로의 빛 덩어리 · 가는 궤도 선 · 빛 점을 모든 화면 뒤에 깐다. 앱 틀(App.vue)에 하나만 두고 모든 화면이 같은 것을 쓴다.
// - three · 새 라이브러리 없이 CSS · SVG만. 빛 덩어리 셋만 아주 천천히(64 · 82 · 100초에 한 바퀴) 흐르고, 궤도 선 · 빛 점은 고정.
//   움직임은 transform만 써서(합성만, 다시 그리기 없음) 가볍다.
// - 페이지 전체 높이(아래 01.32)이고 맨 뒤(z-index −1, .v-application이 쌓임 기준)라 누를 수 없고 읽기 프로그램에서 감춘다.
// - 본문 폭(카드 · 목록 · 글자) 안쪽과 양옆 화면 폭 9.9%까지는 마스크로 아주 옅게(4%), 그 바깥 8vw 띠에서 원래 진하기로 (FR-MYPAGE-01.24).
// - 「동작 줄이기」면 멈춘 한 장면.
// FR-BID-01.32 4(배포 검수 26 · 34 · 56): 화면에 고정하지 않고 페이지 전체 높이에 한 장으로 깐다.
//   한 화면 높이마다 빛 덩어리 · 궤도 선 · 빛 점 한 벌(칸)을 이어 붙이고, 짝수 번째 칸은 좌우를 뒤집어 같은 무늬가 되풀이되어 보이지 않게 한다.
//   이 그림의 높이는 앱 틀(.v-application__wrap) 높이와 같고, 그 높이가 바뀌면 칸 수를 다시 센다.
import { onBeforeUnmount, onMounted, ref } from 'vue'

const root = ref(null)
const tiles = ref(1)
const tileH = ref(0)
let observer = null

// 칸 수 = 페이지 높이 ÷ 화면 높이 올림 (최소 1)
function measure() {
  const viewport = window.innerHeight || 0
  const height = root.value?.getBoundingClientRect().height || 0
  tileH.value = viewport
  tiles.value = viewport > 0 ? Math.max(1, Math.ceil(height / viewport)) : 1
}

onMounted(() => {
  measure()
  if (typeof ResizeObserver === 'function') {
    observer = new ResizeObserver(measure)
    observer.observe(root.value)
  }
  window.addEventListener('resize', measure, { passive: true })
})
onBeforeUnmount(() => {
  observer?.disconnect()
  window.removeEventListener('resize', measure)
})

// 궤도 선: 화면 가운데를 지나는 크고 납작한 타원 넷 (viewBox 1600×1000 기준, 기울기 도)
const ORBITS = [
  { rx: 760, ry: 210, tilt: -8, opacity: 0.55 },
  { rx: 980, ry: 300, tilt: 6, opacity: 0.4 },
  { rx: 620, ry: 150, tilt: 14, opacity: 0.35 },
  { rx: 1180, ry: 420, tilt: -4, opacity: 0.3 },
]

// 빛 점: 고정 자리 (x · y는 viewBox 좌표, r 반지름). 작은 점이 많고 큰 점은 드물게
const DOTS = [
  [120, 140, 2.2],
  [260, 610, 1.4],
  [340, 300, 3],
  [470, 860, 1.6],
  [560, 120, 1.2],
  [690, 470, 1.8],
  [820, 780, 2.6],
  [900, 220, 1.4],
  [1010, 560, 1.2],
  [1100, 90, 2],
  [1180, 700, 1.5],
  [1260, 380, 2.8],
  [1350, 880, 1.3],
  [1430, 200, 1.7],
  [1500, 560, 2.2],
  [1560, 760, 1.2],
  [60, 820, 1.8],
  [200, 420, 1.2],
  [760, 940, 1.5],
  [1520, 40, 1.4],
]
</script>

<template>
  <div
    ref="root"
    class="site-backdrop"
    aria-hidden="true"
    :style="tileH ? { '--tile-h': `${tileH}px` } : undefined"
  >
    <div
      v-for="n in tiles"
      :key="n"
      class="site-backdrop__tile"
      :class="{ 'site-backdrop__tile--flip': n % 2 === 0 }"
      :style="{ top: `calc(var(--tile-h) * ${n - 1})` }"
      data-testid="site-backdrop-tile"
    >
      <span class="site-backdrop__blob site-backdrop__blob--teal" />
      <span class="site-backdrop__blob site-backdrop__blob--sky" />
      <span class="site-backdrop__blob site-backdrop__blob--violet" />
      <svg
        class="site-backdrop__lines"
        viewBox="0 0 1600 1000"
        preserveAspectRatio="xMidYMid slice"
        focusable="false"
      >
        <ellipse
          v-for="(orbit, i) in ORBITS"
          :key="`o${i}`"
          class="site-backdrop__orbit"
          cx="800"
          cy="500"
          :rx="orbit.rx"
          :ry="orbit.ry"
          :transform="`rotate(${orbit.tilt} 800 500)`"
          :stroke-opacity="orbit.opacity"
        />
        <circle
          v-for="([x, y, r], i) in DOTS"
          :key="`d${i}`"
          class="site-backdrop__dot"
          :cx="x"
          :cy="y"
          :r="r"
        />
      </svg>
    </div>
  </div>
</template>

<style scoped>
.site-backdrop {
  /* FR-MYPAGE-01.24: 본문 양끝에서 바깥으로 화면 폭 9.9%까지 4%(--backdrop-inner)로 덮고, 그 바깥 8vw 띠에서 원래 진하기로 돌아온다.
     계산 위치가 0보다 작은 좁은 화면(1280 · 360)은 그냥 덮인 채라 배경이 거의 안 보인다. 줄 목록은 흰 바탕이 없어 30%면 회색 작은 글자 대비가 5.5 → 4.4로 떨어졌다 */
  --backdrop-inner: rgb(0 0 0 / 0.04);
  --backdrop-half: calc(var(--content-max) / 2);
  --backdrop-cover: 9.9vw;
  --backdrop-fade: 8vw;
  --tile-h: 100vh;

  /* 페이드는 ease 느낌: 띠의 35% · 65% 지점에 중간 정지점 */
  --backdrop-mask: linear-gradient(
    to right,
    #000 calc(50% - var(--backdrop-half) - var(--backdrop-cover) - var(--backdrop-fade)),
    rgb(0 0 0 / 0.31)
      calc(50% - var(--backdrop-half) - var(--backdrop-cover) - var(--backdrop-fade) * 0.65),
    rgb(0 0 0 / 0.73)
      calc(50% - var(--backdrop-half) - var(--backdrop-cover) - var(--backdrop-fade) * 0.35),
    var(--backdrop-inner) calc(50% - var(--backdrop-half) - var(--backdrop-cover)),
    var(--backdrop-inner) calc(50% + var(--backdrop-half) + var(--backdrop-cover)),
    rgb(0 0 0 / 0.73)
      calc(50% + var(--backdrop-half) + var(--backdrop-cover) + var(--backdrop-fade) * 0.35),
    rgb(0 0 0 / 0.31)
      calc(50% + var(--backdrop-half) + var(--backdrop-cover) + var(--backdrop-fade) * 0.65),
    #000 calc(50% + var(--backdrop-half) + var(--backdrop-cover) + var(--backdrop-fade))
  );

  /* FR-BID-01.32 4: 화면 고정(fixed) 대신 앱 틀(.v-application__wrap, position relative) 전체 높이 */
  position: absolute;
  inset: 0;
  z-index: -1;
  overflow: hidden;
  pointer-events: none;
  -webkit-mask-image: var(--backdrop-mask);
  mask-image: var(--backdrop-mask);
}

/* 한 화면 높이 칸. 짝수 번째 칸은 좌우를 뒤집는다 */
.site-backdrop__tile {
  position: absolute;
  left: 0;
  width: 100%;
  height: var(--tile-h);
  /* 빛 덩어리 · 궤도 선이 칸 경계에서 잘리지 않고 옆 칸으로 번져 이어진다 (페이지 밖은 바깥 틀이 자른다) */
  overflow: visible;
}

.site-backdrop__tile--flip {
  transform: scaleX(-1);
}

/* 빛 덩어리: 테두리 없이 흐려지는 원. 히어로와 같은 청록 · 하늘 · 보라 */
.site-backdrop__blob {
  position: absolute;
  width: 70vmax;
  aspect-ratio: 1.25;
  border-radius: 50%;
  will-change: transform;
  animation: site-glow-a 64s ease-in-out infinite;
}

.site-backdrop__blob--teal {
  left: -18vmax;
  top: -14vmax;
  background: radial-gradient(
    closest-side,
    color-mix(in srgb, var(--accent-soft) 55%, var(--teal-100)),
    color-mix(in srgb, var(--teal-50) 60%, transparent) 55%,
    transparent
  );
}

.site-backdrop__blob--sky {
  right: -20vmax;
  top: 18vh;
  width: 60vmax;
  background: radial-gradient(closest-side, #e1eefb, rgb(232 242 252 / 0.55) 55%, transparent);
  animation-name: site-glow-b;
  animation-duration: 82s;
}

.site-backdrop__blob--violet {
  left: 20vw;
  bottom: -26vmax;
  width: 56vmax;
  background: radial-gradient(closest-side, #ebe6fa, rgb(238 234 251 / 0.5) 55%, transparent);
  animation-name: site-glow-c;
  animation-duration: 100s;
}

.site-backdrop__lines {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  overflow: visible;
}

.site-backdrop__orbit {
  fill: none;
  stroke: var(--accent);
  stroke-width: 1;
  vector-effect: non-scaling-stroke;
}

.site-backdrop__dot {
  fill: var(--accent);
  fill-opacity: 0.32;
}

/* 움직임 줄이기: 멈춘 한 장면 (첫 자리) */
@media (prefers-reduced-motion: reduce) {
  .site-backdrop__blob {
    animation: none;
  }
}

@keyframes site-glow-a {
  0%,
  100% {
    transform: translate(0, 0) scale(1);
  }
  50% {
    transform: translate(12vw, 8vh) scale(1.08);
  }
}

@keyframes site-glow-b {
  0%,
  100% {
    transform: translate(0, 0) scale(1);
  }
  50% {
    transform: translate(-10vw, 12vh) scale(0.94);
  }
}

@keyframes site-glow-c {
  0%,
  100% {
    transform: translate(0, 0) scale(1);
  }
  50% {
    transform: translate(14vw, -8vh) scale(1.06);
  }
}
</style>
