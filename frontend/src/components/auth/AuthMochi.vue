<script setup>
// 인증 화면 카드 윗변에 걸터앉은 찰떡 (FR-USER-02.12, B2).
// 투명 배경 그림 public/hero/hero-mochi-alpha.png가 생기면 아래 import 한 줄을 그 경로로 바꾸고,
// 스타일의 scale · transform-origin · mix-blend-mode(multiply)를 뺀다 (그때는 그림 몸통이 상자를 꽉 채운다).
import mochiSrc from '@/assets/chaltteok/band-420.jpg'
</script>

<template>
  <div class="auth-mochi">
    <span class="auth-mochi__frame">
      <img class="auth-mochi__img" :src="mochiSrc" alt="" aria-hidden="true" />
    </span>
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

/* 정사각 상자(120 · 72px) 안에서 그림을 키워 보이는 몸통이 상자 폭만 하게 한다 (band-420.jpg는 몸통이 폭의 약 54%).
   몸통 아래 1/3이 카드 윗변에 겹친다. 흰 테두리는 곱하기 섞기로 지운다 (홈 띠 찰떡과 같은 방식, 섞기는 상자에 건다) */
.auth-mochi__frame {
  position: absolute;
  top: calc(var(--auth-mochi) * -0.65);
  right: 24px;
  z-index: 1;
  width: var(--auth-mochi);
  height: var(--auth-mochi);
  overflow: hidden;
  mix-blend-mode: multiply;
  pointer-events: none;
  user-select: none;
}

.auth-mochi__img {
  display: block;
  width: 100%;
  height: 100%;
  transform: scale(1.85);
  transform-origin: 50% 52%;
  pointer-events: none;
}
</style>
