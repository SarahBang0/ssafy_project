<script setup>
// 인증 화면 카드 윗변에 걸터앉은 찰떡 (FR-USER-02.12, B2).
// 투명 배경 그림 public/hero/hero-mochi-alpha.png가 생기면 아래 한 줄만 그 경로로 바꾼다
// (그때는 곱하기 섞기도 .auth-mochi__img에서 뺀다).
import mochiSrc from '@/assets/chaltteok/band-420.jpg'
</script>

<template>
  <div class="auth-mochi">
    <img class="auth-mochi__img" :src="mochiSrc" alt="" aria-hidden="true" />
  </div>
</template>

<style scoped>
/* 카드 폭(최대 500)과 같은 자리를 잡는 빈 상자. 카드 윗변 = 이 상자의 윗변 */
.auth-mochi {
  position: absolute;
  top: var(--auth-pad-top);
  right: var(--auth-pad-x);
  left: var(--auth-pad-x);
  max-width: 500px;
  margin-inline: auto;
  height: 0;
  pointer-events: none;
}

/* 그림 아래 1/3이 카드 윗변에 겹친다. 흰 테두리는 곱하기 섞기로 지운다 (홈 띠 찰떡과 같은 방식) */
.auth-mochi__img {
  position: absolute;
  top: calc(var(--auth-mochi) * -0.667);
  right: 24px;
  z-index: 1;
  width: var(--auth-mochi);
  height: var(--auth-mochi);
  mix-blend-mode: multiply;
  pointer-events: none;
  user-select: none;
}
</style>
