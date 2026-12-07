<script setup>
// 정보 요약 칸. items: [{ label, value, small }] — small이면 값을 보통 크기로 쓴다.
defineProps({
  items: { type: Array, required: true },
  columns: { type: Number, default: 3 },
})
</script>

<template>
  <dl class="ui-stats" :style="{ '--ui-stats-columns': columns }">
    <div v-for="item in items" :key="item.label" class="ui-stats__cell">
      <dt>{{ item.label }}</dt>
      <dd :class="{ 'ui-stats__value--small': item.small }">{{ item.value }}</dd>
    </div>
  </dl>
</template>

<style scoped>
.ui-stats {
  display: grid;
  grid-template-columns: repeat(var(--ui-stats-columns), minmax(0, 1fr));
  gap: 1px;
  margin: 0;
  overflow: hidden;
  border: 1px solid var(--border);
  border-radius: var(--radius-md);
  background: var(--line);
}

.ui-stats__cell {
  min-width: 0;
  padding: 14px 20px;
  background: var(--white);
}

.ui-stats dt {
  color: var(--mute);
  font-size: 0.75rem;
}

.ui-stats dd {
  margin: 4px 0 0;
  font-size: 1.0625rem;
  font-weight: 700;
  overflow-wrap: anywhere;
}

.ui-stats dd.ui-stats__value--small {
  font-size: 0.875rem;
  font-weight: 500;
}

@media (max-width: 599.98px) {
  .ui-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .ui-stats__cell {
    padding: 12px;
  }

  /* 홀수 칸이면 마지막 칸이 줄을 채운다 */
  .ui-stats__cell:last-child:nth-child(odd) {
    grid-column: 1 / -1;
  }
}
</style>
