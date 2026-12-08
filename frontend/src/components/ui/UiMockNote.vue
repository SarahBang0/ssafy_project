<script setup>
// 서버 API가 아직 없어 목 데이터로 그린 구역의 표시. API를 연결하면 지운다.
</script>

<template>
  <p class="ui-mock" data-testid="mock-note">API 연결 전 · 예시 데이터</p>
</template>

<style scoped>
.ui-mock {
  display: inline-block;
  margin-bottom: 8px;
  padding: 2px 8px;
  border: 1px dashed var(--warn-fg);
  border-radius: var(--radius-sm);
  background: var(--warn-bg);
  color: var(--warn-fg);
  font-size: 0.75rem;
  font-weight: 700;
}
</style>
