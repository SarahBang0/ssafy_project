<script setup>
// FR-MYPAGE-01.18 사이트 전체 배경 그래픽 (12/09 예진 지시 13).
// 홈 히어로의 빛 덩어리 · 가는 궤도 선 · 빛 점을 모든 화면 뒤에 깐다. 앱 틀(App.vue)에 하나만 두고 모든 화면이 같은 것을 쓴다.
// - three · 새 라이브러리 없이 CSS · SVG만. 빛 덩어리 셋만 아주 천천히(64 · 82 · 100초에 한 바퀴) 흐르고, 궤도 선 · 빛 점은 고정.
//   움직임은 transform만 써서(합성만, 다시 그리기 없음) 가볍다.
// - 페이지 전체 높이(아래 01.32)이고 맨 뒤(z-index −1, .v-application이 쌓임 기준)라 누를 수 없고 읽기 프로그램에서 감춘다.
// - 본문 폭(카드 · 목록 · 글자) 안쪽은 마스크로 아주 옅게(4%), 본문 끝에서 바깥으로 max(240px, 16vw) 동안 부드럽게 원래 진하기로 (FR-MYPAGE-01.27, 01.24를 바꿈).
// - 「동작 줄이기」면 멈춘 한 장면.
// FR-BID-01.32 4(배포 검수 26 · 34 · 56): 화면에 고정하지 않고 페이지 전체 높이에 한 장으로 깐다.
//   한 화면 높이마다 빛 덩어리 · 궤도 선 · 빛 점 한 벌(칸)을 이어 붙이고, 짝수 번째 칸은 좌우를 뒤집어 같은 무늬가 되풀이되어 보이지 않게 한다.
//   이 그림의 높이는 앱 틀(.v-application__wrap) 높이와 같고, 그 높이가 바뀌면 칸 수를 다시 센다.
// FR-BID-01.71: 홈이 아닌 화면은 덮개를 둘로 나눈다. 빛 덩어리는 본문 안쪽에서 70%, 궤도 선 · 빛 점은 전처럼 4%. 홈은 전체를 4% 덮개 하나로.
// FR-BID-01.61 7번: 홈 첫 칸(히어로)만 궤도 0 · 1을 그리지 않는다(아래 HERO_ORBITS).
import { computed, inject, onBeforeUnmount, onMounted, ref } from 'vue'
import { routeLocationKey } from 'vue-router'

// 지금 화면(라우터가 없는 테스트에서는 null). 홈 첫 칸만 궤도 선을 뺀다(아래 HERO_ORBITS)
const route = inject(routeLocationKey, null)
const onHome = computed(() => route?.name === 'home')
// 처음 열 때는 로그인 복원이 끝날 때까지 화면 이름이 없어, 주소로 미리 정한다(홈 배경이 진해졌다 옅어지지 않게)
const open = computed(() => (route?.name ? !onHome.value : window.location.pathname !== '/'))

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

// FR-BID-01.61 7번 (12/18 14:38 예진 캡처 표시): 홈 첫 칸(= 히어로, 로그인 전 · 후)은 표시를 지나는 궤도 0 · 1을 뺀다.
// 크롬 실측(1936×1254)에서 ① · ⑥은 궤도 1, ③ · ④ · ⑤는 궤도 0이 지났다. 남는 궤도 2 · 3 · 빛 덩어리 · 빛 점은 그대로
const HERO_ORBITS = ORBITS.slice(2)
const orbitsOf = (n) => (onHome.value && n === 1 ? HERO_ORBITS : ORBITS)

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
    :class="{ 'site-backdrop--open': open }"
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
      <div class="site-backdrop__layer site-backdrop__layer--glow">
        <span class="site-backdrop__blob site-backdrop__blob--teal" />
        <span class="site-backdrop__blob site-backdrop__blob--sky" />
        <span class="site-backdrop__blob site-backdrop__blob--violet" />
      </div>
      <div class="site-backdrop__layer site-backdrop__layer--lines">
        <svg
          class="site-backdrop__lines"
          viewBox="0 0 1600 1000"
          preserveAspectRatio="xMidYMid slice"
          focusable="false"
        >
          <ellipse
            v-for="(orbit, i) in orbitsOf(n)"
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
  </div>
</template>

<style scoped>
.site-backdrop {
  /* FR-MYPAGE-01.27 (01.24를 바꿈): 본문 안쪽은 4%(--backdrop-inner), 본문 양끝에서 바깥으로 max(240px, 16vw) 동안 원래 진하기까지 올라간다.
     01.24의 「9.9vw 평평한 4% 구간 + 8vw 직선 페이드」는 기울기가 꺾이는 두 곳이 세로 선으로 보여, 평평한 구간 없이 한 구간 ·
     smoothstep(3u² − 2u³) 곡선의 정지점 9개로 그린다(꺾이는 곳 없음). 본문 옆 여백이 좁은 1280은 화면 끝에서 조금 보이고 360은 거의 안 보인다.
     줄 목록은 흰 바탕이 없어 30%면 회색 작은 글자 대비가 5.5 → 4.4로 떨어졌다(그래서 본문 안쪽은 4%) */
  --backdrop-inner: rgb(0 0 0 / 0.04);
  --backdrop-half: calc(var(--content-max) / 2);
  --backdrop-fade: max(240px, 16vw);
  --tile-h: 100vh;

  --backdrop-mask: linear-gradient(
    to right,
    #000 calc(50% - var(--backdrop-half) - var(--backdrop-fade)),
    rgb(0 0 0 / 0.959) calc(50% - var(--backdrop-half) - var(--backdrop-fade) * 0.875),
    rgb(0 0 0 / 0.85) calc(50% - var(--backdrop-half) - var(--backdrop-fade) * 0.75),
    rgb(0 0 0 / 0.696) calc(50% - var(--backdrop-half) - var(--backdrop-fade) * 0.625),
    rgb(0 0 0 / 0.52) calc(50% - var(--backdrop-half) - var(--backdrop-fade) * 0.5),
    rgb(0 0 0 / 0.344) calc(50% - var(--backdrop-half) - var(--backdrop-fade) * 0.375),
    rgb(0 0 0 / 0.19) calc(50% - var(--backdrop-half) - var(--backdrop-fade) * 0.25),
    rgb(0 0 0 / 0.081) calc(50% - var(--backdrop-half) - var(--backdrop-fade) * 0.125),
    var(--backdrop-inner) calc(50% - var(--backdrop-half)),
    var(--backdrop-inner) calc(50% + var(--backdrop-half)),
    rgb(0 0 0 / 0.081) calc(50% + var(--backdrop-half) + var(--backdrop-fade) * 0.125),
    rgb(0 0 0 / 0.19) calc(50% + var(--backdrop-half) + var(--backdrop-fade) * 0.25),
    rgb(0 0 0 / 0.344) calc(50% + var(--backdrop-half) + var(--backdrop-fade) * 0.375),
    rgb(0 0 0 / 0.52) calc(50% + var(--backdrop-half) + var(--backdrop-fade) * 0.5),
    rgb(0 0 0 / 0.696) calc(50% + var(--backdrop-half) + var(--backdrop-fade) * 0.625),
    rgb(0 0 0 / 0.85) calc(50% + var(--backdrop-half) + var(--backdrop-fade) * 0.75),
    rgb(0 0 0 / 0.959) calc(50% + var(--backdrop-half) + var(--backdrop-fade) * 0.875),
    #000 calc(50% + var(--backdrop-half) + var(--backdrop-fade))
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

/* FR-BID-01.71: 홈이 아닌 화면. 덮개를 전체가 아니라 빛 층 · 선 층에 따로 건다 */
.site-backdrop--open {
  /* 빛 덩어리: 본문 안쪽 70% → 바깥 100%. 자리 · 폭 · smoothstep 곡선은 --backdrop-mask와 같다 */
  --backdrop-mask-glow: linear-gradient(
    to right,
    #000 calc(50% - var(--backdrop-half) - var(--backdrop-fade)),
    rgb(0 0 0 / 0.987) calc(50% - var(--backdrop-half) - var(--backdrop-fade) * 0.875),
    rgb(0 0 0 / 0.953) calc(50% - var(--backdrop-half) - var(--backdrop-fade) * 0.75),
    rgb(0 0 0 / 0.905) calc(50% - var(--backdrop-half) - var(--backdrop-fade) * 0.625),
    rgb(0 0 0 / 0.85) calc(50% - var(--backdrop-half) - var(--backdrop-fade) * 0.5),
    rgb(0 0 0 / 0.795) calc(50% - var(--backdrop-half) - var(--backdrop-fade) * 0.375),
    rgb(0 0 0 / 0.747) calc(50% - var(--backdrop-half) - var(--backdrop-fade) * 0.25),
    rgb(0 0 0 / 0.713) calc(50% - var(--backdrop-half) - var(--backdrop-fade) * 0.125),
    rgb(0 0 0 / 0.7) calc(50% - var(--backdrop-half)),
    rgb(0 0 0 / 0.7) calc(50% + var(--backdrop-half)),
    rgb(0 0 0 / 0.713) calc(50% + var(--backdrop-half) + var(--backdrop-fade) * 0.125),
    rgb(0 0 0 / 0.747) calc(50% + var(--backdrop-half) + var(--backdrop-fade) * 0.25),
    rgb(0 0 0 / 0.795) calc(50% + var(--backdrop-half) + var(--backdrop-fade) * 0.375),
    rgb(0 0 0 / 0.85) calc(50% + var(--backdrop-half) + var(--backdrop-fade) * 0.5),
    rgb(0 0 0 / 0.905) calc(50% + var(--backdrop-half) + var(--backdrop-fade) * 0.625),
    rgb(0 0 0 / 0.953) calc(50% + var(--backdrop-half) + var(--backdrop-fade) * 0.75),
    rgb(0 0 0 / 0.987) calc(50% + var(--backdrop-half) + var(--backdrop-fade) * 0.875),
    #000 calc(50% + var(--backdrop-half) + var(--backdrop-fade))
  );

  -webkit-mask-image: none;
  mask-image: none;
}

.site-backdrop--open .site-backdrop__layer--glow {
  -webkit-mask-image: var(--backdrop-mask-glow);
  mask-image: var(--backdrop-mask-glow);
}

.site-backdrop--open .site-backdrop__layer--lines {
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

/* 빛 · 선 층. 안쪽 자리(테두리 안)는 칸과 같고, 위아래 투명 테두리만큼 덮개 상자가 커져 옆 칸으로 번진 그림이 잘리지 않는다 */
.site-backdrop__layer {
  position: absolute;
  inset: calc(var(--tile-h) * -1) 0;
  border: solid transparent;
  border-width: var(--tile-h) 0;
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
  /* 본문 끝 바깥 양옆 덮개(mask)가 열리는 구간에서 푸른 세로 띠로 드러나 옅게 한다. 왼쪽 청록과 비슷한 세기 (BUG-1692) */
  opacity: 0.4;
  background: radial-gradient(closest-side, #e1eefb, rgb(232 242 252 / 0.55) 55%, transparent);
  animation-name: site-glow-b;
  animation-duration: 82s;
}

.site-backdrop--open .site-backdrop__blob--sky {
  opacity: 0.55;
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
