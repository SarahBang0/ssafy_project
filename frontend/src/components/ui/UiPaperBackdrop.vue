<script setup>
// FR-BID-03.22 9번(3차 검수 Z1): 상세 화면 내용 뒤에 까는 「종이」 배경 (공통 부품).
// 사이트 배경 그래픽(SiteBackdrop)이 내용 글자 뒤로 진하게 비쳐 읽기 힘든 것을 막는다.
// - 본문 컨테이너(v-container, 최대 --content-max + 32) 폭까지는 흰색 35%, 그 바깥 좌우로 투명까지 그라데이션(각 --paper-fade, 160px).
// - 600px 미만은 화면 전체 흰색 35%. (FR-BID-01.71: 흰색 100%는 배경이 탁해 보여 줄였다. 안쪽 카드 · 입력칸은 각자 흰색)
// - 아래 끝 160px은 서서히 투명해져 종이가 끝나는 가로선이 보이지 않는다. (FR-BID-01.71)
// 쓰는 법: 화면의 맨 바깥에 감싼다. 안쪽에 v-container를 둔다.  <UiPaperBackdrop><v-container>…</v-container></UiPaperBackdrop>
//   사전규격 상세(FR-PRESPEC-01.9)도 같은 모양으로 감싸 쓴다.
</script>

<template>
  <div class="ui-paper">
    <slot />
  </div>
</template>

<style scoped>
.ui-paper {
  position: relative;
}

/* 종이만 따로 깐다. 내용에는 덮개가 걸리지 않는다. 맨 뒤 층(−1)에서 사이트 배경(SiteBackdrop) 바로 위다 */
.ui-paper::before {
  /* 본문 컨테이너 폭: vuetify-theme.css의 .v-container max-width와 같은 식 */
  --paper-w: min(calc(var(--content-max) + 32px), calc(100% - 2 * var(--page-gutter) + 32px));
  --paper-bg: color-mix(in srgb, var(--white) 35%, transparent);
  --paper-fade: 160px;
  --paper-edge: calc((100% - var(--paper-w)) / 2);

  /* 아래 끝 160px: smoothstep 곡선(정지점 9개, FR-MYPAGE-01.27과 같은 방식) */
  --paper-mask: linear-gradient(
    to bottom,
    #000 calc(100% - 160px),
    rgb(0 0 0 / 0.957) calc(100% - 140px),
    rgb(0 0 0 / 0.844) calc(100% - 120px),
    rgb(0 0 0 / 0.684) calc(100% - 100px),
    rgb(0 0 0 / 0.5) calc(100% - 80px),
    rgb(0 0 0 / 0.316) calc(100% - 60px),
    rgb(0 0 0 / 0.156) calc(100% - 40px),
    rgb(0 0 0 / 0.043) calc(100% - 20px),
    transparent 100%
  );

  content: '';
  position: absolute;
  inset: 0;
  z-index: -1;
  pointer-events: none;
  background: linear-gradient(
    90deg,
    transparent calc(var(--paper-edge) - var(--paper-fade)),
    var(--paper-bg) var(--paper-edge),
    var(--paper-bg) calc(100% - var(--paper-edge)),
    transparent calc(100% - var(--paper-edge) + var(--paper-fade))
  );
  -webkit-mask-image: var(--paper-mask);
  mask-image: var(--paper-mask);
}

@media (max-width: 599.98px) {
  .ui-paper::before {
    background: var(--paper-bg);
  }
}
</style>
