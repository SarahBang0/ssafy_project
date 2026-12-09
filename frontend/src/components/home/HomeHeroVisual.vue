<script setup>
// 홈 히어로 오브젝트 (FR-BID-01.14, 디자인 시안 v2 F1 377:10572).
// 그림 경로는 이 파일의 import 한 줄뿐이다. 시안의 찰떡 순환 영상이 준비되면 이 파일만 바꾼다.
// 지금은 정지 이미지이고, 천천히 떠 있는 움직임은 「움직임 줄이기」에서 끈다.
import heroImage from '@/assets/home/hero-chaltteok.jpg'
</script>

<template>
  <div class="hero-visual" aria-hidden="true">
    <img :src="heroImage" alt="" width="940" height="551" class="hero-visual__img" />
  </div>
</template>

<style scoped>
.hero-visual {
  pointer-events: none;
}

/* 그림 바탕(밝은 회색)이 화면 바탕에 녹도록 곱하기로 섞는다 */
.hero-visual__img {
  display: block;
  width: 100%;
  height: auto;
  mix-blend-mode: multiply;
  animation: hero-visual-float 6s ease-in-out infinite;
}

@keyframes hero-visual-float {
  0%,
  100% {
    transform: translateY(0);
  }

  50% {
    transform: translateY(-10px);
  }
}

@media (prefers-reduced-motion: reduce) {
  .hero-visual__img {
    animation: none;
  }
}
</style>
