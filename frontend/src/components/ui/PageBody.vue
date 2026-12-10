<script setup>
// 본문 틀: 최대 1176 가운데, 좁으면 좌우 --page-gutter (FR-MYPAGE-01.9, D-95). side 슬롯이 있으면 왼쪽 메뉴(--lnb-width) + 내용. md 미만에서는 위아래로 쌓인다.
</script>

<template>
  <div class="page-body" :class="{ 'page-body--side': $slots.side }">
    <aside v-if="$slots.side" class="page-body__side">
      <slot name="side" />
    </aside>
    <div class="page-body__main">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.page-body {
  padding: var(--section-top) var(--page-pad) 64px;
}

.page-body__main {
  min-width: 0;
}

@media (min-width: 960px) {
  .page-body--side {
    display: grid;
    grid-template-columns: var(--lnb-width) minmax(0, 1fr);
    gap: var(--lnb-gap);
    align-items: start;
  }
}

@media (max-width: 959.98px) {
  .page-body__side {
    margin-bottom: 24px;
  }
}
</style>
