<script setup>
// 홈 히어로 찰떡 순환 영상 (FR-BID-01.14 자리, FR-BID-01.25 영상으로 교체).
// 파일은 public/hero/에 두고 주소로 부른다: 영상 mp4 하나 + 첫 장면 poster.
// 「움직임 줄이기」면 영상 없이 poster만 둔다. 화면 밖으로 나가면 IntersectionObserver로 멈춘다.
import { onBeforeUnmount, onMounted, ref } from 'vue'

const VIDEO_SRC = '/hero/hero-loop.mp4'
const POSTER_SRC = '/hero/hero-poster.jpg'

const reduceMotion =
  typeof window !== 'undefined' &&
  typeof window.matchMedia === 'function' &&
  window.matchMedia('(prefers-reduced-motion: reduce)').matches

const video = ref(null)
let observer = null

onMounted(() => {
  const el = video.value
  if (!el || typeof window.IntersectionObserver !== 'function') return
  observer = new window.IntersectionObserver(([entry]) => {
    if (entry.isIntersecting) {
      // 자동 재생이 막힌 브라우저에서는 poster가 그대로 보인다
      el.play()?.catch?.(() => {})
    } else {
      el.pause()
    }
  })
  observer.observe(el)
})

onBeforeUnmount(() => {
  observer?.disconnect()
  observer = null
})
</script>

<template>
  <div class="hero-visual" aria-hidden="true">
    <img
      v-if="reduceMotion"
      :src="POSTER_SRC"
      alt=""
      width="1600"
      height="900"
      class="hero-visual__media"
    />
    <video
      v-else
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
  </div>
</template>

<style scoped>
.hero-visual {
  pointer-events: none;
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
</style>
