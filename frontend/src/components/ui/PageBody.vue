<script setup>
// 본문 틀: 1280px에서 좌우 여백 150 (내용 폭 980). side 슬롯이 있으면 왼쪽 메뉴(200) + 내용. md 미만에서는 위아래로 쌓인다.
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
  max-width: 1012px;
  margin: 0 auto;
  padding: 36px 16px 64px;
}

.page-body__main {
  min-width: 0;
}

@media (min-width: 960px) {
  .page-body--side {
    display: grid;
    grid-template-columns: 200px minmax(0, 1fr);
    gap: 40px;
    align-items: start;
  }
}

@media (max-width: 959.98px) {
  .page-body__side {
    margin-bottom: 24px;
  }
}
</style>
