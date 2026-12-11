<script setup>
// FR-REVIEW-04.10 안내 한 줄: 왼쪽 작은 안내 아이콘 + 문구(slot). 문구는 칸 안에서 줄바꿈한다.
// 리뷰 요약 · 기관 상세 · 리뷰 쓰기 창이 쓴다 (D-106).
</script>

<template>
  <p class="ui-info-note">
    <v-icon
      icon="mdi-information-outline"
      size="16"
      class="ui-info-note__icon"
      aria-hidden="true"
    />
    <span class="ui-info-note__text"><slot /></span>
  </p>
</template>

<style scoped>
.ui-info-note {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  margin: 0;
  color: var(--sub);
  font-size: var(--fs-small);
  line-height: 1.5;
}

.ui-info-note__icon {
  flex: 0 0 auto;
  margin-top: 2px;
}

.ui-info-note__text {
  min-width: 0;
  /* 창(오버레이)은 .v-application 밖이라 사이트 규칙(낱말 단위 줄바꿈)을 여기서도 둔다 */
  word-break: keep-all;
  overflow-wrap: anywhere;
}
</style>
