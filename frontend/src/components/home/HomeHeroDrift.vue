<script setup>
// FR-BID-01.71 로그인한 홈 첫 구역의 장식 층: 빛 덩어리 셋 + 떠다니는 점.
// 3D 찰떡(heroScene.js)이 그리던 빛 · 점을 공고 카드가 나올 때 대신한다. 부모(.home-main) 맨 뒤에 깔리고 누를 수 없다.
// 움직임은 transform만. 「동작 줄이기」면 멈춘 한 장면, 화면 밖이거나 탭이 숨겨지면 멈춘다.
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useDisplay } from 'vuetify'

// [왼쪽 %, 위 %, 지름 px, 빈 원, 진하기, 흐림 px, 한 바퀴 초, 좌우 px, 위아래 px, 크기 변화]
// 큰 것은 가까이(넓게 · 1.1배까지), 작은 것은 멀리(느리게 · 조금만 · 살짝 흐리게) 있는 느낌.
// 지름은 가장 커졌을 때도 사이트 배경(SiteBackdrop)의 가장 큰 빛 점을 넘지 않는다 (아래 --dot-max)
const DOTS = [
  [3.5, 62, 6.3, true, 0.5, 0, 19, 22, 34, 1.1],
  [91, 15, 6, true, 0.5, 0, 17, -20, 30, 1.1],
  [14.5, 5.5, 5, false, 0.36, 0, 16, 18, 26, 1.08],
  [84.5, 71, 4.6, false, 0.36, 0, 18, 18, 26, 1.06],
  [30, 7.5, 3.6, false, 0.34, 0, 21, -16, 14, 1.05],
  [68, 13, 5.2, true, 0.46, 0, 22, 14, 20, 1.05],
  [58, 88, 3, false, 0.32, 0.3, 27, -10, 12, 1],
  [9, 86.5, 2.6, false, 0.32, 0.3, 29, 9, 12, 1],
  [79.5, 8, 2.4, false, 0.32, 0.3, 26, 9, 10, 1],
  [95.5, 48, 2.2, false, 0.34, 0.3, 31, -8, 10, 1],
  [43, 12, 2, false, 0.34, 0.3, 30, 8, 8, 1],
]
// 600 미만: 글자 옆 빈 곳에만 6개
const DOTS_NARROW = [
  [88, 17, 4.9, true, 0.5, 0, 17, -8, 18, 1.1],
  [93, 33, 3.6, false, 0.34, 0, 19, -6, 16, 1.06],
  [60, 14.5, 2.4, false, 0.34, 0.3, 27, 6, 6, 1],
  [96, 55, 2.8, false, 0.32, 0.3, 25, -5, 10, 1],
  [80, 84, 4.6, true, 0.46, 0, 20, 8, 8, 1.05],
  [50, 97, 2, false, 0.34, 0.3, 29, 8, 6, 1],
]

const { xs } = useDisplay()
const dots = computed(() =>
  (xs.value ? DOTS_NARROW : DOTS).map(([x, y, size, ring, alpha, blur, sec, dx, dy, zoom], i) => ({
    ring,
    style: {
      left: `${x}%`,
      top: `${y}%`,
      '--alpha': alpha,
      filter: blur ? `blur(${blur}px)` : undefined,
      '--size': `${size}px`,
      '--sec': `${sec}s`,
      '--delay': `${-i * 3.7}s`,
      '--dx': `${dx}px`,
      '--dy': `${dy}px`,
      '--zoom': zoom,
    },
  })),
)

const root = ref(null)
const still = ref(false)
let inView = true
let observer = null

function applyView() {
  still.value = !inView || document.hidden
}

onMounted(() => {
  applyView()
  document.addEventListener('visibilitychange', applyView)
  if (typeof window.IntersectionObserver !== 'function') return
  observer = new window.IntersectionObserver(([entry]) => {
    inView = entry.isIntersecting
    applyView()
  })
  observer.observe(root.value)
})
onBeforeUnmount(() => {
  document.removeEventListener('visibilitychange', applyView)
  observer?.unobserve(root.value)
})
</script>

<template>
  <div
    ref="root"
    class="home-drift"
    :class="{ 'home-drift--still': still }"
    aria-hidden="true"
    data-testid="home-drift"
  >
    <span class="home-drift__glow home-drift__glow--teal" />
    <span class="home-drift__glow home-drift__glow--sky" />
    <span class="home-drift__glow home-drift__glow--violet" />
    <span
      v-for="(dot, i) in dots"
      :key="i"
      class="home-drift__dot"
      :class="{ 'home-drift__dot--ring': dot.ring }"
      :style="dot.style"
    />
  </div>
</template>

<style scoped>
/* 아래 끝 240px은 smoothstep 곡선(정지점 9개, FR-MYPAGE-01.27과 같은 방식)으로 0까지 줄여 다음 구역과의 경계가 보이지 않는다 */
.home-drift {
  --drift-mask: linear-gradient(
    to bottom,
    #000 calc(100% - 240px),
    rgb(0 0 0 / 0.957) calc(100% - 210px),
    rgb(0 0 0 / 0.844) calc(100% - 180px),
    rgb(0 0 0 / 0.684) calc(100% - 150px),
    rgb(0 0 0 / 0.5) calc(100% - 120px),
    rgb(0 0 0 / 0.316) calc(100% - 90px),
    rgb(0 0 0 / 0.156) calc(100% - 60px),
    rgb(0 0 0 / 0.043) calc(100% - 30px),
    transparent 100%
  );

  position: absolute;
  inset: 0;
  z-index: 0;
  overflow: hidden;
  pointer-events: none;
  -webkit-mask-image: var(--drift-mask);
  mask-image: var(--drift-mask);
}

.home-drift__glow {
  position: absolute;
  aspect-ratio: 1.25;
  border-radius: 50%;
  opacity: 0.75;
}

.home-drift__glow--teal {
  left: -14vw;
  top: -6vw;
  width: 46vw;
  background: radial-gradient(
    closest-side,
    var(--drift-teal),
    var(--drift-teal-mid) 55%,
    transparent
  );
}

.home-drift__glow--sky {
  right: -4vw;
  top: -7vw;
  width: 44vw;
  background: radial-gradient(
    closest-side,
    var(--drift-sky),
    var(--drift-sky-mid) 55%,
    transparent
  );
}

.home-drift__glow--violet {
  bottom: -9vw;
  left: 38vw;
  width: 36vw;
  background: radial-gradient(
    closest-side,
    var(--drift-violet),
    var(--drift-violet-mid) 55%,
    transparent
  );
}

.home-drift__dot {
  /* SiteBackdrop의 가장 큰 빛 점 지름: 반지름 3, 1600×1000 그림을 화면에 꽉 채운(slice) 배율 */
  --dot-max: calc(max(100vw / 1600, 100svh / 1000) * 6);

  position: absolute;
  width: min(var(--size), var(--dot-max) / var(--zoom));
  aspect-ratio: 1;
  opacity: var(--alpha);
  box-sizing: border-box;
  border-radius: 50%;
  background: var(--accent);
  animation: home-drift var(--sec) ease-in-out var(--delay) infinite;
}

.home-drift__dot--ring {
  border: 0.5px solid var(--accent);
  background: none;
}

/* 0.5px을 못 그리는 화면은 선이 1px로 그려지므로 옅게 해 가늘어 보이게 한다 */
@media (max-resolution: 1.49dppx) {
  .home-drift__dot--ring {
    opacity: 0.32;
  }
}

.home-drift--still .home-drift__dot {
  animation-play-state: paused;
}

@media (prefers-reduced-motion: reduce) {
  .home-drift__dot {
    animation: none;
  }
}

@media (max-width: 599.98px) {
  .home-drift__glow {
    width: 360px;
  }

  .home-drift__glow--teal {
    left: -150px;
    top: -60px;
  }

  .home-drift__glow--sky {
    right: -140px;
    top: -40px;
  }

  .home-drift__glow--violet {
    bottom: 40px;
    left: 60px;
  }
}

@keyframes home-drift {
  0%,
  100% {
    transform: translate(0, 0) scale(1);
  }
  25% {
    transform: translate(var(--dx), calc(var(--dy) * -0.5)) scale(var(--zoom));
  }
  50% {
    transform: translate(calc(var(--dx) * 0.4), calc(var(--dy) * -1)) scale(1);
  }
  75% {
    transform: translate(calc(var(--dx) * -0.6), calc(var(--dy) * -0.5))
      scale(calc(2 - var(--zoom)));
  }
}
</style>
