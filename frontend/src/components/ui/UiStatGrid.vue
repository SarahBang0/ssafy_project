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
      <!-- 「 · 」로 나눈 조각은 한 덩어리로 두어 조각 사이에서만 줄을 바꾼다 (디자이너 검수 FR-USER-03.17) -->
      <dd class="ui-num" :class="{ 'ui-stats__value--small': item.small }">
        <template v-for="(part, index) in String(item.value ?? '').split(' · ')" :key="index"
          ><template v-if="index"> · </template
          ><span class="ui-stats__part">{{ part }}</span></template
        >
      </dd>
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
  /* 디자인 시안 v2 카드 (FR-BID-03.13 B4): 연한 테두리 + 그림자, 칸 사이 1px 선 */
  border: 1px solid var(--card-border);
  border-radius: var(--radius-md);
  background: var(--line);
  box-shadow: var(--shadow-card);
}

.ui-stats__cell {
  min-width: 0;
  padding: 14px 20px;
  background: var(--white);
}

.ui-stats dt {
  color: var(--mute);
  font-size: var(--fs-chip);
}

.ui-stats dd {
  margin: 4px 0 0;
  font-size: var(--fs-body);
  font-weight: 700;
  overflow-wrap: anywhere;
  word-break: keep-all;
}

.ui-stats__part {
  display: inline-block;
  max-width: 100%;
}

.ui-stats dd.ui-stats__value--small {
  font-size: var(--fs-small);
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
