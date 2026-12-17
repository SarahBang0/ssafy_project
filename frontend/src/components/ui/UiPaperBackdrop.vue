<script setup>
// FR-BID-03.22 9번(3차 검수 Z1): 상세 화면 내용 뒤에 까는 「종이」 배경 (공통 부품).
// 사이트 배경 그래픽(SiteBackdrop)이 내용 글자 뒤로 진하게 비쳐 읽기 힘든 것을 막는다.
// - 본문 컨테이너(v-container, 최대 --content-max + 32) 폭까지는 흰색, 그 바깥 좌우로 흰색 → 투명 그라데이션(각 --paper-fade, 160px).
// - 600px 미만은 화면 전체 흰색.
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
  /* 본문 컨테이너 폭: vuetify-theme.css의 .v-container max-width와 같은 식 */
  --paper-w: min(calc(var(--content-max) + 32px), calc(100% - 2 * var(--page-gutter) + 32px));
  --paper-fade: 160px;
  --paper-edge: calc((100% - var(--paper-w)) / 2);

  background: linear-gradient(
    90deg,
    transparent calc(var(--paper-edge) - var(--paper-fade)),
    var(--white) var(--paper-edge),
    var(--white) calc(100% - var(--paper-edge)),
    transparent calc(100% - var(--paper-edge) + var(--paper-fade))
  );
}

@media (max-width: 599.98px) {
  .ui-paper {
    background: var(--white);
  }
}
</style>
