<script setup>
// 홈 히어로 찰떡 (FR-BID-01.14 자리, FR-BID-01.25 순환 영상, FR-BID-01.26 3D 마우스 인터랙션 D-98).
// 파일은 public/hero/에 두고 주소로 부른다: 영상 mp4 하나 + 첫 장면 poster (+ 3D 모델 glb는 heroScene.js).
// - 960px 미만 · 「움직임 줄이기」: 영상 없이 poster만 (데이터를 아낀다).
// - 3D를 쓸 수 있는 화면(960px 이상 · 움직임 줄이기 아님 · WebGL 됨): 장면 코드(heroScene.js)와 three ·
//   모델을 import()로 늦게 불러온다. 불러오는 동안은 poster, 뜨면 캔버스, 실패하면 01.25 영상.
// - WebGL이 없거나 폭을 알 수 없으면(matchMedia 없음) 01.25 영상.
// 영상 · 3D 모두 화면 밖으로 나가면 IntersectionObserver로 멈춘다.
// 지시 10-3: poster · 영상 · 3D는 같은 16:9 칸(frame)을 쓰고, 960px 이상에서는 이 칸을 키워(1920에서 찰떡 폭
// 약 390px) 오른쪽 칸 가운데 · 찰떡 바닥이 검색창 높이에 오게 둔다. 칸 뒤에는 유리 종이 28장 렌더(프리즘)를 깐다.
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'

const VIDEO_SRC = '/hero/hero-loop.mp4'
const POSTER_SRC = '/hero/hero-poster.jpg'

function media(query) {
  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') return null
  return window.matchMedia(query).matches
}

function hasWebGL() {
  if (typeof window === 'undefined' || !window.WebGLRenderingContext) return false
  try {
    const canvas = document.createElement('canvas')
    return Boolean(canvas.getContext('webgl2') || canvas.getContext('webgl'))
  } catch {
    return false
  }
}

const reduceMotion = media('(prefers-reduced-motion: reduce)') === true
const wide = media('(min-width: 960px)')
const posterOnly = reduceMotion || wide === false
const try3d = !posterOnly && wide === true && hasWebGL()

// 3D 상태: loading(poster) → ready(캔버스) 또는 failed(영상)
const scene3d = ref(try3d ? 'loading' : 'off')

const root = ref(null)
const video = ref(null)
const stage = ref(null)
const prism = ref(null)

let videoObserver = null
let disposed = false
let cleanup3d = null

function watchVideo() {
  const el = video.value
  if (!el || videoObserver || typeof window.IntersectionObserver !== 'function') return
  videoObserver = new window.IntersectionObserver(([entry]) => {
    if (entry.isIntersecting) {
      // 자동 재생이 막힌 브라우저에서는 poster가 그대로 보인다
      el.play()?.catch?.(() => {})
    } else {
      el.pause()
    }
  })
  videoObserver.observe(el)
}

function stopVideo() {
  videoObserver?.disconnect()
  videoObserver = null
}

// 3D를 못 쓰게 되면 01.25 영상으로 바꾼다
async function fallBackToVideo() {
  if (disposed) return
  cleanup3d = null
  scene3d.value = 'failed'
  await nextTick()
  watchVideo()
}

async function start3d() {
  try {
    const { startHeroScene } = await import('./heroScene.js')
    if (disposed || !stage.value) return
    const cleanup = await startHeroScene({
      host: stage.value,
      area: root.value?.closest('section') ?? root.value?.parentElement,
      prism: prism.value,
      isCancelled: () => disposed,
      onLost: fallBackToVideo,
    })
    if (!cleanup) return
    if (disposed) {
      cleanup()
      return
    }
    cleanup3d = cleanup
    scene3d.value = 'ready'
  } catch {
    // 장면 코드 · three · 모델 불러오기나 첫 그리기 실패
    fallBackToVideo()
  }
}

onMounted(() => {
  watchVideo()
  if (try3d) start3d()
})

onBeforeUnmount(() => {
  disposed = true
  stopVideo()
  cleanup3d?.()
  cleanup3d = null
})
</script>

<template>
  <div
    ref="root"
    class="hero-visual"
    :class="{ 'hero-visual--3d': scene3d === 'ready' }"
    aria-hidden="true"
  >
    <div class="hero-visual__frame">
      <!-- 뒤 프리즘: 3D를 못 쓰는 화면에서도 poster · 영상 뒤에 보인다 -->
      <div ref="prism" class="hero-visual__prism" />
      <img
        v-if="posterOnly || scene3d === 'loading'"
        :src="POSTER_SRC"
        alt=""
        width="1600"
        height="900"
        class="hero-visual__media"
      />
      <video
        v-else-if="scene3d !== 'ready'"
        ref="video"
        class="hero-visual__media"
        autoplay
        muted
        loop
        playsinline
        preload="metadata"
        :poster="POSTER_SRC"
        tabindex="-1"
      >
        <source :src="VIDEO_SRC" type="video/mp4" />
      </video>
      <div
        v-if="scene3d === 'loading' || scene3d === 'ready'"
        ref="stage"
        class="hero-visual__stage"
      />
    </div>
  </div>
</template>

<style scoped>
.hero-visual {
  position: relative;
  pointer-events: none;
}

/* poster · 영상 · 3D 캔버스 · 프리즘이 함께 쓰는 16:9 칸 */
.hero-visual__frame {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
}

/* 유리 종이 28장 렌더 (같은 카메라, 투명 배경). 3D에서는 마우스에 따라 찰떡보다 적게 움직인다 */
.hero-visual__prism {
  position: absolute;
  inset: 0;
  background: url('/hero/hero-prism.webp') center / 100% 100% no-repeat;
  will-change: transform;
}

/*
 * poster · 영상일 때는 찰떡 몸 자리만큼 프리즘을 부드럽게 비운다(곱하기로 섞어 하얀 속살 위로 선이 비치지 않게).
 * 3D에서는 캔버스의 속살이 직접 가리므로 비우지 않는다. 자리는 같은 카메라 렌더 기준(칸의 35~65%, 36~78%).
 */
.hero-visual:not(.hero-visual--3d) .hero-visual__prism {
  -webkit-mask: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 1600 900'%3E%3Cfilter id='b'%3E%3CfeGaussianBlur stdDeviation='10'/%3E%3C/filter%3E%3Cpath filter='url%28%23b%29' fill-rule='evenodd' d='M-50-50H1650V950H-50Z M575 700V520C575 385 685 325 800 325S1025 385 1025 520V700Z'/%3E%3C/svg%3E")
    center / 100% 100% no-repeat;
  mask: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 1600 900'%3E%3Cfilter id='b'%3E%3CfeGaussianBlur stdDeviation='10'/%3E%3C/filter%3E%3Cpath filter='url%28%23b%29' fill-rule='evenodd' d='M-50-50H1650V950H-50Z M575 700V520C575 385 685 325 800 325S1025 385 1025 520V700Z'/%3E%3C/svg%3E")
    center / 100% 100% no-repeat;
}

/* 영상 가장자리가 화면 바탕에 녹도록 둥글게 흐려 내고, 바탕(거의 흰색)은 곱하기로 섞어 뒤 프리즘이 비치게 한다 */
.hero-visual__media {
  position: relative;
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  mix-blend-mode: multiply;
  -webkit-mask-image: radial-gradient(ellipse 50% 50% at 50% 50%, #000 62%, transparent 100%);
  mask-image: radial-gradient(ellipse 50% 50% at 50% 50%, #000 62%, transparent 100%);
}

/* 3D 캔버스 자리: 영상과 같은 칸. 준비되기 전에는 보이지 않는다 */
.hero-visual__stage {
  position: absolute;
  inset: 0;
  opacity: 0;
  transition: opacity 0.4s ease;
}

.hero-visual--3d .hero-visual__stage {
  opacity: 1;
}

.hero-visual__stage :deep(canvas) {
  display: block;
  width: 100%;
  height: 100%;
}

/*
 * 960 이상: 칸을 키워 찰떡이 오른쪽 칸을 거의 채운다.
 * - 칸 폭: 1920에서 1326px(찰떡 폭 = 칸의 29.7% ≈ 394px, 이전 180px의 약 2.2배), 좁은 화면은 화면 폭에 비례.
 * - 가로: 오른쪽 칸(이 요소) 가운데. 세로: 찰떡 바닥(칸 높이의 78.5%)이 검색창 가운데(글 묶음 아래에서 124px).
 */
@media (min-width: 960px) {
  .hero-visual {
    --hero-frame-w: min(69vw, 1326px);
    --hero-floor: 124px;

    align-self: stretch;
  }

  .hero-visual__frame {
    position: absolute;
    left: 50%;
    bottom: calc(var(--hero-floor) - var(--hero-frame-w) * 0.1209);
    width: var(--hero-frame-w);
    transform: translateX(-50%);
  }
}

/* 960~1199: 오른쪽 칸이 좁아 찰떡이 화면 밖으로 잘리지 않게, 오른쪽으로 넘치는 여백(120px)을 빼고 가운데를 잡고 조금 더 줄인다 */
@media (min-width: 960px) and (max-width: 1199.98px) {
  .hero-visual {
    --hero-frame-w: 66vw;
  }

  .hero-visual__frame {
    left: calc(50% - 60px);
  }
}
</style>
