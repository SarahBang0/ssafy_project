<script setup>
// 인증 화면 카드 윗변에 걸터앉은 찰떡 (FR-USER-02.12, B2).
// 그림은 투명 배경 찰떡 public/hero/hero-mochi-alpha.png (800×679, 몸통이 폭을 꽉 채움). 경로는 이 한 줄이다.
const mochiSrc = '/hero/hero-mochi-alpha.png'
</script>

<template>
  <div class="auth-mochi">
    <span class="auth-mochi__frame">
      <img
        class="auth-mochi__img"
        :src="mochiSrc"
        alt=""
        aria-hidden="true"
        width="800"
        height="679"
      />
    </span>
  </div>
</template>

<style scoped>
/* 카드 폭(최대 500)과 같은 자리를 잡는 빈 상자. 카드와 같은 grid 칸(.ui-auth--glow)의 위에 붙어 카드 윗변 = 이 상자의 윗변
   (FR-MYPAGE-01.19: 카드가 세로 가운데로 움직여도 따라간다) */
.auth-mochi {
  position: relative;
  grid-area: 1 / 1;
  align-self: start;
  width: 100%;
  max-width: 500px;
  margin-inline: auto;
  height: 0;
  pointer-events: none;
}

/* 폭 120px(600px 미만 72px) 찰떡. 그림 높이는 폭의 약 0.85배이고, 그 아래 1/3이 카드 윗변에 겹친다 */
.auth-mochi__frame {
  position: absolute;
  top: calc(var(--auth-mochi) * -0.566);
  right: 24px;
  z-index: 1;
  width: var(--auth-mochi);
  pointer-events: none;
  user-select: none;
}

.auth-mochi__img {
  display: block;
  width: 100%;
  height: auto;
  pointer-events: none;
}
</style>
