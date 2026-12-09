<script setup>
// 홈 히어로 찰떡 (FR-BID-01.14 자리, FR-BID-01.25 순환 영상, FR-BID-01.26 3D 마우스 인터랙션 D-98).
// 파일은 public/hero/에 두고 주소로 부른다: 영상 mp4 하나 + 첫 장면 poster (+ 3D 모델 glb는 heroScene.js).
// - 960px 미만 · 「움직임 줄이기」: 영상 없이 poster만 (데이터를 아낀다).
// - 3D를 쓸 수 있는 화면(960px 이상 · 움직임 줄이기 아님 · WebGL 됨): 장면 코드(heroScene.js)와 three ·
//   모델을 import()로 늦게 불러온다. 불러오는 동안은 poster, 뜨면 캔버스, 실패하면 01.25 영상.
// - WebGL이 없거나 폭을 알 수 없으면(matchMedia 없음) 01.25 영상.
// 영상 · 3D 모두 화면 밖으로 나가면 IntersectionObserver로 멈춘다.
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
</template>

<style scoped>
.hero-visual {
  position: relative;
  pointer-events: none;
}

/* 3D가 뜨면 poster가 빠지므로 같은 16:9 자리를 지킨다 */
.hero-visual--3d {
  aspect-ratio: 16 / 9;
}

/* 영상 가장자리가 화면 바탕에 녹도록 둥글게 흐려 낸다 */
.hero-visual__media {
  display: block;
  width: 100%;
  height: auto;
  aspect-ratio: 16 / 9;
  object-fit: cover;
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
</style>
