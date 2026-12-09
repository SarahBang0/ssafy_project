<script setup>
// 구역 제목 줄: 제목 + (선택) 건수, 오른쪽 slot
defineProps({
  title: { type: String, required: true },
  count: { type: Number, default: null },
  level: { type: Number, default: 2 },
})
</script>

<template>
  <div class="ui-section-head">
    <component :is="`h${level}`" class="ui-section-head__title">
      {{ title }}
      <span v-if="count !== null" class="ui-sub ui-num ml-1">{{
        count.toLocaleString('ko-KR')
      }}</span>
    </component>
    <div class="ui-section-head__end">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.ui-section-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 12px;
}

.ui-section-head__title {
  font-size: var(--fs-section);
  font-weight: 700;
}

.ui-section-head__end {
  display: flex;
  align-items: center;
  gap: 8px;
}
</style>
